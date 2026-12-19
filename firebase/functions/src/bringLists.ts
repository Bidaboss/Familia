// « À apporter » dans la gazette (récit 155): the list of things to bring to an event (récit 4 bis,
// events/{eventId}/bring) gets one card in the gazette, born with its first line.
//
//   bringLists/{eventId}   written by the functions only, read by the members (like the event and
//                          its lines). One document per event that has at least one line:
//                          { date, lines, taken, firstAt, updatedAt }. The app reads the lists whose
//                          event is today or to come (date >= today), then the event and its lines:
//                          the card stands at firstAt and never comes back up by itself.
//
// Kept by onBringWritten (every line added, taken, let go or deleted) and by onEventUpdated (a new
// date). The document goes when the last line goes, or with the event. A twin « …Fam » keeps the
// lists of another family under families/{fid}/bringLists/, never in today's family.
//
// Notifications (PR 3), sent by arrivalReminder every quarter, no new onSchedule:
//   announced   false until the one notice of the list (10 minutes after its first line, so the
//               lines added meanwhile count; the night waits for 8 h through deliver()).
//   pending     what the guests did since the last résumé of the organizer (took, let go, added);
//   hasPending  queried by the run; summaryAt: the last résumé, one an hour at most.
//   j2Done      the reminder of J-2 is done; resurfacedAt: when the card came back up in the gazette.
// Nobody is ever told of what they did themselves.

import { FieldValue, Timestamp, type DocumentData, type DocumentSnapshot, type Firestore } from 'firebase-admin/firestore';
import { addDays, parisDay, type Member, type Notice } from './logic';
import { loadMembers, notify, type Sender } from './store';

export const BRING_LISTS = 'bringLists';

/** events/{eventId}/bringOut/{memberId}: « Non concerné » (19/12), written by the member from the app. */
export const BRING_OUT = 'bringOut';

/** A line is taken once someone brings it: its taker, or anyone among « plusieurs possibles ». */
export function isTaken(line: DocumentSnapshot): boolean {
  if (line.get('many') === true) return ((line.get('takerIds') as string[] | undefined) ?? []).length > 0;
  return typeof line.get('takerId') === 'string';
}

/**
 * Rewrites bringLists/{eventId} from the lines of the event, in one transaction: lines added at
 * the same moment never lose a count. The first time stays the one of the first line ever added
 * while the list lives, so the card does not move.
 */
/** One thing a guest did to the list, for the résumé of the organizer. */
export interface BringChange {
  kind: 'took' | 'left' | 'added';
  label: string;
  memberId: string;
}

function takersOf(line: DocumentData | undefined): string[] {
  if (!line) return [];
  if (line.many === true) return (line.takerIds as string[] | undefined) ?? [];
  return typeof line.takerId === 'string' ? [line.takerId] : [];
}

/** What a write of a line changed: added (and taken at once), taken, let go. A deleted line says nothing. */
export function bringChanges(before: DocumentData | undefined, after: DocumentData | undefined): BringChange[] {
  if (!after) return [];
  const label = String(after.label ?? '');
  const was = takersOf(before);
  const now = takersOf(after);
  const changes: BringChange[] = [];
  if (!before && typeof after.authorId === 'string') changes.push({ kind: 'added', label, memberId: after.authorId });
  for (const id of now) if (!was.includes(id)) changes.push({ kind: 'took', label, memberId: id });
  for (const id of was) if (!now.includes(id)) changes.push({ kind: 'left', label, memberId: id });
  return changes;
}

/**
 * Rewrites bringLists/{eventId} from the lines of the event, in one transaction: lines added at
 * the same moment never lose a count. The first time stays the one of the first line ever added
 * while the list lives, so the card does not move. [changes] join the résumé of the organizer.
 */
export async function syncBringList(db: Firestore, eventId: string, changes: BringChange[] = []): Promise<void> {
  const eventRef = db.collection('events').doc(eventId);
  const ref = db.collection(BRING_LISTS).doc(eventId);
  await db.runTransaction(async (tx) => {
    const [event, lines, list] = await Promise.all([tx.get(eventRef), tx.get(eventRef.collection('bring')), tx.get(ref)]);
    if (!event.exists || lines.empty) {
      if (list.exists) tx.delete(ref);
      return;
    }
    const lineCount = lines.size;
    const taken = lines.docs.filter(isTaken).length;
    const date = event.get('date') as string;
    // The organizer's own doings never go in their résumé.
    const told = changes.filter((c) => c.memberId !== event.get('authorId'));
    if (!list.exists) {
      const firstAt = earliest(lines.docs) ?? Timestamp.now();
      tx.set(ref, { date, lines: lineCount, taken, firstAt, announced: false, pending: told, hasPending: told.length > 0, j2Done: false, updatedAt: FieldValue.serverTimestamp() });
      return;
    }
    if (told.length === 0 && list.get('lines') === lineCount && list.get('taken') === taken && list.get('date') === date) return;
    const update: Record<string, unknown> = { date, lines: lineCount, taken, updatedAt: FieldValue.serverTimestamp() };
    if (told.length > 0) {
      update.pending = [...((list.get('pending') as BringChange[] | undefined) ?? []), ...told].slice(-50);
      update.hasPending = true;
    }
    tx.update(ref, update);
  });
}

/** When the first line was added (a line written offline has its server time once it is sent). */
function earliest(lines: DocumentSnapshot[]): Timestamp | null {
  const times = lines.map((l) => l.get('createdAt') as Timestamp | undefined).filter((t): t is Timestamp => t instanceof Timestamp);
  if (times.length === 0) return null;
  return times.reduce((a, b) => (a.toMillis() <= b.toMillis() ? a : b));
}

/** The event moved to another day: its list follows, so the card leaves the gazette the day after the new date. */
export async function moveBringList(db: Firestore, eventId: string, before: string | undefined, after: string | undefined): Promise<void> {
  if (!after || before === after) return;
  const ref = db.collection(BRING_LISTS).doc(eventId);
  const list = await ref.get();
  if (list.exists) await ref.update({ date: after, updatedAt: FieldValue.serverTimestamp() });
}

// --- Notifications (récit 155, PR 3) -------------------------------------------------------------

/** The list waits 10 minutes before its one notice: the lines added meanwhile count in it. */
export const ANNOUNCE_AFTER_MS = 10 * 60 * 1000;

/** One résumé an hour at most for the organizer. */
export const SUMMARY_EVERY_MS = 60 * 60 * 1000;

/** The reminder of J-2 leaves from this hour in Paris. */
export const J2_HOUR = 9;

const SHORT_MONTHS = ['janv.', 'févr.', 'mars', 'avr.', 'mai', 'juin', 'juil.', 'août', 'sept.', 'oct.', 'nov.', 'déc.'];

/** « 26 déc. ». */
export function shortDay(day: string): string {
  const [, m, d] = day.split('-').map(Number);
  return `${d} ${SHORT_MONTHS[m - 1]}`;
}

function parisHour(now: Date): number {
  return Number(new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/Paris', hour: '2-digit', hourCycle: 'h23' }).format(now));
}

/** « une chose », « 7 choses ». */
function things(n: number): string {
  return n === 1 ? 'une chose' : `${n} choses`;
}

/** The first line changed to lower case after « le », as « Inès apporte le fromage » says it. */
function lower(label: string): string {
  return label.length === 0 ? label : label[0].toLowerCase() + label.slice(1);
}

/** The one notice of a new list (spec g): « Raclette du 26 déc. : qui apporte quoi ? ». */
export function announceNotice(eventId: string, title: string, date: string, author: string, lines: number): Notice {
  return {
    channel: 'events',
    title: `${title} du ${shortDay(date)} : qui apporte quoi ?`,
    body: `${author} a fait la liste : ${things(lines)} à apporter. Dis ce que tu prends.`,
    eventId,
  };
}

/**
 * The résumé of the organizer (spec g): « 3 sur 7 pris », then who brings what, what was added, who
 * let go. A « took » then « left » of the same member on the same line cancel each other.
 */
export function summaryNotice(eventId: string, title: string, date: string, taken: number, lines: number, changes: BringChange[], names: Map<string, string>): Notice | null {
  const net: BringChange[] = [];
  for (const c of changes) {
    const opposite = c.kind === 'took' ? 'left' : c.kind === 'left' ? 'took' : null;
    const i = opposite ? net.findIndex((n) => n.kind === opposite && n.memberId === c.memberId && n.label === c.label) : -1;
    if (i >= 0) net.splice(i, 1);
    else net.push(c);
  }
  const name = (id: string) => names.get(id);
  const sentences: string[] = [];
  const took = net.filter((c) => c.kind === 'took' && name(c.memberId));
  if (took.length > 0) {
    sentences.push(took.map((c, i) => (i === 0 ? `${name(c.memberId)} apporte ${lower(c.label)}` : `${name(c.memberId)} ${lower(c.label)}`)).join(', ') + '.');
  }
  for (const c of net.filter((x) => x.kind === 'added' && name(x.memberId))) sentences.push(`${name(c.memberId)} a rajouté « ${lower(c.label)} ».`);
  for (const c of net.filter((x) => x.kind === 'left' && name(x.memberId))) sentences.push(`${name(c.memberId)} n'apporte plus ${lower(c.label)}.`);
  if (sentences.length === 0) return null;
  return { channel: 'events', title: `${title} du ${shortDay(date)} : ${taken} sur ${lines} pris`, body: sentences.join(' '), eventId };
}

/** The reminder of J-2 (règle 3): « Raclette du 26 déc. : il reste 2 choses à apporter ». */
export function j2Notice(eventId: string, title: string, date: string, free: string[]): Notice {
  const shown = free.slice(0, 4).join(', ') + (free.length > 4 ? '…' : '');
  return {
    channel: 'reminders',
    title: `${title} du ${shortDay(date)} : il reste ${things(free.length)} à apporter`,
    body: `${shown}. Dis ce que tu prends.`,
    eventId,
  };
}

async function answersOf(db: Firestore, eventId: string): Promise<Map<string, string>> {
  const rsvps = await db.collection('events').doc(eventId).collection('rsvps').get();
  return new Map(rsvps.docs.map((r) => [r.id, String(r.get('status'))]));
}

/** Members with the app among [ids]: a child without it reads nothing. */
function withApp(members: Map<string, Member>, ids: string[]): string[] {
  return ids.filter((id) => {
    const m = members.get(id);
    return m !== undefined && m.profile !== 'childWithoutApp';
  });
}

/**
 * Every quarter (arrivalReminder): the notice of each new list, the résumés of the organizers, the
 * reminders of J-2. Returns how many notices left.
 */
export async function sendBringNotices(db: Firestore, send: Sender, now: Date): Promise<number> {
  let sent = 0;
  const today = parisDay(now);
  let loaded: Map<string, Member> | null = null;
  const members = async () => (loaded ??= new Map((await loadMembers(db)).map((m) => [m.id, m])));

  // 1. The one notice of a new list, to those who come or may come, never to whoever wrote its lines.
  const fresh = await db.collection(BRING_LISTS).where('announced', '==', false).get();
  for (const list of fresh.docs) {
    const firstAt = list.get('firstAt') as Timestamp | undefined;
    if (firstAt && now.getTime() - firstAt.toMillis() < ANNOUNCE_AFTER_MS) continue;
    await list.ref.update({ announced: true });
    const event = await db.collection('events').doc(list.id).get();
    if (!event.exists || String(event.get('date')) < today) continue;
    const lines = await event.ref.collection('bring').get();
    const authors = new Set(lines.docs.map((l) => l.get('authorId') as string));
    const first = [...lines.docs].sort((a, b) => ((a.get('createdAt') as Timestamp | undefined)?.toMillis() ?? 0) - ((b.get('createdAt') as Timestamp | undefined)?.toMillis() ?? 0))[0];
    const all = await members();
    const author = all.get(first?.get('authorId'))?.firstName ?? String(event.get('authorName') ?? '');
    const answers = await answersOf(db, list.id);
    const coming = [...answers.entries()].filter(([, s]) => s === 'yes' || s === 'maybe').map(([id]) => id);
    const recipients = withApp(all, coming).filter((id) => !authors.has(id));
    if (recipients.length === 0) continue;
    sent += await notify(db, send, recipients, announceNotice(list.id, String(event.get('title')), String(event.get('date')), author, lines.size), now);
  }

  // 2. The résumé of the organizer, one an hour at most.
  const changed = await db.collection(BRING_LISTS).where('hasPending', '==', true).get();
  for (const list of changed.docs) {
    const last = list.get('summaryAt') as Timestamp | undefined;
    if (last && now.getTime() - last.toMillis() < SUMMARY_EVERY_MS) continue;
    const pending = (list.get('pending') as BringChange[] | undefined) ?? [];
    await list.ref.update({ pending: [], hasPending: false, summaryAt: Timestamp.fromDate(now) });
    const event = await db.collection('events').doc(list.id).get();
    if (!event.exists || String(event.get('date')) < today) continue;
    const organizer = String(event.get('authorId'));
    const all = await members();
    if (withApp(all, [organizer]).length === 0) continue;
    const names = new Map([...all.values()].map((m) => [m.id, m.firstName]));
    const notice = summaryNotice(list.id, String(event.get('title')), String(event.get('date')), Number(list.get('taken') ?? 0), Number(list.get('lines') ?? 0), pending.filter((c) => c.memberId !== organizer), names);
    if (notice) sent += await notify(db, send, [organizer], notice, now);
  }

  // 3. J-2 (règle 3): what is still free brings the card back up once, and tells those who come, took
  // nothing and did not say « Non concerné » (19/12).
  if (parisHour(now) >= J2_HOUR) {
    const soon = await db.collection(BRING_LISTS).where('date', '==', addDays(today, 2)).get();
    for (const list of soon.docs) {
      if (list.get('j2Done') === true) continue;
      const event = await db.collection('events').doc(list.id).get();
      const lines = event.exists ? await event.ref.collection('bring').get() : null;
      const free = lines ? lines.docs.filter((l) => !isTaken(l)).map((l) => String(l.get('label'))) : [];
      await list.ref.update(free.length > 0 ? { j2Done: true, resurfacedAt: Timestamp.fromDate(now) } : { j2Done: true });
      if (!lines || free.length === 0) continue;
      const takers = new Set(lines.docs.flatMap((l) => takersOf(l.data())));
      const organizer = String(event.get('authorId'));
      const answers = await answersOf(db, list.id);
      const coming = [...answers.entries()].filter(([, s]) => s === 'yes').map(([id]) => id);
      const out = new Set((await event.ref.collection(BRING_OUT).get()).docs.map((d) => d.id));
      const recipients = withApp(await members(), coming).filter((id) => !takers.has(id) && !out.has(id) && id !== organizer);
      if (recipients.length === 0) continue;
      sent += await notify(db, send, recipients, j2Notice(list.id, String(event.get('title')), String(event.get('date')), free), now);
    }
  }
  return sent;
}
