// « Image du jour » et « Ce jour-là » (récit 139): once a day, the featured feed of the French
// Wikipedia gives the image of the day (Wikimedia Commons) and the events of that date.
//
//   thisDay/{AAAA-MM-JJ}   written by the functions only, read by the members. One document a day.
//                          It holds the address of the image on Wikimedia (never a
//                          copy in Storage), its caption in French, its credit (author, licence),
//                          the page of the file, and three events of that date (year and text).
//                          Removed once older than [THIS_DAY_KEPT_DAYS] days (accord de l'admin,
//                          02/12): Wikimedia content only, no data of a member.
//
// Read in arrivalReminder (every 30 min), with no new onSchedule: the first run from 6 h in Paris
// reads the feed; a failure is tried again at the next run; a day without an answer has no
// document, so no card (never the day before shown again). No notice, nothing in the résumé.
//
// The feed is the REST route of the wiki itself (the routes of api.wikimedia.org are being
// replaced by it, 2026). The request carries a generic User-Agent with the address of the
// project, as the policy of Wikimedia asks, and nothing of the family.

import { FieldPath, FieldValue, type Firestore } from 'firebase-admin/firestore';
import { addDays, parisDay } from './logic';

export const THIS_DAY = 'thisDay';

/** From this hour in Paris, the feed of the day is read (the feed is dated in UTC). */
export const THIS_DAY_HOUR = 6;

/** The width asked of Wikimedia: one of its standard thumbnail steps, close to the 1 080 px of the card. */
export const THIS_DAY_WIDTH = 1280;

/** A day older than this many days goes, with its card (no space taken for nothing). */
export const THIS_DAY_KEPT_DAYS = 30;

/** How many events of the date the card shows. */
export const THIS_DAY_EVENTS = 3;

/** 3 Mo: the feed of a day weighs a few hundred Ko. */
export const MAX_FEED_BYTES = 3_000_000;

export const THIS_DAY_USER_AGENT = 'Familia/1.0 (https://github.com/Bidaboss/Familia)';

export interface ThisDayEvent {
  year: number;
  text: string;
}

/** What thisDay/{day} holds, before createdAt. */
export interface ThisDay {
  day: string;
  imageUrl: string | null;
  /** The size of the original, for its shape (very wide or very tall); null when unknown. */
  imageWidth: number | null;
  imageHeight: number | null;
  caption: string | null;
  author: string | null;
  license: string | null;
  licenseUrl: string | null;
  pageUrl: string | null;
  events: ThisDayEvent[];
  eventsUrl: string;
  source: 'wikipedia-fr';
}

export type FeedFetcher = (url: string) => Promise<unknown>;

/** The featured feed of the French Wikipedia for [day] (AAAA-MM-JJ). */
export function feedUrl(day: string): string {
  const [y, m, d] = day.split('-');
  return `https://fr.wikipedia.org/api/rest_v1/feed/featured/${y}/${m}/${d}`;
}

const MONTHS = ['janvier', 'février', 'mars', 'avril', 'mai', 'juin', 'juillet', 'août', 'septembre', 'octobre', 'novembre', 'décembre'];

/** The page « 2 décembre » of the French Wikipedia, where the events come from (their credit). */
export function eventsPageUrl(day: string): string {
  const [, m, d] = day.split('-').map(Number);
  const title = `${d === 1 ? '1er' : d}_${MONTHS[m - 1]}`;
  return `https://fr.wikipedia.org/wiki/${encodeURIComponent(title)}`;
}

/** A text of the feed made plain: no tag, one space, at most [max] characters. */
export function plain(value: unknown, max: number): string | null {
  if (typeof value !== 'string') return null;
  const text = value
    .replace(/<[^>]*>/g, ' ')
    .replace(/&nbsp;|&#160;/g, ' ')
    .replace(/&amp;/g, '&').replace(/&quot;/g, '"').replace(/&#39;/g, "'").replace(/&lt;/g, '<').replace(/&gt;/g, '>')
    .replace(/\s+/g, ' ')
    .trim();
  if (!text) return null;
  return text.length > max ? `${text.slice(0, max - 1).trimEnd()}…` : text;
}

/** An address kept only when it is https on a host of Wikimedia (the card opens nothing else). */
export function wikimediaUrl(value: unknown, hosts: string[]): string | null {
  if (typeof value !== 'string') return null;
  try {
    const url = new URL(value.startsWith('//') ? `https:${value}` : value);
    return url.protocol === 'https:' && hosts.includes(url.hostname) ? url.href : null;
  } catch {
    return null;
  }
}

/**
 * The thumbnail of [width] px: Commons makes it from the address of any thumbnail by changing
 * its « NNNpx- ». An image narrower than [width] is taken whole (never enlarged).
 */
export function thumbnailAt(thumbnail: string | null, original: string | null, originalWidth: unknown, width: number): string | null {
  if (typeof originalWidth === 'number' && originalWidth > 0 && originalWidth <= width) return original ?? thumbnail;
  if (thumbnail && /\/thumb\//.test(thumbnail) && /\/\d+px-[^/]+$/.test(thumbnail)) {
    return thumbnail.replace(/\/\d+px-([^/]+)$/, `/${width}px-$1`);
  }
  return thumbnail ?? original;
}

/** « Fichier:Lac_de_montagne au matin.jpg » gives « Lac de montagne au matin ». */
export function fileTitle(value: unknown): string | null {
  if (typeof value !== 'string') return null;
  const name = value.replace(/^(Fichier|File|Image)\s*:/i, '').replace(/\.[A-Za-z0-9]{2,5}$/, '').replace(/_/g, ' ');
  return plain(name, 400);
}

type Json = Record<string, unknown>;
const dimension = (v: unknown): number | null => (typeof v === 'number' && Number.isInteger(v) && v > 0 ? v : null);
const obj = (v: unknown): Json | null => (v && typeof v === 'object' && !Array.isArray(v) ? v as Json : null);

/**
 * The children see the card too (relecture renfort C4): an event about a war, an attack, a disaster
 * or deaths is left out, the card takes another one of that date. A simple list of words, kept wide.
 */
const SAD_WORDS = /(?<!\p{L})(guerres?|attentats?|massacres?|g[ée]nocides?|tu[ée]e?s|morts?|meurtres?|assassin[ée]?e?s?|assassinats?|ex[ée]cut[ée]e?s?|ex[ée]cutions?|bombardements?|bombes?|catastrophes?|s[ée]ismes?|tremblements? de terre|tsunamis?|explosions?|accidents?|crash|naufrages?|incendies?|[ée]pid[ée]mies?|victimes?|otages?|terroristes?|fusill[ée]e?s?|d[ée]c[èe]s|bataille|batailles|invasions?|d[ée]portations?|pogroms?|émeutes?|emeutes?|suicides?)(?!\p{L})/iu;

export function isSad(text: string): boolean {
  return SAD_WORDS.test(text.normalize('NFC'));
}

/** [count] events spread over the list, from the oldest to the most recent, none of them sad. */
export function pickEvents(onthisday: unknown, count: number): ThisDayEvent[] {
  if (!Array.isArray(onthisday)) return [];
  const all = onthisday
    .map((e) => obj(e))
    .filter((e): e is Json => e !== null)
    .map((e) => ({ year: typeof e.year === 'number' ? e.year : Number(e.year), text: plain(e.text, 300) }))
    .filter((e): e is ThisDayEvent => Number.isInteger(e.year) && e.text !== null && !isSad(e.text))
    .sort((a, b) => a.year - b.year);
  if (all.length <= count) return all;
  // The first, the last, and evenly between: the card tells several centuries.
  return Array.from({ length: count }, (_, i) => all[Math.round((i * (all.length - 1)) / (count - 1))]);
}

/** What the card shows, from the feed of [day]; null when the feed gives neither image nor event. */
export function thisDayFrom(feed: unknown, day: string): ThisDay | null {
  const root = obj(feed);
  if (!root) return null;
  const image = obj(root.image);
  const upload = ['upload.wikimedia.org'];
  const commons = ['commons.wikimedia.org'];
  const thumb = wikimediaUrl(obj(image?.thumbnail)?.source, upload);
  const original = wikimediaUrl(obj(image?.image)?.source, upload);
  const imageUrl = image ? thumbnailAt(thumb, original, obj(image.image)?.width, THIS_DAY_WIDTH) : null;
  // The caption in French: the description when it is in French, else the caption of the file,
  // else the name of the file (never an empty text, spec of the card).
  const description = obj(image?.description);
  const caption = (description && (description.lang ?? 'fr') === 'fr' ? plain(description.text ?? description.html, 400) : null)
    ?? plain(obj(obj(obj(image?.structured)?.captions))?.fr, 400)
    ?? fileTitle(image?.title);
  const license = obj(image?.license);
  const events = pickEvents(root.onthisday, THIS_DAY_EVENTS);
  if (!imageUrl && events.length === 0) return null;
  return {
    day,
    imageUrl,
    imageWidth: imageUrl ? dimension(obj(image?.image)?.width) : null,
    imageHeight: imageUrl ? dimension(obj(image?.image)?.height) : null,
    caption: imageUrl ? caption : null,
    author: imageUrl ? plain(obj(image?.artist)?.text ?? obj(image?.artist)?.html ?? obj(image?.credit)?.text, 200) : null,
    license: imageUrl ? plain(license?.type, 80) : null,
    licenseUrl: imageUrl ? wikimediaUrl(license?.url, ['creativecommons.org', 'commons.wikimedia.org', 'en.wikipedia.org', 'fr.wikipedia.org']) : null,
    pageUrl: imageUrl ? wikimediaUrl(image?.file_page, commons) : null,
    events,
    eventsUrl: eventsPageUrl(day),
    source: 'wikipedia-fr',
  };
}

/** Reads the feed: 15 s and 3 Mo at most, no cookie, nothing of the family sent. Throws on failure. */
export const fetchFeed: FeedFetcher = async (url) => {
  const res = await fetch(url, {
    signal: AbortSignal.timeout(15_000),
    headers: { 'User-Agent': THIS_DAY_USER_AGENT, Accept: 'application/json' },
  });
  if (!res.ok) throw new Error(`feed ${res.status}`);
  const length = Number(res.headers.get('content-length') ?? 0);
  if (length > MAX_FEED_BYTES) throw new Error('feed too big');
  // Read piece by piece and stop past the limit, whatever the headers said.
  const chunks: Uint8Array[] = [];
  let size = 0;
  const reader = res.body?.getReader();
  if (reader) {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      size += value.byteLength;
      if (size > MAX_FEED_BYTES) {
        await reader.cancel();
        throw new Error('feed too big');
      }
      chunks.push(value);
    }
  }
  return JSON.parse(Buffer.concat(chunks).toString('utf8'));
};

function parisHour(now: Date): number {
  return Number(new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/Paris', hour: '2-digit', hourCycle: 'h23' }).format(now));
}

/** Removes the days older than [THIS_DAY_KEPT_DAYS] days before [today]. Returns how many went. */
export async function purgeOldDays(db: Firestore, today: string): Promise<number> {
  const cutoff = addDays(today, -THIS_DAY_KEPT_DAYS);
  const old = await db.collection(THIS_DAY).where(FieldPath.documentId(), '<', cutoff).limit(200).get();
  if (old.empty) return 0;
  const batch = db.batch();
  old.docs.forEach((d) => batch.delete(d.ref));
  await batch.commit();
  return old.size;
}

/**
 * The run of every 30 minutes: from [THIS_DAY_HOUR] in Paris, the day without its document first
 * removes the days older than 30 days, then reads the feed and writes the day. One read only once
 * the day is written. A failure or an empty feed writes nothing: the next run tries again, until
 * the end of the day. Returns what was written.
 */
export async function readThisDay(db: Firestore, fetcher: FeedFetcher, now: Date): Promise<ThisDay | null> {
  if (parisHour(now) < THIS_DAY_HOUR) return null;
  const day = parisDay(now);
  const ref = db.collection(THIS_DAY).doc(day);
  if ((await ref.get()).exists) return null;
  try {
    await purgeOldDays(db, day);
  } catch (e) {
    console.warn('thisDay purge', e instanceof Error ? e.message : e);
  }
  let found: ThisDay | null;
  try {
    found = thisDayFrom(await fetcher(feedUrl(day)), day);
  } catch (e) {
    console.warn('thisDay', day, e instanceof Error ? e.message : e);
    return null;
  }
  if (!found) return null;
  try {
    await ref.create({ ...found, createdAt: FieldValue.serverTimestamp() });
  } catch (e) {
    // ALREADY_EXISTS (6): another run wrote it in between. Anything else is said in the logs.
    if ((e as { code?: unknown })?.code !== 6) console.error('thisDay write', day, e);
    return null;
  }
  return found;
}
