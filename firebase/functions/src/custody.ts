// Où est l'admin : à un lieu « avec les enfants » ou à son autre lieu (PRD, récit 135). La source est
// son agenda Google de garde : les événements « journée entière » d'un titre donné (« Enfants … »)
// sont les jours passés au lieu « avec les enfants », tous les autres jours à l'autre lieu. Une seule
// configuration pour toute la famille, réglée par l'admin principal dans Administration › Données :
//
// - custody/config : title, placeWith, placeWithout, word, householdId, memberId, requestedAt,
//   updatedAt (lu par les membres, écrit par l'admin principal) ;
// - custody/secret : url, l'adresse iCal secrète (lue par le serveur seul, écrite par l'admin
//   principal ; la supprimer = « Retirer l'adresse ») ;
// - custody/days : ce que le serveur a lu (days, hasUrl, readAt, found, error), lu par les membres ;
// - custody/override : « Je suis à… » du membre concerné, valable le jour `day` seulement.
//
// Seuls les jours trouvés sont gardés : ni le texte de l'agenda, ni ses autres événements. Relu par
// arrivalReminder (toutes les 30 min, aucune tâche de plus) et aussitôt après un changement de
// l'adresse, du titre, ou un « Lire maintenant » (requestedAt).

import type { Firestore } from 'firebase-admin/firestore';
import { addDays, parisDay } from './logic';

export const CUSTODY_CONFIG = 'custody/config';
export const CUSTODY_SECRET = 'custody/secret';
export const CUSTODY_DAYS = 'custody/days';

/** Days kept before today (« jusqu'à demain » and the week of the Planning) and after it. */
export const DAYS_BEFORE = 7;
export const DAYS_AFTER = 180;

/** The secret address that Google gives in « Adresse secrète au format iCal ». The rules use the same pattern. */
export function isCustodyUrl(url: unknown): url is string {
  return typeof url === 'string' && url.length <= 600 && /^https:\/\/calendar\.google\.com\/calendar\/ical\/\S+\.ics$/.test(url);
}

/** A title as a person reads it: spaces, case and accents written either way count the same. */
export function sameTitle(a: string, b: string): boolean {
  const norm = (s: string) => s.normalize('NFC').replace(/\s+/g, ' ').trim().toLocaleLowerCase('fr');
  return norm(a) === norm(b);
}

type IcsProp = { params: Record<string, string>; value: string };

interface IcsEvent {
  uid: string;
  summary: string;
  /** AAAA-MM-JJ, or null for an event at a time (not « journée entière »). */
  start: string | null;
  /** Exclusive end day, AAAA-MM-JJ. */
  end: string | null;
  rrule: string | null;
  exdates: string[];
  recurrenceId: string | null;
  cancelled: boolean;
}

/** The lines of an iCalendar text, folded lines joined back (RFC 5545, 3.1). */
function unfold(text: string): string[] {
  return text.replace(/\r\n/g, '\n').replace(/\r/g, '\n').replace(/\n[ \t]/g, '').split('\n');
}

function parseLine(line: string): [string, IcsProp] | null {
  // The value starts after the first colon outside a quoted parameter.
  let quoted = false;
  let colon = -1;
  for (let i = 0; i < line.length; i++) {
    const ch = line[i];
    if (ch === '"') quoted = !quoted;
    else if (ch === ':' && !quoted) {
      colon = i;
      break;
    }
  }
  if (colon < 0) return null;
  const [name, ...rawParams] = line.slice(0, colon).split(';');
  const params: Record<string, string> = {};
  for (const p of rawParams) {
    const eq = p.indexOf('=');
    if (eq > 0) params[p.slice(0, eq).toUpperCase()] = p.slice(eq + 1).replace(/^"|"$/g, '');
  }
  return [name.toUpperCase(), { params, value: line.slice(colon + 1) }];
}

function unescapeText(value: string): string {
  return value.replace(/\\([\\;,nN])/g, (_, c: string) => (c === 'n' || c === 'N' ? '\n' : c));
}

/** 20261202 → 2026-12-02; null for a date with a time (20261202T080000Z). */
function icsDay(value: string): string | null {
  const m = /^(\d{4})(\d{2})(\d{2})$/.exec(value.trim());
  return m ? `${m[1]}-${m[2]}-${m[3]}` : null;
}

/** The first 8 digits of a date or a date-time, as AAAA-MM-JJ. */
function icsDayPart(value: string): string | null {
  const m = /^(\d{4})(\d{2})(\d{2})/.exec(value.trim());
  return m ? `${m[1]}-${m[2]}-${m[3]}` : null;
}

/** The events of an iCalendar text; only what the days need is kept. */
export function parseEvents(text: string): IcsEvent[] {
  const events: IcsEvent[] = [];
  let current: IcsEvent | null = null;
  let depth = 0; // VALARM and the like, inside a VEVENT
  for (const line of unfold(text)) {
    const parsed = parseLine(line);
    if (!parsed) continue;
    const [name, { params, value }] = parsed;
    if (name === 'BEGIN') {
      if (value.toUpperCase() === 'VEVENT' && !current) {
        current = { uid: '', summary: '', start: null, end: null, rrule: null, exdates: [], recurrenceId: null, cancelled: false };
      } else if (current) depth++;
      continue;
    }
    if (name === 'END') {
      if (current && depth > 0) depth--;
      else if (current && value.toUpperCase() === 'VEVENT') {
        events.push(current);
        current = null;
      }
      continue;
    }
    if (!current || depth > 0) continue;
    switch (name) {
      case 'UID': current.uid = value; break;
      case 'SUMMARY': current.summary = unescapeText(value); break;
      case 'DTSTART': current.start = params.VALUE?.toUpperCase() === 'DATE' || /^\d{8}$/.test(value.trim()) ? icsDay(value) : null; break;
      case 'DTEND': current.end = icsDay(value); break;
      case 'RRULE': current.rrule = value; break;
      case 'EXDATE': for (const v of value.split(',')) { const d = icsDayPart(v); if (d) current.exdates.push(d); } break;
      case 'RECURRENCE-ID': current.recurrenceId = icsDayPart(value); break;
      case 'STATUS': current.cancelled = value.trim().toUpperCase() === 'CANCELLED'; break;
    }
  }
  return events;
}

const DAY_MS = 86_400_000;
const toMs = (day: string) => Date.parse(`${day}T00:00:00Z`);
const fromMs = (ms: number) => new Date(ms).toISOString().slice(0, 10);
const WEEKDAYS = ['SU', 'MO', 'TU', 'WE', 'TH', 'FR', 'SA'];

/** The start days of a recurring all-day event, up to [to] (included); no more than 3 000. */
export function occurrences(start: string, rrule: string, to: string): string[] {
  const rule: Record<string, string> = {};
  for (const part of rrule.split(';')) {
    const eq = part.indexOf('=');
    if (eq > 0) rule[part.slice(0, eq).toUpperCase()] = part.slice(eq + 1).toUpperCase();
  }
  const interval = Math.max(1, Number(rule.INTERVAL ?? 1) || 1);
  const count = rule.COUNT ? Number(rule.COUNT) : Infinity;
  const until = rule.UNTIL ? icsDayPart(rule.UNTIL) : null;
  const last = until && until < to ? until : to;
  const out: string[] = [];
  const push = (day: string) => {
    if (out.length < count && day >= start && day <= last) out.push(day);
  };
  const startMs = toMs(start);
  const max = 3000;
  switch (rule.FREQ) {
    case 'DAILY':
      for (let i = 0; out.length < Math.min(count, max); i += interval) {
        const day = fromMs(startMs + i * DAY_MS);
        if (day > last) break;
        push(day);
      }
      break;
    case 'WEEKLY': {
      const startDow = new Date(startMs).getUTCDay();
      const byDay = rule.BYDAY ? rule.BYDAY.split(',').map((d) => WEEKDAYS.indexOf(d.slice(-2))).filter((d) => d >= 0) : [startDow];
      const wkst = rule.WKST ? Math.max(0, WEEKDAYS.indexOf(rule.WKST)) : 1;
      // The first day of the week that holds the start, then every [interval] weeks.
      const weekMs = startMs - ((startDow - wkst + 7) % 7) * DAY_MS;
      for (let w = 0; out.length < Math.min(count, max); w += interval) {
        const weekStart = weekMs + w * 7 * DAY_MS;
        if (fromMs(weekStart) > last) break;
        const days = byDay.map((d) => weekStart + ((d - wkst + 7) % 7) * DAY_MS).sort((a, b) => a - b);
        for (const ms of days) push(fromMs(ms));
      }
      break;
    }
    case 'MONTHLY':
    case 'YEARLY': {
      // Same day of the month (of the year); a month without that day is skipped, as RFC 5545 says.
      const d0 = new Date(startMs);
      const step = rule.FREQ === 'MONTHLY' ? interval : 12 * interval;
      for (let i = 0; out.length < Math.min(count, max); i += step) {
        const ms = Date.UTC(d0.getUTCFullYear(), d0.getUTCMonth() + i, d0.getUTCDate());
        const first = Date.UTC(d0.getUTCFullYear(), d0.getUTCMonth() + i, 1);
        if (fromMs(first) > last) break;
        if (new Date(ms).getUTCDate() === d0.getUTCDate()) push(fromMs(ms));
      }
      break;
    }
    default:
      push(start);
  }
  return out;
}

/** Every day from [start] to the day before [end] (one day when there is no end). */
function spanDays(start: string, end: string | null): string[] {
  const length = end && end > start ? Math.min(366, Math.round((toMs(end) - toMs(start)) / DAY_MS)) : 1;
  return Array.from({ length }, (_, i) => addDays(start, i));
}

/**
 * The days, from [from] to [to] included, covered by an all-day event titled [title]: its
 * repetitions, less the dates taken away (EXDATE) or moved (RECURRENCE-ID), plus the moved ones
 * that still carry the title. An event at a time or cancelled never counts.
 */
export function custodyDays(text: string, title: string, from: string, to: string): string[] {
  const events = parseEvents(text);
  const moved = new Set(events.filter((e) => e.recurrenceId).map((e) => `${e.uid}|${e.recurrenceId}`));
  const days = new Set<string>();
  for (const e of events) {
    if (!e.start || e.cancelled || !sameTitle(e.summary, title)) continue;
    const length = spanDays(e.start, e.end).length;
    const starts = e.rrule && !e.recurrenceId ? occurrences(e.start, e.rrule, to) : [e.start];
    const removed = new Set(e.exdates);
    for (const s of starts) {
      if (e.rrule && !e.recurrenceId && (removed.has(s) || moved.has(`${e.uid}|${s}`))) continue;
      for (let i = 0; i < length; i++) {
        const day = addDays(s, i);
        if (day >= from && day <= to) days.add(day);
      }
    }
  }
  return [...days].sort();
}

/** What the server tells the screens; the address never leaves the server. */
export interface CustodyDays {
  days: string[];
  hasUrl: boolean;
  readAt: Date | null;
  found: number;
  error: string | null;
}

/** Thrown with a sentence for Administration › Données. */
export class CustodyReadError extends Error {}

export type IcsFetcher = (url: string) => Promise<string>;

/** https on google.com or googleusercontent.com, where Google may send a calendar. */
export function isGoogleHost(url: URL): boolean {
  const h = url.hostname;
  return url.protocol === 'https:' && (h === 'google.com' || h.endsWith('.google.com') || h.endsWith('.googleusercontent.com'));
}

/** 2 Mo: years of a calendar of custody, far from the limit of the function. */
export const MAX_ICS_BYTES = 2_000_000;

/** Reads the calendar at [url]: 15 s and 2 Mo at most, no cookie, nothing of the family sent. */
export const fetchIcs: IcsFetcher = async (url) => {
  let res: Response;
  let current = url;
  const signal = AbortSignal.timeout(15_000);
  // A redirection is followed only towards Google, 3 times at most: the host stays fixed.
  for (let hop = 0; ; hop++) {
    try {
      res = await fetch(current, { signal, redirect: 'manual', headers: { 'User-Agent': 'Familia/1.0 (application familiale)' } });
    } catch {
      throw new CustodyReadError('Google ne répond pas. Nouvel essai dans 30 minutes.');
    }
    if (res.status < 300 || res.status >= 400) break;
    const location = res.headers.get('location');
    const next = location ? new URL(location, current) : null;
    if (!next || hop >= 3 || !isGoogleHost(next)) throw new CustodyReadError("Google renvoie ailleurs que vers l'agenda. Vérifie l'adresse secrète.");
    current = next.href;
  }
  if (res.status === 404 || res.status === 401 || res.status === 403) {
    throw new CustodyReadError("Google ne trouve pas cet agenda. Vérifie l'adresse secrète, ou colle la nouvelle si tu l'as changée.");
  }
  if (!res.ok) throw new CustodyReadError(`Google n'a pas répondu (erreur ${res.status}). Nouvel essai dans 30 minutes.`);
  const length = Number(res.headers.get('content-length') ?? 0);
  if (length > MAX_ICS_BYTES) throw new CustodyReadError('Cet agenda est trop gros pour être lu.');
  // Read piece by piece and stop past the limit, whatever the headers said.
  const chunks: Uint8Array[] = [];
  let size = 0;
  const reader = res.body?.getReader();
  if (reader) {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      size += value.byteLength;
      if (size > MAX_ICS_BYTES) {
        await reader.cancel();
        throw new CustodyReadError('Cet agenda est trop gros pour être lu.');
      }
      chunks.push(value);
    }
  }
  const text = Buffer.concat(chunks).toString('utf8');
  return text;
};

/**
 * Reads the calendar and writes custody/days. Without an address, the days go (once). A failure
 * keeps the days already read and says why; it never throws.
 */
export async function readCustody(db: Firestore, fetcher: IcsFetcher, now: Date): Promise<CustodyDays> {
  const [secret, config, previous] = await Promise.all([db.doc(CUSTODY_SECRET).get(), db.doc(CUSTODY_CONFIG).get(), db.doc(CUSTODY_DAYS).get()]);
  const url = secret.get('url');
  const title = config.get('title');
  if (!isCustodyUrl(url)) {
    const empty: CustodyDays = { days: [], hasUrl: false, readAt: null, found: 0, error: null };
    if (!previous.exists || previous.get('hasUrl') !== false || (previous.get('days') ?? []).length > 0) await db.doc(CUSTODY_DAYS).set(empty);
    return empty;
  }
  const today = parisDay(now);
  const kept: string[] = previous.get('days') ?? [];
  const failed = async (error: string): Promise<CustodyDays> => {
    const out: CustodyDays = {
      days: kept, hasUrl: true, readAt: previous.get('readAt')?.toDate?.() ?? null, found: kept.filter((d) => d >= today).length, error,
    };
    await db.doc(CUSTODY_DAYS).set(out);
    return out;
  };
  if (typeof title !== 'string' || title.trim() === '') return failed("Indique d'abord le titre des événements à lire.");
  let text: string;
  try {
    text = await fetcher(url);
  } catch (e) {
    return failed(e instanceof CustodyReadError ? e.message : 'Google ne répond pas. Nouvel essai dans 30 minutes.');
  }
  if (!text.includes('BEGIN:VCALENDAR')) return failed("Cette adresse ne donne pas un agenda. Copie l'« Adresse secrète au format iCal ».");
  const days = custodyDays(text, title, addDays(today, -DAYS_BEFORE), addDays(today, DAYS_AFTER));
  const out: CustodyDays = { days, hasUrl: true, readAt: now, found: days.filter((d) => d >= today).length, error: null };
  await db.doc(CUSTODY_DAYS).set(out);
  return out;
}

/** After a write in custody/: a new address, a new title or « Lire maintenant » reads again. */
export function custodyNeedsRead(docId: string, before: Record<string, unknown> | undefined, after: Record<string, unknown> | undefined): boolean {
  if (docId === 'secret') return (before?.url ?? null) !== (after?.url ?? null);
  if (docId === 'config') {
    if (!after) return false;
    const stamp = (v: unknown) => (v && typeof (v as { toMillis?: () => number }).toMillis === 'function' ? (v as { toMillis: () => number }).toMillis() : v ?? null);
    return (before?.title ?? null) !== (after.title ?? null) || stamp(before?.requestedAt) !== stamp(after.requestedAt);
  }
  return false;
}
