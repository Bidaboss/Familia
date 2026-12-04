// Albums v2 (récit 130, PR 1 : données et serveur). Albums group photos without ever copying a
// file: each photo shown in Albums has one line in albumPhotos/{key}, kept by the server, that
// says which album it is in today (albumKey) and where its files are. Each album has one document
// albums/{albumKey}, kept by the server, with its count and its cover, so the list of the albums
// reads one document per album and never the photos (spec, « Performance », point 3).
//
// Album keys: « events:{eventId} », « trips:{tripId} », « moments:AAAA-MM » (every photo published
// without an event nor a trip, by month), « custom:{albumId} » (« ＋ Nouvel album », PR 4).
// Where the photos come from (source):
// - event: events/{eventId}/photos/{authorId}_{slot}, files events/{eventId}/{authorId}/{slot}.jpg;
// - trip: trips/{tripId}/photos/{authorId}_{slot}, files trips/{tripId}/{authorId}/{slot}.jpg;
//   in both, places 31 and 32 are videos ({slot}.mp4, videoMs on the line);
// - post: a photo of a publication of the gazette, gazettePosts/{postId}, files
//   gazettePosts/{authorId}/{postId}/{photoId}.jpg: into Moments of its month;
// - whoisit: the photo of a « Qui est-ce ? », once revealed (its date passed, or none: récit 131,
//   which replaces Q2): into Moments too.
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
}

export const ALBUM_PHOTOS = 'albumPhotos';
export const ALBUMS = 'albums';
/** Written once the photos that existed before Albums v2 are in the index (relaunch: delete it). */
export const ALBUM_INDEX_MARKER = 'config/albumIndexV1';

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
export function parseAlbumKey(key: string): { kind: 'events' | 'trips' | 'moments' | 'custom'; id: string } | null {
  const at = key.indexOf(':');
  if (at < 0) return null;
  const kind = key.slice(0, at);
  const id = key.slice(at + 1);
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
 * The lines of the photos of a publication of the gazette: into Moments of its month, or into the
 * album of its event when it was published « 📅 pour un événement » (eventId, Q1 de PRODUIT). Its
 * Moments stays its album of origin: removing the event sends the photos back there.
 */
export function postLines(postId: string, data: Record<string, unknown> | undefined): IndexedPhoto[] {
  if (!data || !SAFE_ID.test(postId)) return [];
  const authorId = text(data.authorId);
  const createdAt = toTimestamp(data.createdAt);
  const photoIds = Array.isArray(data.photoIds) ? data.photoIds.filter((p): p is string => typeof p === 'string' && /^[A-Za-z0-9_]{1,40}$/.test(p)) : [];
  if (!SAFE_ID.test(authorId) || !createdAt) return [];
  const originKey = momentsKey(createdAt.toDate());
  const eventId = text(data.eventId);
  const albumKey = SAFE_ID.test(eventId) ? `events:${eventId}` : originKey;
  return photoIds.map((photoId) => ({
    albumKey,
    originKey,
    source: 'post' as const,
    sourcePath: `gazettePosts/${postId}`,
    path: `gazettePosts/${authorId}/${postId}/${photoId}.jpg`,
    thumbPath: `gazettePosts/${authorId}/${postId}/${photoId}-thumb.jpg`,
    authorId,
    authorName: text(data.authorName),
    shotAt: createdAt,
    createdAt,
    threadId: `post:${postId}`,
  }));
}

/** The line of the photo of a « Qui est-ce ? »: into Moments of the month it was published. */
export function whoIsItLine(postId: string, data: Record<string, unknown> | undefined): IndexedPhoto | null {
  if (!data || !SAFE_ID.test(postId)) return null;
  const authorId = text(data.authorId);
  const createdAt = toTimestamp(data.createdAt);
  if (!SAFE_ID.test(authorId) || !createdAt) return null;
  const albumKey = momentsKey(createdAt.toDate());
  return {
    albumKey,
    originKey: albumKey,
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
  if (line.source === 'post') return photoKey('post', line.sourcePath.split('/')[1], line.path.split('/').pop()!.replace(/\.jpg$/, ''));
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
  const members = (await db.collection('members').select().get()).docs.map((d) => d.id);
  return { visibility: 'trip', readerIds, movable: trip.exists && wholeFamily(readerIds, members) };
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
    && JSON.stringify(row.readerIds ?? null) === JSON.stringify(access.readerIds);
}

/** The fields of [access] to write on a line or an album: readerIds only for a trip. */
function accessFields(access: AlbumAccess): Record<string, unknown> {
  return {
    visibility: access.visibility,
    movable: access.movable,
    readerIds: access.readerIds ?? FieldValue.delete(),
  };
}

/** The title and the day of an album, from what it groups. */
async function albumHead(db: Firestore, albumKey: string): Promise<{ title: string; date: string } | null> {
  const parsed = parseAlbumKey(albumKey);
  if (!parsed) return null;
  if (parsed.kind === 'moments') return { title: '', date: `${parsed.id}-01` };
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
  await ref.set({
    kind: parsed.kind,
    refId: parsed.id,
    title: head.title,
    date: head.date,
    month: head.date.slice(0, 7),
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
 * date [revealAt] passed. Before, nothing of its answers shows, so it is not in Moments either.
 */
export function isWhoIsItRevealed(data: Record<string, unknown> | undefined, now: Date): boolean {
  if (data?.revealAt === undefined || data?.revealAt === null) return true;
  const at = toTimestamp(data.revealAt);
  return at !== null && at.toMillis() <= now.getTime();
}

/** The photo of a « Qui est-ce ? » goes into Moments once it is revealed. Returns true when it went. */
export async function revealWhoIsItIfDue(db: Firestore, postId: string, now: Date): Promise<boolean> {
  const post = await db.collection('whoIsIt').doc(postId).get();
  if (!post.exists || !isWhoIsItRevealed(post.data(), now)) return false;
  const line = whoIsItLine(postId, post.data());
  return line ? addLine(db, line) : false;
}

/**
 * The photos that existed before Albums v2 go into the index, once (marker config/albumIndexV1):
 * the albums of the events and the trips, the photos of the publications, the « Qui est-ce ? »
 * already revealed. Idempotent: a line already there is kept, so it may run again after the
 * marker is deleted. Returns how many lines were added, or null when already done.
 */
export async function indexExistingPhotosOnce(db: Firestore, now: Date): Promise<number | null> {
  const marker = db.doc(ALBUM_INDEX_MARKER);
  if ((await marker.get()).exists) return null;
  let added = 0;
  for (const kind of ['events', 'trips'] as const) {
    for (const parent of (await db.collection(kind).select().get()).docs) {
      for (const photo of (await parent.ref.collection('photos').get()).docs) {
        const line = albumRecordLine(kind, parent.id, photo.id, photo.data());
        if (line && (await addLine(db, line))) added++;
      }
    }
  }
  for (const post of (await db.collection('gazettePosts').get()).docs) {
    for (const line of postLines(post.id, post.data())) if (await addLine(db, line)) added++;
  }
  for (const post of (await db.collection('whoIsIt').select().get()).docs) {
    if (await revealWhoIsItIfDue(db, post.id, now)) added++;
  }
  await marker.set({ added, at: Timestamp.fromDate(now) });
  console.log(`albumIndex: ${added} photos indexed`);
  return added;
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
  const photoId = text(before.path).split('/').pop()?.replace(/\.jpg$/, '') ?? '';
  if (collection !== 'gazettePosts' || !SAFE_ID.test(postId ?? '') || photoId === '') return 'none';
  const ref = db.collection('gazettePosts').doc(postId);
  const outcome = await db.runTransaction(async (tx) => {
    const post = await tx.get(ref);
    const ids = post.get('photoIds');
    if (!post.exists || !Array.isArray(ids) || !ids.includes(photoId)) return 'none' as const;
    const left = ids.filter((id) => id !== photoId);
    if (left.length === 0 && text(post.get('text')).trim() === '') {
      tx.delete(ref);
      return 'post' as const;
    }
    tx.update(ref, { photoIds: left });
    return 'photo' as const;
  });
  // A removed publication takes all its files itself (onGazettePostDeleted).
  if (outcome === 'photo') await remove([text(before.path), text(before.thumbPath)].filter((p) => p.startsWith(`gazettePosts/`)));
  return outcome;
}
