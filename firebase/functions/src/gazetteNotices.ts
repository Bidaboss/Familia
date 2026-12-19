// La gazette, les notifications (brief §6, récits 117, 119 et 147). Grouped, never one ring per comment:
// - a new publication tells the whole family (récit 147, « Camille a publié dans la gazette »), never
//   held back by the cap of 3 an hour; the members it names hear « t'a nommé » instead, and an edit
//   tells only those it newly names, never the family again. A member who chose « Nouvelles
//   publications : Une fois par jour » (récit 153) gets instead one résumé at 18 h
//   (sendGazetteDigest), only when someone else published; a mention still rings at once;
// - a comment on a card tells the members it names (« t'a nommé »), the author of the publication
//   (« a commenté ta publication ») and those who already commented or reacted (« a aussi commenté »);
// - a reaction tells the author of the publication, one notice an hour at most for a publication
//   (récit 147): the first at once, the next ones of the hour together when the hour is over.
// Only the members who see the card are told (the same as seesThread in firestore.rules): never the
// member of a card « wishes:{him} », never a trip one does not read. Never the one who wrote it, never
// a child without the app. Each notice carries the tag of its card, so a second comment replaces the
// first on the phone; deliver (prefs.ts) holds the night from 22 h to 8 h (mentions too, récit 119),
// keeps 3 rings an hour at most and groups the rest. A tap opens the card (gazetteThreadId).

import { Timestamp, type Firestore } from 'firebase-admin/firestore';
import { preview } from './goodNews';
import type { Notice } from './logic';
import type { Sender } from './store';
import { mentionTitle, namedIn, newlyNamed } from './mentions';
import { deliver, loadPrefs, noticeTime } from './prefs';
import { type DigestTile, purgeOldTileNotices, tilesForDigest } from './gazetteTiles';

/** What the server reads of a comment of the gazette. */
export interface GazetteCommentData {
  text: string;
  authorId: string;
  authorName: string;
  mentionIds?: string[];
}

/** What the server reads of a publication. */
export interface GazettePostNoticeData {
  authorId: string;
  authorName: string;
  text?: string;
  photoIds?: string[];
  mentionIds?: string[];
  loc?: { label?: string };
}

export interface GazetteMessage {
  recipientIds: string[];
  notice: Notice;
}

/** The tag of a card's notices: a new one replaces the last on the phone, and the burst keeps the last. */
export function gazetteTag(threadId: string): string {
  return `gazette:${threadId}`;
}

function gazetteNotice(threadId: string, title: string, body: string, named: boolean): Notice {
  return { channel: 'comments', title, body, gazetteThreadId: threadId, tag: gazetteTag(threadId), ...(named ? { named: true } : {}) };
}

/**
 * Who is told of a comment of [comment] on the card [threadId]: among [viewers] (who see the card
 * and have the app), the members it names, then the author of the publication ([postAuthorId], for
 * a card « post:{id} »), then the earlier commenters and those who reacted. Each member once, never
 * the commenter.
 */
export function gazetteCommentMessages(
  threadId: string,
  comment: GazetteCommentData,
  viewers: Set<string>,
  /** Who commented before, and who reacted (récit 147): they follow the card. */
  earlierIds: string[],
  post: { authorId: string; authorName: string } | null,
): GazetteMessage[] {
  const named = namedIn(comment, viewers);
  const told = new Set<string>([comment.authorId, ...named]);
  const author = post && viewers.has(post.authorId) && !told.has(post.authorId) ? post.authorId : null;
  if (author) told.add(author);
  const others = [...new Set(earlierIds)].filter((id) => viewers.has(id) && !told.has(id)).sort();
  const body = preview(comment.text);
  const messages: GazetteMessage[] = [];
  if (named.length > 0) messages.push({ recipientIds: named, notice: gazetteNotice(threadId, mentionTitle(comment.authorName), body, true) });
  if (author) messages.push({ recipientIds: [author], notice: gazetteNotice(threadId, `${comment.authorName} a commenté ta publication`, body, false) });
  if (others.length > 0) {
    const title = post && post.authorId !== comment.authorId
      ? `${comment.authorName} a aussi commenté la publication de ${post.authorName}`
      : post
        ? `${comment.authorName} a aussi commenté sa publication`
        : `${comment.authorName} a aussi commenté dans la gazette`;
    messages.push({ recipientIds: others, notice: gazetteNotice(threadId, title, body, false) });
  }
  return messages;
}

/** « Camille t'a nommé dans sa publication », and the start of its text (or of its place, or « 📷 »). */
export function gazettePostMentionMessage(postId: string, before: GazettePostNoticeData | undefined, after: GazettePostNoticeData, viewers: Set<string>): GazetteMessage | null {
  const named = newlyNamed(before, after, after.authorId, viewers);
  if (named.length === 0) return null;
  const threadId = `post:${postId}`;
  return { recipientIds: named, notice: gazetteNotice(threadId, `${after.authorName} t'a nommé dans sa publication`, postBody(after), true) };
}

/** The start of a publication: its text, or « 📷 2 photos », or its place. */
function postBody(post: GazettePostNoticeData): string {
  const text = preview(post.text ?? '');
  const photos = post.photoIds?.length ?? 0;
  return text || (photos > 0 ? (photos === 1 ? '📷 Une photo' : `📷 ${photos} photos`) : post.loc?.label ? `📍 ${post.loc.label}` : '');
}

/**
 * « Camille a publié dans la gazette » to the whole family (récit 147): every member of [viewers]
 * but its author and the members it names (they hear « t'a nommé »). Never held back by the cap.
 */
export function gazetteNewPostMessage(postId: string, post: GazettePostNoticeData, viewers: Set<string>): GazetteMessage | null {
  const named = new Set(newlyNamed(undefined, post, post.authorId, viewers));
  const recipientIds = [...viewers].filter((id) => id !== post.authorId && !named.has(id)).sort();
  if (recipientIds.length === 0) return null;
  const threadId = `post:${postId}`;
  return { recipientIds, notice: { ...gazetteNotice(threadId, `${post.authorName} a publié dans la gazette`, postBody(post), false), newPost: true, actions: 'like' } };
}

/** « Inès a réagi à ta publication », « Inès et 2 autres ont réagi à ta publication ». */
export function gazetteReactionTitle(names: string[]): string {
  if (names.length <= 1) return `${names[0] ?? 'Quelqu\'un'} a réagi à ta publication`;
  const others = names.length - 1;
  return `${names[0]} et ${others} ${others === 1 ? 'autre' : 'autres'} ont réagi à ta publication`;
}

/** Who reacted in [after] and had not in [before], never [authorId] (one's own J'aime tells nobody). */
export function newReactors(before: Record<string, unknown> | undefined, after: Record<string, unknown> | undefined, authorId: string): string[] {
  const had = new Set(Object.keys(before ?? {}));
  return Object.keys(after ?? {}).filter((id) => !had.has(id) && id !== authorId).sort();
}

/** One notice of reactions an hour at most for a publication (récit 147). */
export const REACTION_NOTICE_MS = 60 * 60 * 1000;

/** gazetteReactNotices/{threadId}: when its author was last told, and who reacted since. Server only. */
const REACT_NOTICES = 'gazetteReactNotices';

/** The members with the app: a child without it is never told. */
async function membersWithApp(db: Firestore): Promise<string[]> {
  const members = await db.collection('members').select('profile').get();
  return members.docs.filter((d) => d.get('profile') !== 'childWithoutApp').map((d) => d.id);
}

/**
 * Who sees the card [threadId], among [withApp]: the server side of seesThread (firestore.rules).
 * A card of an unknown kind is seen by nobody, so it tells nobody.
 */
export async function gazetteThreadViewers(db: Firestore, threadId: string, withApp: string[]): Promise<Set<string>> {
  const [kind, first = '', second = ''] = threadId.split(':');
  const all = new Set(withApp);
  const among = (ids: unknown) => new Set((Array.isArray(ids) ? ids : []).filter((id): id is string => typeof id === 'string' && all.has(id)));
  switch (kind) {
    // An event and a recipe keep their comments on themselves today (takesComments), but are seen by all.
    case 'event': case 'recipe': case 'birthday': case 'weekly': case 'deal':
      return all;
    case 'post':
      return first !== '' && (await db.collection('gazettePosts').doc(first).get()).exists ? all : new Set();
    // « Qui est-ce ? » (retour du 29/11): the whole family, while its photo is there.
    case 'whoisit':
      return first !== '' && (await db.collection('whoIsIt').doc(first).get()).exists ? all : new Set();
    // « L'histoire sans fin » (récit 158): the whole family, once revealed (no J'aime before).
    case 'tale':
      return first !== '' && (await db.collection('tales').doc(first).get()).get('status') === 'revealed' ? all : new Set();
    case 'album':
      if (first === 'events') return all;
      if (first === 'trips' && second !== '') return among((await db.collection('trips').doc(second).get()).get('readerIds'));
      return new Set();
    case 'film':
      return first === '' ? new Set() : among((await db.collection('trips').doc(first).get()).get('readerIds'));
    case 'wishes':
      return first === '' ? new Set() : new Set([...all].filter((id) => id !== first));
    case 'help': case 'poll': {
      if (first === '') return new Set();
      // « help »: a coup de main of before; « poll »: one asked by sondage (récit 129 bis).
      const request = await db.collection(kind === 'help' ? 'helpRequests' : 'polls').doc(first).get();
      if (!request.exists) return new Set();
      const owner = (await db.doc('config/family').get()).get('ownerMemberId');
      const viewers = among(request.get('viewerIds'));
      if (typeof owner === 'string' && all.has(owner)) viewers.add(owner);
      return viewers;
    }
    default:
      return new Set();
  }
}

/** The trip of a thread a guest may write in (album:trips:{t}:…, photo:trips:{t}:…, film:{t}:…, story:{t}:…), or null. */
export function guestThreadTrip(threadId: string): string | null {
  const parts = threadId.split(':');
  if ((parts[0] === 'album' || parts[0] === 'photo') && parts[1] === 'trips') return parts[2] || null;
  if (parts[0] === 'film' || parts[0] === 'story') return parts[1] || null;
  return null;
}

/** The name a trip gives its guest « guest:{uid} » (trip.guestNames), never the one they typed. */
export async function guestName(db: Firestore, threadId: string, authorId: string): Promise<string> {
  const tripId = guestThreadTrip(threadId);
  const uid = authorId.slice('guest:'.length);
  // trips/{t}/guests/{uid} (audit F1), else the old guestNames of the trip.
  const trip = tripId ? db.collection('trips').doc(tripId) : null;
  const own = trip ? (await trip.collection('guests').doc(uid).get()).get('name') : null;
  const names = trip && typeof own !== 'string' ? (await trip.get()).get('guestNames') : null;
  const name = typeof own === 'string' ? own : names && typeof names === 'object' ? (names as Record<string, unknown>)[uid] : null;
  return typeof name === 'string' && name.trim() !== '' ? name.trim().slice(0, 40) : 'Un suiveur du voyage';
}

/** A new comment on a card of the gazette: the people concerned are told, grouped. */
export async function notifyGazetteComment(
  db: Firestore, send: Sender, threadId: string, commentId: string, comment: GazetteCommentData, now: Date = noticeTime(),
): Promise<number> {
  if (typeof comment?.authorId !== 'string' || typeof comment.text !== 'string') return 0;
  const viewers = await gazetteThreadViewers(db, threadId, await membersWithApp(db));
  if (viewers.size === 0) return 0;
  const thread = db.collection('gazetteThreads').doc(threadId);
  const earlier = await thread.collection('comments').select('authorId').get();
  const commenters = earlier.docs.filter((d) => d.id !== commentId).map((d) => d.get('authorId')).filter((id): id is string => typeof id === 'string');
  // Those who reacted follow the card too (récit 147).
  const reactions = (await thread.get()).get('reactions');
  const reactors = reactions && typeof reactions === 'object' ? Object.keys(reactions as Record<string, unknown>) : [];
  const earlierIds = [...commenters, ...reactors];
  let post: { authorId: string; authorName: string } | null = null;
  if (threadId.startsWith('post:')) {
    const doc = await db.collection('gazettePosts').doc(threadId.slice('post:'.length)).get();
    const authorId = doc.get('authorId');
    if (typeof authorId === 'string') post = { authorId, authorName: String(doc.get('authorName') ?? '') };
  }
  // Voyage partagé (DEV-9): a guest's own authorName is never trusted, the trip names them.
  const signed = comment.authorId.startsWith('guest:') ? { ...comment, authorName: await guestName(db, threadId, comment.authorId) } : comment;
  let sent = 0;
  for (const { recipientIds, notice } of gazetteCommentMessages(threadId, signed, viewers, earlierIds, post)) {
    sent += await deliver(db, send, recipientIds, notice, now);
  }
  return sent;
}

/**
 * A publication written or edited: the members it newly names are told; a new one tells the whole
 * family besides (récit 147), an edit never does.
 */
export async function notifyGazettePostMentions(
  db: Firestore, send: Sender, postId: string, before: GazettePostNoticeData | undefined, after: GazettePostNoticeData | undefined, now: Date = noticeTime(),
): Promise<number> {
  if (!after || typeof after.authorId !== 'string') return 0;
  const viewers = new Set(await membersWithApp(db));
  let sent = 0;
  const message = gazettePostMentionMessage(postId, before, after, viewers);
  if (message) sent += await deliver(db, send, message.recipientIds, message.notice, now);
  const family = before === undefined ? gazetteNewPostMessage(postId, after, viewers) : null;
  if (family) sent += await deliver(db, send, family.recipientIds, family.notice, now);
  return sent;
}

/** The author of the publication of [threadId], if it is a publication still there. */
async function postAuthor(db: Firestore, threadId: string): Promise<string | null> {
  if (!threadId.startsWith('post:')) return null;
  const doc = await db.collection('gazettePosts').doc(threadId.slice('post:'.length)).get();
  const authorId = doc.get('authorId');
  return doc.exists && typeof authorId === 'string' ? authorId : null;
}

async function firstNames(db: Firestore, ids: string[]): Promise<string[]> {
  if (ids.length === 0) return [];
  const docs = await db.getAll(...ids.map((id) => db.collection('members').doc(id)));
  return docs.map((d, i) => String(d.get('firstName') ?? ids[i]));
}

async function sendReactions(db: Firestore, send: Sender, threadId: string, authorId: string, reactorIds: string[], now: Date): Promise<number> {
  const names = await firstNames(db, reactorIds);
  const notice = gazetteNotice(threadId, gazetteReactionTitle(names), '', false);
  return deliver(db, send, [authorId], { ...notice, body: names.join(', '), reaction: true }, now);
}

/**
 * The J'aime of a card changed: the author of the publication hears who reacted (récit 147), at
 * once if not told in the last hour, else with the others of the hour when it is over
 * ([sendHeldGazetteReactions]). One's own reaction tells nobody; a reaction taken back neither.
 */
export async function notifyGazetteReactions(
  db: Firestore, send: Sender, threadId: string, before: Record<string, unknown> | undefined, after: Record<string, unknown> | undefined, now: Date = noticeTime(),
): Promise<number> {
  // The server writes the thread too (commentCount, last): nothing new, no read.
  if (newReactors(before, after, '').length === 0) return 0;
  const authorId = await postAuthor(db, threadId);
  if (!authorId) return 0;
  const added = newReactors(before, after, authorId);
  if (added.length === 0) return 0;
  if (!(await membersWithApp(db)).includes(authorId)) return 0;
  const ref = db.collection(REACT_NOTICES).doc(threadId);
  const ringNow = await db.runTransaction(async (tx) => {
    const doc = await tx.get(ref);
    const last = Date.parse(String(doc.get('at') ?? ''));
    if (Number.isNaN(last) || now.getTime() - last >= REACTION_NOTICE_MS) {
      tx.set(ref, { at: now.toISOString(), authorId, pending: [] });
      return true;
    }
    const pending = (doc.get('pending') as string[] | undefined) ?? [];
    tx.set(ref, { pending: [...new Set([...pending, ...added])] }, { merge: true });
    return false;
  });
  return ringNow ? sendReactions(db, send, threadId, authorId, added, now) : 0;
}

/**
 * Every quarter of an hour (arrivalReminder): the reactions that waited, once the hour of their
 * publication is over, in one notice. Those taken back since, or of a publication removed, go.
 */
export async function sendHeldGazetteReactions(db: Firestore, send: Sender, now: Date): Promise<number> {
  const waiting = await db.collection(REACT_NOTICES).get();
  let sent = 0;
  for (const doc of waiting.docs) {
    const pending = (doc.get('pending') as string[] | undefined) ?? [];
    const last = Date.parse(String(doc.get('at') ?? ''));
    if (!Number.isNaN(last) && now.getTime() - last < REACTION_NOTICE_MS) continue;
    const authorId = await postAuthor(db, doc.id);
    if (!authorId) {
      await doc.ref.delete();
      continue;
    }
    if (pending.length === 0) {
      // Nothing waited during the hour: the next reaction rings at once.
      await doc.ref.delete();
      continue;
    }
    const reactions = (await db.collection('gazetteThreads').doc(doc.id).get()).get('reactions') as Record<string, unknown> | undefined;
    const still = pending.filter((id) => reactions && id in reactions);
    await doc.ref.set({ at: now.toISOString(), authorId, pending: [] });
    if (still.length > 0) sent += await sendReactions(db, send, doc.id, authorId, still, now);
  }
  return sent;
}

// --- « Nouvelles publications : Une fois par jour » (récit 153) ----------------------------------

/** The day the résumé of 18 h looks back on: the 24 hours before the run. */
export const POST_DIGEST_MS = 24 * 60 * 60 * 1000;

/** What the résumé reads of a publication of the day. */
export interface DigestPost {
  id: string;
  authorId: string;
  authorName: string;
  text?: string;
  photoIds?: string[];
  mentionIds?: string[];
  loc?: { label?: string };
}

/** « Camille, Inès et Noé », each name once, in the order of their publications. */
function namesOf(posts: DigestPost[]): string {
  const names = [...new Set(posts.map((p) => p.authorName.trim() || 'Quelqu\'un'))];
  return names.length <= 1 ? names.join('') : `${names.slice(0, -1).join(', ')} et ${names[names.length - 1]}`;
}

/** « 3 autres nouveautés », « une autre nouveauté ». */
function moreTiles(n: number, other: boolean): string {
  if (n === 1) return other ? 'une autre nouveauté' : 'une nouveauté';
  return `${n} ${other ? 'autres ' : ''}nouveautés`;
}

/**
 * The résumé of 18 h for [memberId], or null when nothing came for them: the publications of
 * [posts] but theirs and those that named them (they heard « t'a nommé » at once), and the tiles of
 * [tiles] told to them (gazetteTiles.ts, l'admin 18/12). A single one reads as at once and opens it;
 * several open the gazette.
 */
export function gazetteDigestNotice(memberId: string, posts: DigestPost[], tiles: DigestTile[] = []): Notice | null {
  const others = posts.filter((p) => p.authorId !== memberId && !(p.mentionIds ?? []).includes(memberId));
  const mine = tiles.filter((t) => t.recipientIds.includes(memberId));
  if (others.length + mine.length === 0) return null;
  if (others.length === 1 && mine.length === 0) {
    const [post] = others;
    return { ...gazetteNotice(`post:${post.id}`, `${post.authorName} a publié dans la gazette`, postBody(post), false), postDigest: true };
  }
  if (others.length === 0 && mine.length === 1) {
    const [tile] = mine;
    return { ...gazetteNotice(tile.threadId, tile.title, tile.body, false), postDigest: true };
  }
  const postsPart = others.length === 0 ? '' : `${others.length === 1 ? 'Une publication' : `${others.length} publications`} de ${namesOf(others)}`;
  const body = others.length === 0
    ? preview(`${moreTiles(mine.length, false)} : ${mine.map((t) => t.title).join(' · ')}`)
    : mine.length === 0 ? postsPart : `${postsPart} et ${moreTiles(mine.length, true)}`;
  return {
    channel: 'comments',
    title: 'Aujourd\'hui dans la gazette',
    body: body.charAt(0).toUpperCase() + body.slice(1),
    tag: 'gazette:jour',
    postDigest: true,
  };
}

/**
 * At 18 h (dayBeforeReminder), one résumé to each member who chose « Une fois par jour », with the
 * publications of the 24 hours before. Each family runs it for its own gazette (familyScope): never
 * two gazettes in one résumé. The day starts at the hour of the run, so a late run never counts a
 * publication twice.
 */
export async function sendGazetteDigest(db: Firestore, send: Sender, now: Date = noticeTime()): Promise<number> {
  const withApp = await membersWithApp(db);
  const prefs = await loadPrefs(db, withApp);
  try {
    await purgeOldTileNotices(db, now);
  } catch (e) {
    console.error('gazetteTileNotices purge', e);
  }
  const daily = withApp.filter((id) => prefs.get(id)?.dailyPosts === true);
  if (daily.length === 0) return 0;
  const end = Math.floor(now.getTime() / 3_600_000) * 3_600_000;
  const docs = await db.collection('gazettePosts')
    .where('createdAt', '>=', Timestamp.fromMillis(end - POST_DIGEST_MS))
    .where('createdAt', '<', Timestamp.fromMillis(end))
    .orderBy('createdAt')
    .get();
  const posts = docs.docs
    .map((d) => ({ ...(d.data() as Omit<DigestPost, 'id'>), id: d.id }))
    .filter((p) => typeof p.authorId === 'string');
  // Each tile told the 24 hours before (l'admin, 18/12), then the old ones go.
  const tiles = await tilesForDigest(db, end - POST_DIGEST_MS, end);
  if (posts.length === 0 && tiles.length === 0) return 0;
  let sent = 0;
  for (const id of daily) {
    const notice = gazetteDigestNotice(id, posts, tiles);
    if (notice) sent += await deliver(db, send, [id], notice, now);
  }
  return sent;
}
