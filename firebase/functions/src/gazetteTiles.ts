// Chaque tuile de la gazette prévient la famille (l'admin, 18/12). The publications of the members
// already did (récit 147, gazetteNotices.ts), and so did the events, « À apporter », the polls, the
// birthdays, the actualités and the trips' story, films and photos. This adds the tiles that came
// in silence:
//   - « Léon a ajouté une envie »: the first wish shown to its person, once a person and a day;
//   - a new recipe; a new « Qui est-ce ? »;
//   - photos added to the album of an event, once an album and a day;
//   - « le mot de l'étape » of a trip, to those who read the trip;
//   - the défi of the month launched; « Notre année » of the 31/12; « Image du jour ».
//
// Each one is a notice of the gazette like a new publication (newPost): the night waits for 8 h,
// never held by the cap of 3 an hour, and it follows « Nouvelles publications » (récit 153): a member
// who chose « Une fois par jour » finds it in the résumé of 18 h instead. Never its author, never a
// child without the app, only who sees the tile. A tap opens the tile (gazetteThreadId).
//
//   gazetteTileNotices/{key}  one per tile told, written by the functions only: { at, threadId,
//                             title, body, recipientIds }. Its key makes the tile ring once (a
//                             second wish of the day, a retried trigger); the résumé reads it.
//                             Kept 3 days, then purged by the résumé.
//
// Each family runs its own triggers and tasks (familyScope): a tile never rings in another family.

import { Timestamp, type Firestore } from 'firebase-admin/firestore';
import { preview } from './goodNews';
import { concerns, parisDay, type EventData, type Member, type Notice } from './logic';
import { deliver, noticeTime } from './prefs';
import type { Sender } from './store';
import { gazetteTag } from './gazetteNotices';

export const TILE_NOTICES = 'gazetteTileNotices';

/** How long a tile told is kept for the résumé and against a second ring. */
export const TILE_NOTICE_KEEP_MS = 3 * 24 * 60 * 60 * 1000;

/** A tile to tell: its thread (what a tap opens), what the notice says, and who hears it. */
export interface TileNews {
  threadId: string;
  title: string;
  body: string;
  recipientIds: string[];
}

/** The notice of a tile: a notice of the gazette, ringing like a new publication (récit 147). */
export function tileNotice(news: Pick<TileNews, 'threadId' | 'title' | 'body'>): Notice {
  return { channel: 'comments', title: news.title, body: news.body, gazetteThreadId: news.threadId, tag: gazetteTag(news.threadId), newPost: true };
}

/** The members with the app, with what the rules of each tile need. */
async function membersWithApp(db: Firestore): Promise<Member[]> {
  const docs = await db.collection('members').get();
  return docs.docs
    .filter((d) => d.get('profile') !== 'childWithoutApp')
    .map((d) => ({
      id: d.id,
      firstName: String(d.get('firstName') ?? ''),
      profile: d.get('profile'),
      householdId: (d.get('householdId') as string | null | undefined) ?? null,
      parentIds: (d.get('parentIds') as string[] | undefined) ?? [],
      uid: null,
    }));
}

/**
 * Tells [news] once for [key]: the first call writes gazetteTileNotices/{key} and sends, any other
 * (a second wish of the day, a retried trigger) does nothing. Returns the phones reached.
 */
export async function announceTile(db: Firestore, send: Sender, key: string, news: TileNews, now: Date = noticeTime()): Promise<number> {
  const recipientIds = [...new Set(news.recipientIds)].sort();
  if (recipientIds.length === 0) return 0;
  try {
    await db.collection(TILE_NOTICES).doc(key.replace(/\//g, ':')).create({
      at: Timestamp.fromDate(now), threadId: news.threadId, title: news.title, body: news.body, recipientIds,
    });
  } catch (e) {
    // ALREADY_EXISTS (6): this tile has rung already.
    if ((e as { code?: unknown })?.code === 6) return 0;
    throw e;
  }
  return deliver(db, send, recipientIds, tileNotice(news), now);
}

function everyoneBut(members: Member[], ...ids: (string | null | undefined)[]): string[] {
  return members.map((m) => m.id).filter((id) => !ids.includes(id));
}

function nameOf(members: Member[], id: string | null | undefined, fallback: string): string {
  const name = members.find((m) => m.id === id)?.firstName.trim();
  return name ? name : fallback;
}

// --- The tiles ----------------------------------------------------------------------------------

/** What the server reads of a wish (giftLists/{l}/items/{i}). */
export interface WishTileData {
  title?: string;
  authorId?: string;
  visibleToBeneficiary?: boolean;
}

/**
 * A new wish: « Léon a ajouté une envie », once for Léon and the day (one tile a person and a day,
 * FeedWishes.kt). Only a wish of a list « wishes » shown to its person: an idea the others keep for
 * them never rings. Never Léon, never who wrote it.
 */
export async function announceWish(db: Firestore, send: Sender, listId: string, item: WishTileData | undefined, now: Date = noticeTime()): Promise<number> {
  if (!item || item.visibleToBeneficiary !== true) return 0;
  const list = await db.collection('giftLists').doc(listId).get();
  const beneficiaryId = list.get('beneficiaryId');
  if (list.get('kind') !== 'wishes' || typeof beneficiaryId !== 'string') return 0;
  const members = await membersWithApp(db);
  const day = parisDay(now);
  const name = nameOf(members, beneficiaryId, 'Quelqu\'un');
  return announceTile(db, send, `wishes:${beneficiaryId}:${day}`, {
    threadId: `wishes:${beneficiaryId}:${day}`,
    title: `${name} a ajouté une envie`,
    body: preview(String(item.title ?? '')),
    recipientIds: everyoneBut(members, beneficiaryId, item.authorId),
  }, now);
}

/** A new recipe: « Inès a ajouté une recette ». */
export async function announceRecipe(db: Firestore, send: Sender, recipeId: string, recipe: { title?: unknown; authorId?: unknown; authorName?: unknown } | undefined, now: Date = noticeTime()): Promise<number> {
  if (!recipe || typeof recipe.title !== 'string') return 0;
  const members = await membersWithApp(db);
  const authorId = typeof recipe.authorId === 'string' ? recipe.authorId : null;
  const name = typeof recipe.authorName === 'string' && recipe.authorName.trim() !== '' ? recipe.authorName.trim() : nameOf(members, authorId, 'Quelqu\'un');
  return announceTile(db, send, `recipe:${recipeId}`, {
    threadId: `recipe:${recipeId}`,
    title: `${name} a ajouté une recette`,
    body: preview(recipe.title),
    recipientIds: everyoneBut(members, authorId),
  }, now);
}

/** A new « Qui est-ce ? »: « Noé lance un Qui est-ce ? ». */
export async function announceWhoIsIt(db: Firestore, send: Sender, postId: string, post: { authorId?: unknown; authorName?: unknown } | undefined, now: Date = noticeTime()): Promise<number> {
  if (!post) return 0;
  const members = await membersWithApp(db);
  const authorId = typeof post.authorId === 'string' ? post.authorId : null;
  const name = typeof post.authorName === 'string' && post.authorName.trim() !== '' ? post.authorName.trim() : nameOf(members, authorId, 'Quelqu\'un');
  return announceTile(db, send, `whoisit:${postId}`, {
    threadId: `whoisit:${postId}`,
    title: `${name} lance un « Qui est-ce ? »`,
    body: 'Devine qui est sur la photo.',
    recipientIds: everyoneBut(members, authorId),
  }, now);
}

/**
 * Photos added to the album of an event: « Camille a ajouté des photos », once an album and a day
 * (one tile an album and a day, FeedAlbums.kt). Only who the event concerns, as in the Planning.
 */
export async function announceEventPhotos(db: Firestore, send: Sender, eventId: string, authorId: string, now: Date = noticeTime()): Promise<number> {
  const event = (await db.collection('events').doc(eventId).get()).data() as (EventData & { authorId?: string }) | undefined;
  if (!event) return 0;
  const members = await membersWithApp(db);
  const day = parisDay(now);
  const seeing = members.filter((m) => m.id === event.authorId || concerns(event, m, members)).map((m) => m.id);
  return announceTile(db, send, `album:events:${eventId}:${day}`, {
    threadId: `album:events:${eventId}:${day}`,
    title: `${nameOf(members, authorId, 'Quelqu\'un')} a ajouté des photos`,
    body: `Album : ${String(event.title ?? '').trim() || 'un événement'}`,
    recipientIds: seeing.filter((id) => id !== authorId),
  }, now);
}

/** « Le mot de l'étape » (récit 88): to those who read the trip, never a trip hidden from them. */
export async function announceStepWord(db: Firestore, send: Sender, tripId: string, stepId: string, word: { text?: unknown; authorId?: unknown; authorName?: unknown } | undefined, now: Date = noticeTime()): Promise<number> {
  if (!word) return 0;
  const trip = await db.collection('trips').doc(tripId).get();
  if (!trip.exists) return 0;
  const readers = new Set((trip.get('readerIds') as unknown[] | undefined ?? []).filter((id): id is string => typeof id === 'string'));
  const members = await membersWithApp(db);
  const authorId = typeof word.authorId === 'string' ? word.authorId : null;
  const name = typeof word.authorName === 'string' && word.authorName.trim() !== '' ? word.authorName.trim() : nameOf(members, authorId, 'Quelqu\'un');
  const title = String(trip.get('title') ?? '').trim();
  return announceTile(db, send, `word:${tripId}:${stepId}`, {
    threadId: `word:${tripId}:${stepId}`,
    title: title ? `${title} : le mot de l'étape` : 'Le mot de l\'étape',
    body: `${name} : ${preview(typeof word.text === 'string' ? word.text : '')}`.replace(/ : $/, ''),
    recipientIds: members.map((m) => m.id).filter((id) => readers.has(id) && id !== authorId),
  }, now);
}

/** The défi of [month] just launched (récit 35 ter): the whole family. */
export async function announceDefi(db: Firestore, send: Sender, month: string, now: Date = noticeTime()): Promise<number> {
  const defi = await db.collection('defis').doc(month).get();
  if (!defi.exists) return 0;
  const emoji = String(defi.get('emoji') ?? '').trim();
  const title = String(defi.get('title') ?? '').trim();
  return announceTile(db, send, `defi:${month}`, {
    threadId: `defi:${month}`,
    title: `Nouveau défi du mois${title ? ` : ${title}` : ''}${emoji ? ` ${emoji}` : ''}`,
    body: preview(String(defi.get('sentence') ?? '')),
    recipientIds: (await membersWithApp(db)).map((m) => m.id),
  }, now);
}

/** « Notre année » of the 31/12 (récit 154): the whole family. */
export async function announceYearTile(db: Firestore, send: Sender, year: number, now: Date = noticeTime()): Promise<number> {
  return announceTile(db, send, `year:${year}`, {
    threadId: `year:${year}`,
    title: `Notre année ${year}`,
    body: 'L\'histoire de notre année vous attend dans la gazette.',
    recipientIds: (await membersWithApp(db)).map((m) => m.id),
  }, now);
}

/** « Image du jour » (récit 139), read at 6 h: the whole family, at 8 h for those who sleep. */
export async function announceThisDay(db: Firestore, send: Sender, day: string, caption: string | null, now: Date = noticeTime()): Promise<number> {
  return announceTile(db, send, `thisDay:${day}`, {
    threadId: `thisDay:${day}`,
    title: 'L\'image du jour',
    body: caption ? preview(caption) : 'Et ce qui s\'est passé un jour comme aujourd\'hui.',
    recipientIds: (await membersWithApp(db)).map((m) => m.id),
  }, now);
}

// --- The résumé of 18 h (récit 153) --------------------------------------------------------------

/** What the résumé reads of a tile told. */
export interface DigestTile {
  threadId: string;
  title: string;
  body: string;
  recipientIds: string[];
}

/** The tiles told in [from, to) (the résumé's day); the ones older than [TILE_NOTICE_KEEP_MS] go. */
export async function tilesForDigest(db: Firestore, from: number, to: number): Promise<DigestTile[]> {
  const docs = await db.collection(TILE_NOTICES)
    .where('at', '>=', Timestamp.fromMillis(from))
    .where('at', '<', Timestamp.fromMillis(to))
    .orderBy('at')
    .get();
  return docs.docs
    .map((d) => d.data() as DigestTile)
    .filter((t) => typeof t.threadId === 'string' && Array.isArray(t.recipientIds));
}

/** Removes the tiles told before [now] minus [TILE_NOTICE_KEEP_MS]. */
export async function purgeOldTileNotices(db: Firestore, now: Date): Promise<number> {
  const old = await db.collection(TILE_NOTICES).where('at', '<', Timestamp.fromMillis(now.getTime() - TILE_NOTICE_KEEP_MS)).limit(400).get();
  if (old.empty) return 0;
  const batch = db.batch();
  for (const d of old.docs) batch.delete(d.ref);
  await batch.commit();
  return old.size;
}
