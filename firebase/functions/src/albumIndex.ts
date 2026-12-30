// Albums v2 (récit 130, PR 1 : données et serveur). Albums group photos without ever copying a
// file: each photo shown in Albums has one line in albumPhotos/{key}, kept by the server, that
// says which album it is in today (albumKey) and where its files are. Each album has one document
// albums/{albumKey}, kept by the server, with its count and its cover, so the list of the albums
// reads one document per album and never the photos (spec, « Performance », point 3).
//
// Album keys: « events:{eventId} », « trips:{tripId} », « moments:AAAA-MM » (every photo published
// without an event nor a trip, by month), « whoisit:all » (every « Qui est-ce ? », l'admin 30/12),
// « custom:{albumId} » (« ＋ Nouvel album », PR 4).
// Where the photos come from (source):
// - event: events/{eventId}/photos/{authorId}_{slot}, files events/{eventId}/{authorId}/{slot}.jpg;
// - trip: trips/{tripId}/photos/{authorId}_{slot}, files trips/{tripId}/{authorId}/{slot}.jpg;
//   in both, places 31 and 32 are videos ({slot}.mp4, videoMs on the line);
// - post: a photo of a publication of the gazette, gazettePosts/{postId}, files
//   gazettePosts/{authorId}/{postId}/{photoId}.jpg: into Moments of its month;
// - whoisit: the photo of a « Qui est-ce ? », once revealed (its date passed, or none: récit 131,
//   which replaces Q2): into the one album of the « Qui est-ce ? », whatever its month.
// Moving a photo (PR 4) changes only albumKey, from the phone; the server then sets who sees the
// line (the album it went into) and updates the two albums. The photo keeps its record of origin:
// the steps, the words, the films and the cards of the gazette still read it there.
// Who sees: visibility « family » (every member), or « trip » with the readerIds of the trip.
// A trip that not the whole family follows (a surprise) is never a place to move to or from
// (movable false), so its photos never leave it: a photo moved out of a trip comes from a trip the
// whole family follows, whose files every member already reads (storage.rules unchanged, its
// limit of two documents read kept).

import { FieldValue, Firestore, Timestamp } from 'firebase-admin/firestore';
import { albumFileExtension, FIRST_VIDEO_SLOT, isAlbumSlot, parisDay } from './albumPhotos';
import { realMembers } from './testHousehold';

export type AlbumSource = 'event' | 'trip' | 'post' | 'whoisit';

/** One line of albumPhotos, as the server writes it. */
export interface IndexedPhoto {
  albumKey: string;
  /** The album it was first in: where it goes back when the album it was moved to is removed. */
  originKey: string;
  source: AlbumSource;
  /** The record of origin, « events/e1/photos/m1_3 », « gazettePosts/p1 », « whoIsIt/w1 ». */
  sourcePath: string;
  path: string;
  thumbPath: string;
  authorId: string;
  authorName: string;
  /** When it was taken, else when it was added: the order of the grid, newest first. */
  shotAt: Timestamp;
  createdAt: Timestamp;
  /** The J'aime and comments of this photo (gazetteThreads). */
  threadId: string;
  /** A video of an album (places 31 and 32): its length in ms; path is then its .mp4. */
  videoMs?: number;
}

/** Who sees a line or an album, and whether its photos may move. */
export interface AlbumAccess {
  visibility: 'family' | 'trip';
  readerIds: string[] | null;
  movable: boolean;
  /** Plusieurs familles (DEV-9): the accounts of the followers of a trip from another family. */
  guestUids?: string[];
}

export const ALBUM_PHOTOS = 'albumPhotos';
export const ALBUMS = 'albums';
/** The one album of every « Qui est-ce ? » (l'admin, 30/12: « au même endroit au lieu de Moments »). */
export const WHO_IS_IT_ALBUM = 'whoisit:all';

const SAFE_ID = /^[A-Za-z0-9_-]{1,64}$/;
const MONTH = /^[0-9]{4}-(0[1-9]|1[0-2])$/;

/** The id of the line of a photo: its source, its record of origin and its id there. */
export function photoKey(source: AlbumSource, parentId: string, photoId: string): string {
  return `${source}~${parentId}~${photoId}`;
}

/** The month in Paris of [at], « AAAA-MM »: Moments are by month, like the cards of the gazette. */
export function parisMonth(at: Date): string {
  return parisDay(at).slice(0, 7);
}

export function momentsKey(at: Date): string {
  return `moments:${parisMonth(at)}`;
}

/** The kind and the id of an album key; null for a key that is not one. */
export function parseAlbumKey(key: string): { kind: 'events' | 'trips' | 'moments' | 'custom' | 'whoisit'; id: string } | null {
  const at = key.indexOf(':');
  if (at < 0) return null;
  const kind = key.slice(0, at);
  const id = key.slice(at + 1);
  if (key === WHO_IS_IT_ALBUM) return { kind: 'whoisit', id };
  if (kind === 'moments') return MONTH.test(id) ? { kind, id } : null;
  if ((kind === 'events' || kind === 'trips' || kind === 'custom') && SAFE_ID.test(id)) return { kind, id };
  return null;
}

function toTimestamp(value: unknown): Timestamp | null {
  if (value instanceof Timestamp) return value;
  if (value instanceof Date) return Timestamp.fromDate(value);
  return null;
}

function text(value: unknown): string {
  return typeof value === 'string' ? value : '';
}

/** The line of a photo of the album of an event or a trip, from its record; null if it is not one. */
export function albumRecordLine(kind: 'events' | 'trips', parentId: string, photoId: string, data: Record<string, unknown> | undefined): IndexedPhoto | null {
  if (!data || !SAFE_ID.test(parentId)) return null;
  const authorId = text(data.authorId);
  const slot = data.slot;
  const createdAt = toTimestamp(data.createdAt);
  if (!SAFE_ID.test(authorId) || !isAlbumSlot(slot) || !createdAt) return null;
  const base = `${kind}/${parentId}/${authorId}/${slot}`;
  const albumKey = `${kind}:${parentId}`;
  const videoMs = slot >= FIRST_VIDEO_SLOT ? data.videoMs : undefined;
  if (slot >= FIRST_VIDEO_SLOT && (typeof videoMs !== 'number' || videoMs <= 0)) return null;
  return {
    albumKey,
    originKey: albumKey,
    source: kind === 'events' ? 'event' : 'trip',
    sourcePath: `${kind}/${parentId}/photos/${photoId}`,
    path: `${base}${albumFileExtension(slot)}`,
    thumbPath: `${base}-thumb.jpg`,
    // A video (places 31 and 32): the grid shows ▶ and its length, the full screen plays it.
    ...(typeof videoMs === 'number' ? { videoMs } : {}),
    authorId,
    authorName: text(data.authorName),
    shotAt: toTimestamp(data.takenAt) ?? createdAt,
    createdAt,
    threadId: `photo:${kind}:${parentId}:${photoId}`,
  };
}

/**
 * The lines of the photos and the videos of a publication of the gazette: into Moments of its
 * month, or into the album of its event when it was published « 📅 pour un événement » (eventId,
 * Q1 de PRODUIT). Its Moments stays its album of origin: removing the event sends the photos back
 * there. A video (videoIds, récit 120) has its {videoId}.mp4 as path and no length (the publication
 * keeps none): the phone knows it is a video by its .mp4 (bug 20/12, « les vidéos n'apparaissent
 * pas dans les albums »). The photos named in gazetteOnly (the copies with grimaces) get no line.
 */
export function postLines(postId: string, data: Record<string, unknown> | undefined): IndexedPhoto[] {
  if (!data || !SAFE_ID.test(postId)) return [];
  const authorId = text(data.authorId);
  const createdAt = toTimestamp(data.createdAt);
  // The copies with grimaces (gazetteOnly, l'admin 20/12) stay in the gazette, never in an album.
  const gazetteOnly = Array.isArray(data.gazetteOnly) ? data.gazetteOnly : [];
  const allPhotoIds = fileIds(data.photoIds);
  const photoIds = allPhotoIds.filter((p) => !gazetteOnly.includes(p));
  const videoIds = fileIds(data.videoIds).filter((v) => !allPhotoIds.includes(v));
  if (!SAFE_ID.test(authorId) || !createdAt) return [];
  const originKey = momentsKey(createdAt.toDate());
  const eventId = text(data.eventId);
  const albumKey = SAFE_ID.test(eventId) ? `events:${eventId}` : originKey;
  const files = [...photoIds.map((id) => ({ id, ext: '.jpg' })), ...videoIds.map((id) => ({ id, ext: '.mp4' }))];
  return files.map(({ id, ext }) => ({
    albumKey,
    originKey,
    source: 'post' as const,
    sourcePath: `gazettePosts/${postId}`,
    path: `gazettePosts/${authorId}/${postId}/${id}${ext}`,
    thumbPath: `gazettePosts/${authorId}/${postId}/${id}-thumb.jpg`,
    authorId,
    authorName: text(data.authorName),
    shotAt: createdAt,
    createdAt,
    threadId: `post:${postId}`,
  }));
}

/** The ids of the photos or the videos of a publication, without doubles: as storage.rules names their files. */
function fileIds(value: unknown): string[] {
  if (!Array.isArray(value)) return [];
  return [...new Set(value.filter((p): p is string => typeof p === 'string' && FILE_ID.test(p)))];
}

const FILE_ID = /^[A-Za-z0-9_]{1,40}$/;
const FILE_EXT = /\.(jpg|mp4)$/;

/** The line of the photo of a « Qui est-ce ? »: into the album of them all. */
export function whoIsItLine(postId: string, data: Record<string, unknown> | undefined): IndexedPhoto | null {
  if (!data || !SAFE_ID.test(postId)) return null;
  const authorId = text(data.authorId);
  const createdAt = toTimestamp(data.createdAt);
  if (!SAFE_ID.test(authorId) || !createdAt) return null;
  return {
    albumKey: WHO_IS_IT_ALBUM,
    originKey: WHO_IS_IT_ALBUM,
    source: 'whoisit',
    sourcePath: `whoIsIt/${postId}`,
    path: `whoIsIt/${authorId}/${postId}/photo.jpg`,
    thumbPath: `whoIsIt/${authorId}/${postId}/photo-thumb.jpg`,
    authorId,
    authorName: text(data.authorName),
    shotAt: createdAt,
    createdAt,
    threadId: `whoisit:${postId}`,
  };
}

/** The key of a line, from its source path: one line per photo. */
export function keyOfLine(line: IndexedPhoto): string {
  if (line.source === 'post') return photoKey('post', line.sourcePath.split('/')[1], line.path.split('/').pop()!.replace(FILE_EXT, ''));
  if (line.source === 'whoisit') return photoKey('whoisit', line.sourcePath.split('/')[1], 'photo');
  const [, parentId, , photoId] = line.sourcePath.split('/');
  return photoKey(line.source, parentId, photoId);
}

/**
 * Adds the line of a photo, once: a line already there keeps its album (it may have been moved)
 * and is left as it is. Returns true when it was added.
 */
export async function addLine(db: Firestore, line: IndexedPhoto): Promise<boolean> {
  try {
    await db.collection(ALBUM_PHOTOS).doc(keyOfLine(line)).create(line);
    return true;
  } catch (e) {
    if ((e as { code?: number }).code === 6) return false; // ALREADY_EXISTS
    throw e;
  }
}

/** Removes the lines whose record of origin is [sourcePath] (a photo, a publication). */
export async function removeLinesOf(db: Firestore, sourcePath: string): Promise<number> {
  const found = await db.collection(ALBUM_PHOTOS).where('sourcePath', '==', sourcePath).select().get();
  for (const d of found.docs) await d.ref.delete();
  return found.size;
}

/** Whether the whole family follows [readerIds]: else the trip is a surprise for someone. */
export function wholeFamily(readerIds: string[], memberIds: string[]): boolean {
  return memberIds.length > 0 && memberIds.every((id) => readerIds.includes(id));
}

/**
 * Who sees the album [albumKey], and whether photos move in and out of it. A trip: those who
 * follow it, movable only when that is the whole family. An event « pour quelques membres » (a
 * coup de main, récit 129 bis): those named, the responsible adults of a child named and the
 * admin principal, as canSee in the app, never movable. visibility 'trip' means « only readerIds ».
 */
export async function albumAccess(db: Firestore, albumKey: string): Promise<AlbumAccess> {
  const parsed = parseAlbumKey(albumKey);
  if (parsed?.kind === 'events') {
    const event = await db.collection('events').doc(parsed.id).get();
    if (event.get('targetType') !== 'members') return { visibility: 'family', readerIds: null, movable: true };
    return { visibility: 'trip', readerIds: await fewMembersReaders(db, event.get('memberIds')), movable: false };
  }
  if (parsed?.kind !== 'trips') return { visibility: 'family', readerIds: null, movable: parsed !== null };
  const trip = await db.collection('trips').doc(parsed.id).get();
  const readerIds = (trip.get('readerIds') as string[] | undefined) ?? [];
  const members = (await realMembers(db)).map((d) => d.id);
  const guests = (trip.get('guestUids') as string[] | undefined) ?? [];
  // A trip followed from another family keeps its photos: none moves to an album of this family only.
  const access: AlbumAccess = { visibility: 'trip', readerIds, movable: trip.exists && guests.length === 0 && wholeFamily(readerIds, members) };
  if (guests.length > 0) access.guestUids = [...guests].sort();
  return access;
}

/** Those named, the responsible adults of each of them (parentIds), the admin principal: sorted, once each. */
async function fewMembersReaders(db: Firestore, memberIds: unknown): Promise<string[]> {
  const named = Array.isArray(memberIds) ? memberIds.filter((id): id is string => typeof id === 'string' && id !== '') : [];
  const readers = new Set(named);
  for (const id of named) {
    const parents = (await db.collection('members').doc(id).get()).get('parentIds');
    if (Array.isArray(parents)) parents.filter((p) => typeof p === 'string' && p !== '').forEach((p) => readers.add(p));
  }
  const owner = (await db.doc('config/family').get()).get('ownerMemberId');
  if (typeof owner === 'string' && owner !== '') readers.add(owner);
  return [...readers].sort();
}

function sameAccess(row: Record<string, unknown>, access: AlbumAccess): boolean {
  return row.visibility === access.visibility
    && row.movable === access.movable
    && JSON.stringify(row.readerIds ?? null) === JSON.stringify(access.readerIds)
    && JSON.stringify(row.guestUids ?? null) === JSON.stringify(access.guestUids ?? null);
}

/** The fields of [access] to write on a line or an album: readerIds only for a trip. */
function accessFields(access: AlbumAccess): Record<string, unknown> {
  return {
    visibility: access.visibility,
    movable: access.movable,
    readerIds: access.readerIds ?? FieldValue.delete(),
    guestUids: access.guestUids ?? FieldValue.delete(),
  };
}

/** The title and the day of an album, from what it groups. */
async function albumHead(db: Firestore, albumKey: string): Promise<{ title: string; date: string } | null> {
  const parsed = parseAlbumKey(albumKey);
  if (!parsed) return null;
  if (parsed.kind === 'moments') return { title: '', date: `${parsed.id}-01` };
  // Its day is the one of its newest photo (refreshAlbum); the screen names it.
  if (parsed.kind === 'whoisit') return { title: '', date: '' };
  if (parsed.kind === 'custom') {
    const album = await db.collection(ALBUMS).doc(albumKey).get();
    return album.exists ? { title: text(album.get('title')), date: text(album.get('date')) } : null;
  }
  const doc = await db.collection(parsed.kind).doc(parsed.id).get();
  if (!doc.exists) return null;
  return parsed.kind === 'events'
    ? { title: text(doc.get('title')), date: text(doc.get('date')) }
    : { title: text(doc.get('title')), date: text(doc.get('startDate')) };
}

/**
 * The document of an album, read again from its lines: the count, the cover (the photo chosen, else the newest),
 * who sees it. An album of an event, a trip or Moments without any photo goes; one made by hand
 * (custom) stays, empty, until its creator removes it.
 */
export async function refreshAlbum(db: Firestore, albumKey: string, now: Date = new Date()): Promise<void> {
  const parsed = parseAlbumKey(albumKey);
  if (!parsed) return;
  const ref = db.collection(ALBUMS).doc(albumKey);
  const lines = db.collection(ALBUM_PHOTOS).where('albumKey', '==', albumKey);
  const count = (await lines.count().get()).data().count;
  const head = await albumHead(db, albumKey);
  if (!head || (count === 0 && parsed.kind !== 'custom')) {
    if (parsed.kind !== 'custom' || !head) await ref.delete();
    return;
  }
  const newest = (await lines.orderBy('shotAt', 'desc').limit(1).get()).docs[0];
  // « Changer la couverture » (récit 136): the photo chosen while it is still in this album, else
  // the newest, and the choice is forgotten (a photo removed or moved goes back to automatic).
  const chosenKey = text((await ref.get()).get('coverPhotoKey'));
  const chosen = chosenKey === '' ? null : await db.collection(ALBUM_PHOTOS).doc(chosenKey).get();
  const keepChoice = chosen !== null && chosen.exists && chosen.get('albumKey') === albumKey;
  const cover = keepChoice ? chosen : newest;
  const access = await albumAccess(db, albumKey);
  const newestAt = toTimestamp(newest?.get('shotAt'));
  const date = parsed.kind === 'whoisit' ? parisDay(newestAt?.toDate() ?? now) : head.date;
  await ref.set({
    kind: parsed.kind,
    refId: parsed.id,
    title: head.title,
    date,
    month: date.slice(0, 7),
    photoCount: count,
    cover: cover ? { thumbPath: cover.get('thumbPath'), authorName: cover.get('authorName') } : null,
    ...(chosenKey !== '' && !keepChoice ? { coverPhotoKey: FieldValue.delete() } : {}),
    lastShotAt: newest ? newest.get('shotAt') : null,
    updatedAt: Timestamp.fromDate(now),
    ...accessFields(access),
  }, { merge: true });
}

/**
 * A line was added, moved or removed (onAlbumPhotoWritten): the line gets who sees the album it is
 * in now, and the albums it left and joined are read again.
 */
export async function onLineWritten(
  db: Firestore,
  key: string,
  before: Record<string, unknown> | undefined,
  after: Record<string, unknown> | undefined,
): Promise<void> {
  const oldKey = before ? text(before.albumKey) : '';
  const newKey = after ? text(after.albumKey) : '';
  // The album it left is counted again at once.
  if (oldKey !== '' && oldKey !== newKey) await refreshAlbum(db, oldKey);
  if (after && newKey) {
    const access = await albumAccess(db, newKey);
    if (!sameAccess(after, access)) {
      // The trigger runs again for this write, with the same album: the album it joined is
      // counted then, with who sees it.
      await db.collection(ALBUM_PHOTOS).doc(key).update(accessFields(access));
      return;
    }
    await refreshAlbum(db, newKey);
  }
}

/**
 * The album [albumKey] is gone (its event, its trip or a « Nouvel album » removed): the photos
 * moved into it from elsewhere go back to their album of origin. Its own photos go with their
 * records (removeLinesOf). Returns how many went back.
 */
export async function sendBackMovedPhotos(db: Firestore, albumKey: string): Promise<number> {
  const found = await db.collection(ALBUM_PHOTOS).where('albumKey', '==', albumKey).get();
  let moved = 0;
  for (const d of found.docs) {
    const origin = text(d.get('originKey'));
    if (origin === '' || origin === albumKey) continue;
    await d.ref.update({ albumKey: origin });
    moved++;
  }
  return moved;
}

/**
 * Who sees an album changed (a trip: its readers; an event: its target or its memberIds), or its
 * title or day: its lines and its document follow.
 */
export async function onAlbumAccessChanged(db: Firestore, albumKey: string): Promise<void> {
  const access = await albumAccess(db, albumKey);
  if (!access.movable) {
    // It no longer takes moves (a trip become a surprise, an event become « quelques membres »):
    // what was moved in goes back, and its own photos moved elsewhere come back to it.
    await sendBackMovedPhotos(db, albumKey);
    const away = await db.collection(ALBUM_PHOTOS).where('originKey', '==', albumKey).get();
    for (const d of away.docs) {
      if (text(d.get('albumKey')) !== albumKey) await d.ref.update({ albumKey });
    }
  }
  const lines = await db.collection(ALBUM_PHOTOS).where('albumKey', '==', albumKey).get();
  for (const d of lines.docs) {
    if (!sameAccess(d.data(), access)) await d.ref.update(accessFields(access));
  }
  await refreshAlbum(db, albumKey);
}

/** A trip changed: its title or who follows it. Its lines and its album follow. */
export async function onTripChangedForAlbums(db: Firestore, tripId: string): Promise<void> {
  await onAlbumAccessChanged(db, `trips:${tripId}`);
}

/**
 * « Qui est-ce ? » v2 (récit 131): revealed when it has no date (published before v2) or once its
 * date [revealAt] passed. Before, nothing of its answers shows, so it is not in Albums either.
 */
export function isWhoIsItRevealed(data: Record<string, unknown> | undefined, now: Date): boolean {
  if (data?.revealAt === undefined || data?.revealAt === null) return true;
  const at = toTimestamp(data.revealAt);
  return at !== null && at.toMillis() <= now.getTime();
}

/** The photo of a « Qui est-ce ? » goes into Albums once it is revealed. Returns true when it went. */
export async function revealWhoIsItIfDue(db: Firestore, postId: string, now: Date): Promise<boolean> {
  const post = await db.collection('whoIsIt').doc(postId).get();
  if (!post.exists || !isWhoIsItRevealed(post.data(), now)) return false;
  const line = whoIsItLine(postId, post.data());
  return line ? addLine(db, line) : false;
}

/**
 * The « Qui est-ce ? » revealed before 30/12 leave Moments for their own album; one a member moved
 * to another album stays there, and goes back to the album of the « Qui est-ce ? » if that one is
 * removed. The trigger of each line counts the albums again. Returns how many left Moments.
 */
export async function gatherWhoIsIt(db: Firestore): Promise<number> {
  const lines = await db.collection(ALBUM_PHOTOS).where('source', '==', 'whoisit').get();
  let gathered = 0;
  for (const d of lines.docs) {
    const origin = text(d.get('originKey'));
    if (origin === WHO_IS_IT_ALBUM) continue;
    const inMoments = text(d.get('albumKey')) === origin;
    await d.ref.update({ originKey: WHO_IS_IT_ALBUM, ...(inMoments ? { albumKey: WHO_IS_IT_ALBUM } : {}) });
    if (inMoments) gathered++;
  }
  return gathered;
}

/**
 * A photo of Moments taken out of Albums by a phone (Q4 de PRODUIT, 30/11): the line [before] was
 * deleted, so the photo leaves its publication too, with its two files. A publication left with no
 * photo and no text goes (its own trigger takes its thread). Nothing when the publication is
 * already gone (the lines left with it) or no longer has this photo.
 * Returns what went: 'none', 'photo' or 'post'.
 */
export async function removePostPhoto(
  db: Firestore,
  remove: (paths: string[]) => Promise<void>,
  before: Record<string, unknown>,
): Promise<'none' | 'photo' | 'post'> {
  if (before.source !== 'post') return 'none';
  const [collection, postId] = text(before.sourcePath).split('/');
  const fileName = text(before.path).split('/').pop() ?? '';
  const photoId = fileName.replace(FILE_EXT, '');
  // A video of the publication (videoIds) leaves it the same way as a photo (photoIds).
  const field = fileName.endsWith('.mp4') ? 'videoIds' : 'photoIds';
  const other = field === 'videoIds' ? 'photoIds' : 'videoIds';
  if (collection !== 'gazettePosts' || !SAFE_ID.test(postId ?? '') || photoId === '') return 'none';
  const ref = db.collection('gazettePosts').doc(postId);
  const outcome = await db.runTransaction(async (tx) => {
    const post = await tx.get(ref);
    const ids = post.get(field);
    if (!post.exists || !Array.isArray(ids) || !ids.includes(photoId)) return 'none' as const;
    const left = ids.filter((id) => id !== photoId);
    const others = post.get(other);
    const othersLeft = Array.isArray(others) && others.length > 0;
    if (left.length === 0 && !othersLeft && text(post.get('text')).trim() === '') {
      tx.delete(ref);
      return 'post' as const;
    }
    tx.update(ref, { [field]: left });
    return 'photo' as const;
  });
  // A removed publication takes all its files itself (onGazettePostDeleted).
  if (outcome === 'photo') await remove([text(before.path), text(before.thumbPath)].filter((p) => p.startsWith(`gazettePosts/`)));
  return outcome;
}

/**
 * DEV-1 (l'admin, 20/12): the file [originPath] left its album (the line was deleted), so the copies
 * with grimaces made of it (grimaceOf, found by grimaceFrom) leave their publications too, with their
 * files. A publication left with no photo, no video and no text goes (its own trigger takes the rest).
 * Returns how many copies went.
 */
export async function removeGrimaceCopies(
  db: Firestore,
  remove: (paths: string[]) => Promise<void>,
  originPath: string,
): Promise<number> {
  if (originPath === '') return 0;
  const posts = await db.collection('gazettePosts').where('grimaceFrom', 'array-contains', originPath).get();
  let gone = 0;
  for (const doc of posts.docs) {
    const files: string[] = [];
    await db.runTransaction(async (tx) => {
      const post = await tx.get(doc.ref);
      if (!post.exists) return;
      const links = post.get('grimaceOf');
      const map: Record<string, string> = links && typeof links === 'object' ? (links as Record<string, string>) : {};
      const copies = Object.keys(map).filter((id) => map[id] === originPath);
      if (copies.length === 0) return;
      const keep = (v: unknown) => (Array.isArray(v) ? v.filter((id) => typeof id === 'string' && !copies.includes(id)) : []);
      const photoIds = keep(post.get('photoIds'));
      const videoIds = Array.isArray(post.get('videoIds')) ? post.get('videoIds') : [];
      const authorId = text(post.get('authorId'));
      if (SAFE_ID.test(authorId)) {
        for (const id of copies) files.push(`gazettePosts/${authorId}/${doc.id}/${id}.jpg`, `gazettePosts/${authorId}/${doc.id}/${id}-thumb.jpg`);
      }
      gone += copies.length;
      if (photoIds.length === 0 && videoIds.length === 0 && text(post.get('text')).trim() === '' && !post.get('loc')) {
        // A removed publication takes all its files itself (onGazettePostDeleted).
        files.length = 0;
        tx.delete(doc.ref);
        return;
      }
      const left = Object.fromEntries(Object.entries(map).filter(([id]) => !copies.includes(id)));
      const from = [...new Set(Object.values(left))];
      const gazetteOnly = keep(post.get('gazetteOnly'));
      tx.update(doc.ref, {
        photoIds,
        gazetteOnly: gazetteOnly.length > 0 ? gazetteOnly : FieldValue.delete(),
        grimaceOf: from.length > 0 ? left : FieldValue.delete(),
        grimaceFrom: from.length > 0 ? from : FieldValue.delete(),
      });
    });
    if (files.length > 0) await remove(files);
  }
  return gone;
}
