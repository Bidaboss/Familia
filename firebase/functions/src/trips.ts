// Trips (V3, récit 14): « bien arrivé » tells the followers of the trip, and a participant who
// forgot it is reminded 3 hours after the planned arrival. The family is never alerted by the
// reminder, and no position is ever collected: the only signal is the button.

import { Timestamp, type Firestore } from 'firebase-admin/firestore';
import { Member, Notice } from './logic';
import { loadMembers, memberForUid, notify, Sender } from './store';
import { inRootFamily } from './families';
import { notifyTripGuests, type GuestFields } from './tripGuests';

export interface TripData extends GuestFields {
  title: string;
  participantIds: string[];
  readerIds: string[];
}

export interface StepData {
  place: string;
  remindAt: Timestamp | null;
  arrivedAt: Timestamp | null;
  arrivedBy: string | null;
}

/** True when this change is the moment someone said « bien arrivé ». */
export function isNewArrival(before: StepData, after: StepData): boolean {
  return before.arrivedAt == null && after.arrivedAt != null;
}

/** Members with the app among [ids], except [exceptId]. Members who left the family are skipped. */
export function withApp(members: Member[], ids: string[], exceptId: string | null): string[] {
  const wanted = new Set(ids);
  return members
    .filter((m) => wanted.has(m.id) && m.profile !== 'childWithoutApp' && m.id !== exceptId)
    .map((m) => m.id)
    .sort();
}

/** How many followers from another family (DEV-9) the trip has. */
export function guestCount(trip: GuestFields): number {
  return Array.isArray(trip.guestUids) ? trip.guestUids.length : 0;
}

function uidOf(members: Member[], id: string): string | null {
  return members.find((m) => m.id === id)?.uid ?? null;
}

/** [notice] to the followers of the family, then to the followers from other families (DEV-9). */
async function tellAll(db: Firestore, send: Sender, recipients: string[], tripId: string, trip: TripData, notice: Notice, authorUid: string | null): Promise<number> {
  const told = recipients.length > 0 ? await notify(db, send, recipients, notice) : 0;
  return told + await notifyTripGuests(send, tripId, trip, notice, authorUid);
}

/** "Lou", "Lou et Sam", "Lou, Sam et Noé", in alphabetical order. */
export function joinNames(names: string[]): string {
  const sorted = [...names].sort((a, b) => a.localeCompare(b, 'fr'));
  return sorted.length <= 1 ? sorted.join('') : `${sorted.slice(0, -1).join(', ')} et ${sorted[sorted.length - 1]}`;
}

/**
 * « Arrivée à Ajaccio » / « Corse : arrivée de Lou et Sam, signalée par Lou. » One tap counts for
 * every participant of the trip. The wording avoids « arrivé » or « arrivée » after a first name,
 * since the app does not know anyone's gender.
 */
export function arrivalNotice(tripId: string, trip: TripData, step: StepData, actorName: string | null, members: Member[]): Notice {
  const byId = new Map(members.map((m) => [m.id, m.firstName]));
  const names = trip.participantIds.map((id) => byId.get(id)).filter((n): n is string => !!n);
  const who = actorName ?? 'Un participant';
  const body = names.length <= 1
    ? `${trip.title} : ${who} a signalé son arrivée.`
    : `${trip.title} : arrivée de ${joinNames(names)}, signalée par ${who}.`;
  return { channel: 'trips', title: `Arrivée à ${step.place}`, body, tripId };
}

export function reminderNotice(tripId: string, trip: TripData, step: StepData): Notice {
  return {
    channel: 'trips',
    title: 'Bien arrivé ?',
    body: `${trip.title}, ${step.place} : touche « Bien arrivé » pour rassurer la famille.`,
    tripId,
  };
}

/** Someone said « bien arrivé »: every follower with the app is told, except them. */
export async function notifyArrival(
  db: Firestore, send: Sender, tripId: string, step: StepData, actorUid: string | undefined,
): Promise<number> {
  const tripDoc = await db.collection('trips').doc(tripId).get();
  if (!tripDoc.exists) return 0;
  const trip = tripDoc.data() as TripData;
  const members = await loadMembers(db);
  // The rules make arrivedBy the caller; the UID is a fallback for a change made otherwise.
  const actor = members.find((m) => m.id === step.arrivedBy) ?? memberForUid(members, actorUid);
  const recipients = withApp(members, trip.readerIds, actor?.id ?? null);
  const notice = arrivalNotice(tripId, trip, step, actor?.firstName ?? null, members);
  const told = recipients.length > 0 ? await notify(db, send, recipients, notice) : 0;
  return told + await notifyTripGuests(send, tripId, trip, notice, actorUid ?? null);
}

/**
 * Every half hour: the steps whose reminder time has passed with no « bien arrivé ». The
 * participants with the app get one reminder, then remindAt is cleared so it never comes twice.
 */
export async function sendArrivalReminders(db: Firestore, send: Sender, now: Date): Promise<number> {
  const due = await db.collectionGroup('steps').where('remindAt', '<=', Timestamp.fromDate(now)).get();
  if (due.empty) return 0;
  const members = await loadMembers(db);
  let sent = 0;
  for (const stepDoc of due.docs) {
    const tripRef = stepDoc.ref.parent.parent;
    // Only the steps of a trip: another collection called « steps » would never be touched.
    if (!tripRef || tripRef.parent.id !== 'trips' || !inRootFamily(stepDoc.ref)) continue;
    const step = stepDoc.data() as StepData;
    await stepDoc.ref.update({ remindAt: null });
    if (step.arrivedAt != null) continue;
    const tripDoc = await tripRef.get();
    if (!tripDoc.exists) continue;
    const trip = tripDoc.data() as TripData;
    const recipients = withApp(members, trip.participantIds, null);
    if (recipients.length > 0) sent += await notify(db, send, recipients, reminderNotice(tripRef.id, trip, step));
  }
  return sent;
}

/** A deleted trip takes its steps with it, so nothing stays readable or reminded. */
export async function deleteTripContents(db: Firestore, tripId: string): Promise<void> {
  await db.recursiveDelete(db.collection('trips').doc(tripId));
  // Its photos waiting to be told (récit 104): nothing goes for a trip that is gone.
  await db.collection(PHOTO_BURSTS).doc(tripId).delete();
}

/** The word of a deleted step (récit 88) goes with its hearts and its comments. */
export async function deleteStepWord(db: Firestore, tripId: string, stepId: string): Promise<void> {
  await db.recursiveDelete(db.collection('trips').doc(tripId).collection('words').doc(stepId));
}

/**
 * The photo chosen for a deleted step (récit 140): its record, and the files sent for it
 * (trips/{tripId}/stepcover/{stepId}/). A photo of the album it named stays in the album.
 */
export async function deleteStepCover(db: Firestore, tripId: string, stepId: string, removeFiles: (prefix: string) => Promise<void>): Promise<void> {
  await db.collection('trips').doc(tripId).collection('covers').doc(stepId).delete();
  await removeFiles(stepCoverFolder(tripId, stepId));
}

/** Where the photos sent for the cover of a step are, in Storage. */
export function stepCoverFolder(tripId: string, stepId: string): string {
  return `trips/${tripId}/stepcover/${stepId}/`;
}

/** The voice notes of a deleted step (récit 104, règle 35) go with it; their files follow (onTripVoiceNoteDeleted). */
export async function deleteStepVoiceNotes(db: Firestore, tripId: string, stepId: string): Promise<number> {
  const notes = await db.collection('trips').doc(tripId).collection('voiceNotes').where('stepId', '==', stepId).get();
  if (notes.empty) return 0;
  // No limit of 500 writes, as for the places of a trip.
  const writer = db.bulkWriter();
  notes.docs.forEach((d) => void writer.delete(d.ref));
  await writer.close();
  return notes.size;
}

/** The file of a removed voice note, at its own place only, named after the record. */
export function voiceNoteFile(tripId: string, noteId: string, data: { authorId?: unknown } | undefined): string | null {
  if (!data || typeof data.authorId !== 'string' || !/^[A-Za-z0-9_-]{1,64}$/.test(data.authorId)) return null;
  if (!/^[A-Za-z0-9]{1,40}$/.test(noteId)) return null;
  return `trips/${tripId}/voice/${data.authorId}/${noteId}.m4a`;
}

/** A document of a trip (récit 105, règle 41), as the rules write it. */
export interface TripDocumentData {
  ownerId?: unknown;
  file?: unknown;
}

/**
 * The file of a removed document of a trip, in Storage: only the one at its own place, named after
 * the document. The admin principal may remove the record but not the file (the two reads of the
 * Storage rules), and a removal cut halfway would leave it: the server takes it away.
 */
export function tripDocumentFile(tripId: string, docId: string, data: TripDocumentData | undefined): string | null {
  if (!data || typeof data.ownerId !== 'string' || typeof data.file !== 'string') return null;
  if (!/^[A-Za-z0-9]{1,40}$/.test(data.ownerId)) return null;
  if (!['pdf', 'jpg', 'png'].some((ext) => data.file === `${docId}.${ext}`)) return null;
  return `trips/${tripId}/documents/${data.ownerId}/${data.file}`;
}

// --- Photos groupées (récit 104, règle 34, DESIGN-76-notifs A) -----------------------------------
//
// No notice per photo. Each new photo of a trip adds to tripPhotoBursts/{tripId} (counts by author,
// firstAt, dueAt) and pushes dueAt to 10 min after it, never past 45 min after the first photo of
// the burst, so a long send still goes. The digest of the good news (every 15 min, no new
// schedule) then tells the followers of the trip once per burst, through deliver() and its cap.
// Only the functions read and write this collection (firestore.rules).

export const PHOTO_BURSTS = 'tripPhotoBursts';
export const PHOTO_CALM_MS = 10 * 60 * 1000;
export const PHOTO_BURST_MAX_MS = 45 * 60 * 1000;

type Counts = Record<string, number>;

function countsOf(value: unknown): Counts {
  const result: Counts = {};
  if (value && typeof value === 'object') {
    for (const [id, n] of Object.entries(value as Record<string, unknown>)) {
      if (typeof n === 'number' && n > 0) result[id] = n;
    }
  }
  return result;
}

const total = (counts: Counts) => Object.values(counts).reduce((a, b) => a + b, 0);

/** When a burst goes: 10 min of calm after [now], at most 45 min after its first photo. */
export function photoBurstDue(firstAt: Date, now: Date): Date {
  return new Date(Math.min(now.getTime() + PHOTO_CALM_MS, firstAt.getTime() + PHOTO_BURST_MAX_MS));
}

/** A photo was added to the trip: it waits in the burst, nothing is sent now. */
export async function addTripPhotoToBurst(db: Firestore, tripId: string, authorId: unknown, now: Date): Promise<void> {
  if (typeof authorId !== 'string' || !/^[A-Za-z0-9_-]{1,64}$/.test(authorId)) return;
  const ref = db.collection(PHOTO_BURSTS).doc(tripId);
  await db.runTransaction(async (tx) => {
    const doc = await tx.get(ref);
    const counts = doc.exists ? countsOf(doc.get('counts')) : {};
    const firstAt = doc.exists && doc.get('firstAt') instanceof Timestamp ? (doc.get('firstAt') as Timestamp).toDate() : now;
    counts[authorId] = (counts[authorId] ?? 0) + 1;
    tx.set(ref, { counts, firstAt: Timestamp.fromDate(firstAt), dueAt: Timestamp.fromDate(photoBurstDue(firstAt, now)) });
  });
}

/** « Corse : 5 nouvelles photos », « Par Lou et Sam. » */
export function photoBurstNotice(tripId: string, trip: TripData, count: number, authorNames: string[]): Notice {
  const title = count === 1 ? `${trip.title} : une nouvelle photo` : `${trip.title} : ${count} nouvelles photos`;
  const body = authorNames.length === 0 ? 'Touche pour les voir.' : `Par ${joinNames(authorNames)}.`;
  return { channel: 'trips', title, body, tripId };
}

/**
 * Every 15 min (with the digest of the good news): the bursts whose time has come. The followers
 * of the trip with the app are told once (readerIds only, never every member); the author is left
 * out when they are the only one. A photo that came while sending is never lost: the burst goes
 * only if it did not change, else what came stays for the next time.
 */
export async function sendTripPhotoDigests(db: Firestore, send: Sender, now: Date): Promise<number> {
  const due = await db.collection(PHOTO_BURSTS).where('dueAt', '<=', Timestamp.fromDate(now)).get();
  if (due.empty) return 0;
  const members = await loadMembers(db);
  let sent = 0;
  for (const burst of due.docs) {
    const told = countsOf(burst.get('counts'));
    const tripDoc = await db.collection('trips').doc(burst.id).get();
    if (tripDoc.exists && total(told) > 0) {
      const trip = tripDoc.data() as TripData;
      const authors = Object.keys(told).sort();
      const recipients = withApp(members, trip.readerIds ?? [], authors.length === 1 ? authors[0] : null);
      const byId = new Map(members.map((m) => [m.id, m.firstName]));
      const names = authors.map((id) => byId.get(id)).filter((n): n is string => !!n);
      const notice = photoBurstNotice(burst.id, trip, total(told), names);
      if (recipients.length > 0) sent += await notify(db, send, recipients, notice, now);
      const onlyAuthor = authors.length === 1 ? members.find((m) => m.id === authors[0])?.uid ?? null : null;
      sent += await notifyTripGuests(send, burst.id, trip, notice, onlyAuthor, now);
    }
    await db.runTransaction(async (tx) => {
      const current = await tx.get(burst.ref);
      if (!current.exists) return;
      const left = countsOf(current.get('counts'));
      for (const [id, n] of Object.entries(told)) {
        left[id] = (left[id] ?? 0) - n;
        if (left[id] <= 0) delete left[id];
      }
      if (!tripDoc.exists || total(left) === 0) {
        tx.delete(burst.ref);
      } else {
        // What came while sending: a new burst, from now.
        tx.set(burst.ref, { counts: left, firstAt: Timestamp.fromDate(now), dueAt: Timestamp.fromDate(photoBurstDue(now, now)) });
      }
    });
  }
  return sent;
}

// --- Film de la journée (récit 108, règle 32, PRD 156 et 157) --------------------------------------
//
// A participant publishes the film of a step for a day: trips/{tripId}/films/{stepId}_{yyyymmdd},
// its file sent before at trips/{tripId}/films/{authorId}/{filmId}.mp4. One notice to the followers
// of the trip with the app (readerIds only: never for a trip hidden from someone), the author left
// out, through notify() and its cap. The photos waiting in the burst are told by the film: the
// burst goes, so the same day never rings twice. No schedule: the record itself starts it.

export interface FilmData {
  authorId?: unknown;
  authorName?: unknown;
  stepId?: unknown;
  day?: unknown;
}

const SAFE_ID = /^[A-Za-z0-9_-]{1,64}$/;

/** The file of a film, at its own place only, named after its record; null for anything else. */
export function filmFile(tripId: string, filmId: string, data: FilmData | undefined): string | null {
  if (!data || typeof data.authorId !== 'string' || !SAFE_ID.test(data.authorId)) return null;
  if (!/^[A-Za-z0-9_-]{1,64}_[0-9]{8}$/.test(filmId)) return null;
  return `trips/${tripId}/films/${data.authorId}/${filmId}.mp4`;
}

const MONTHS = ['janvier', 'février', 'mars', 'avril', 'mai', 'juin', 'juillet', 'août', 'septembre', 'octobre', 'novembre', 'décembre'];

/** « 12 juillet » from « 2027-07-12 »; the text as it is when it is not a day. */
export function filmDay(day: string): string {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(day);
  if (!match) return day;
  const month = MONTHS[Number(match[2]) - 1];
  return month ? `${Number(match[3])} ${month}` : day;
}

/** « Corse : le film du 12 juillet », « Ajaccio, par Lou. Touche pour le voir. » */
export function filmNotice(tripId: string, trip: TripData, place: string | null, day: string, authorName: string | null): Notice {
  const where = place ? `${place.split(',')[0].trim()}, ` : '';
  const who = authorName ? `par ${authorName}` : 'par un participant';
  return { channel: 'trips', title: `${trip.title} : le film du ${filmDay(day)}`, body: `${where}${who}. Touche pour le voir.`, tripId };
}

/** A film was published: the followers are told once, and the photos waiting to be told go with it. */
export async function notifyFilm(db: Firestore, send: Sender, tripId: string, data: FilmData | undefined): Promise<number> {
  if (!data || typeof data.authorId !== 'string' || typeof data.stepId !== 'string' || typeof data.day !== 'string') return 0;
  const tripDoc = await db.collection('trips').doc(tripId).get();
  if (!tripDoc.exists) return 0;
  const trip = tripDoc.data() as TripData;
  // The burst of photos is left alone: it counts by author, not by step, and may hold the photos of
  // another step still to be told (C1 of #559). A film is mostly published the next day, long after.
  const members = await loadMembers(db);
  const recipients = withApp(members, trip.readerIds ?? [], data.authorId);
  if (recipients.length === 0 && guestCount(trip) === 0) return 0;
  const step = SAFE_ID.test(data.stepId) ? await db.collection('trips').doc(tripId).collection('steps').doc(data.stepId).get() : null;
  const place = step?.exists && typeof step.get('place') === 'string' ? (step.get('place') as string) : null;
  const author = members.find((m) => m.id === data.authorId)?.firstName ?? (typeof data.authorName === 'string' ? data.authorName : null);
  return tellAll(db, send, recipients, tripId, trip, filmNotice(tripId, trip, place, data.day, author), uidOf(members, data.authorId));
}

/** The films of a deleted step go with it; their files follow (onTripFilmDeleted). */
export async function deleteStepFilms(db: Firestore, tripId: string, stepId: string): Promise<number> {
  const films = await db.collection('trips').doc(tripId).collection('films').where('stepId', '==', stepId).get();
  if (films.empty) return 0;
  const writer = db.bulkWriter();
  films.docs.forEach((d) => void writer.delete(d.ref));
  await writer.close();
  return films.size;
}

// --- La story du jour (récit 142) ------------------------------------------------------------------
//
// trips/{tripId}/stories/{day}: one story a day for the whole trip (firestore.rules). Its creation
// tells the followers once; a participant who adds to it tells nobody (the card of the gazette
// changes, no new notice). A video no longer named takes its files with it; a story left empty
// goes; a removed story takes the files of its videos and its thread. A photo stays in the album.

export interface StoryVideo {
  id?: unknown;
  takenAt?: unknown;
  seconds?: unknown;
}

export interface StoryEntry {
  name?: unknown;
  photos?: unknown;
  videos?: unknown;
}

export interface StoryData {
  authorId?: unknown;
  authorName?: unknown;
  items?: unknown;
}

const STORY_VIDEO_ID = /^[A-Za-z0-9]{1,40}$/;

function storyEntries(data: StoryData | undefined): Record<string, StoryEntry> {
  const items = data?.items;
  return items && typeof items === 'object' ? (items as Record<string, StoryEntry>) : {};
}

function entryPhotos(entry: StoryEntry | undefined): string[] {
  return Array.isArray(entry?.photos) ? (entry.photos as unknown[]).filter((p): p is string => typeof p === 'string') : [];
}

function entryVideos(entry: StoryEntry | undefined): StoryVideo[] {
  return Array.isArray(entry?.videos) ? (entry.videos as unknown[]).filter((v): v is StoryVideo => !!v && typeof v === 'object') : [];
}

/** The files of the videos of a story, at their own place only: the mp4 and its thumbnail. */
export function storyVideoFiles(tripId: string, data: StoryData | undefined): string[] {
  const files: string[] = [];
  for (const [memberId, entry] of Object.entries(storyEntries(data))) {
    if (!SAFE_ID.test(memberId)) continue;
    for (const video of entryVideos(entry)) {
      if (typeof video.id !== 'string' || !STORY_VIDEO_ID.test(video.id)) continue;
      files.push(`trips/${tripId}/stories/${memberId}/${video.id}.mp4`, `trips/${tripId}/stories/${memberId}/${video.id}-thumb.jpg`);
    }
  }
  return files;
}

/** The files of the videos [before] named and [after] no longer names. */
export function removedStoryVideoFiles(tripId: string, before: StoryData | undefined, after: StoryData | undefined): string[] {
  const kept = new Set(storyVideoFiles(tripId, after));
  return storyVideoFiles(tripId, before).filter((f) => !kept.has(f));
}

/** True when no entry of the story holds a photo or a video any more. */
export function isEmptyStory(data: StoryData | undefined): boolean {
  return Object.values(storyEntries(data)).every((e) => entryPhotos(e).length + entryVideos(e).length === 0);
}

/** « Corse : la story du 12 juillet », « Lou a partagé sa journée. Touche pour la voir. » */
export function storyNotice(tripId: string, trip: TripData, day: string, authorName: string | null): Notice {
  const who = authorName ?? 'Un participant';
  return { channel: 'trips', title: `${trip.title} : la story du ${filmDay(day)}`, body: `${who} a partagé la journée. Touche pour la voir.`, tripId };
}

/** A story was created: the followers of the trip with the app are told once, its creator left out. */
export async function notifyStory(db: Firestore, send: Sender, tripId: string, day: string, data: StoryData | undefined): Promise<number> {
  if (!data || typeof data.authorId !== 'string') return 0;
  const tripDoc = await db.collection('trips').doc(tripId).get();
  if (!tripDoc.exists) return 0;
  const trip = tripDoc.data() as TripData;
  const members = await loadMembers(db);
  const recipients = withApp(members, trip.readerIds ?? [], data.authorId);
  if (recipients.length === 0 && guestCount(trip) === 0) return 0;
  const author = members.find((m) => m.id === data.authorId)?.firstName ?? (typeof data.authorName === 'string' ? data.authorName : null);
  return tellAll(db, send, recipients, tripId, trip, storyNotice(tripId, trip, day, author), uidOf(members, data.authorId));
}

/**
 * The story as it is once the entry of [memberId] loses [photoId] (a photo removed from the album),
 * or loses everything when [photoId] is null (a member gone): null when nothing changes.
 */
export function storyWithout(data: StoryData | undefined, memberId: string, photoId: string | null): { items: Record<string, StoryEntry>; photoCount: number; videoCount: number } | null {
  const entries = storyEntries(data);
  const entry = entries[memberId];
  if (!entry) return null;
  const items = { ...entries };
  if (photoId === null) {
    delete items[memberId];
  } else {
    const photos = entryPhotos(entry);
    if (!photos.includes(photoId)) return null;
    const left = { ...entry, photos: photos.filter((p) => p !== photoId) };
    if (left.photos.length + entryVideos(entry).length === 0) delete items[memberId];
    else items[memberId] = left;
  }
  const all = Object.values(items);
  return {
    items,
    photoCount: all.reduce((n, e) => n + entryPhotos(e).length, 0),
    videoCount: all.reduce((n, e) => n + entryVideos(e).length, 0),
  };
}

/**
 * Takes [photoId] (or everything when null) of [memberId] out of every story of the trip, each in
 * its own transaction so a participant adding at the same time is never lost. Returns how many
 * stories changed; one left empty is removed by onTripStoryUpdated.
 */
export async function removeFromStories(db: Firestore, tripId: string, memberId: string, photoId: string | null): Promise<number> {
  const stories = await db.collection('trips').doc(tripId).collection('stories').get();
  let changed = 0;
  for (const story of stories.docs) {
    const done = await db.runTransaction(async (tx) => {
      const fresh = await tx.get(story.ref);
      if (!fresh.exists) return false;
      const next = storyWithout(fresh.data() as StoryData, memberId, photoId);
      if (!next) return false;
      tx.update(story.ref, { ...next, changedFor: memberId, updatedAt: Timestamp.now() });
      return true;
    });
    if (done) changed++;
  }
  return changed;
}

// --- La fin du voyage (récit 142, règle 10) ---------------------------------------------------------
//
// trips/{tripId}/tripFilm/voyage: the film made of all the stories, published once by the creator of
// the trip (firestore.rules). Its creation tells the followers once; its removal takes its file and
// its thread film:{tripId}:voyage.

export interface EndFilmData {
  authorId?: unknown;
  authorName?: unknown;
  storyCount?: unknown;
}

/** The file of the film of the trip, at its own place only. */
export function endFilmFile(tripId: string, filmId: string, data: EndFilmData | undefined): string | null {
  if (filmId !== 'voyage' || !data || typeof data.authorId !== 'string' || !SAFE_ID.test(data.authorId)) return null;
  return `trips/${tripId}/tripfilm/${data.authorId}/voyage.mp4`;
}

/** « Clairval : le film du voyage », « Fait avec 5 stories, par Lou. Touche pour le voir. » */
export function endFilmNotice(tripId: string, trip: TripData, storyCount: number | null, authorName: string | null): Notice {
  const made = storyCount && storyCount > 0 ? `Fait avec ${storyCount === 1 ? '1 story' : `${storyCount} stories`}, ` : '';
  const who = authorName ? `par ${authorName}` : 'par le créateur du voyage';
  const body = `${made}${who}. Touche pour le voir.`;
  return { channel: 'trips', title: `${trip.title} : le film du voyage`, body: body.charAt(0).toUpperCase() + body.slice(1), tripId };
}

/** The film of the trip was published: its followers with the app are told once, its author left out. */
export async function notifyEndFilm(db: Firestore, send: Sender, tripId: string, data: EndFilmData | undefined): Promise<number> {
  if (!data || typeof data.authorId !== 'string') return 0;
  const tripDoc = await db.collection('trips').doc(tripId).get();
  if (!tripDoc.exists) return 0;
  const trip = tripDoc.data() as TripData;
  const members = await loadMembers(db);
  const recipients = withApp(members, trip.readerIds ?? [], data.authorId);
  if (recipients.length === 0 && guestCount(trip) === 0) return 0;
  const author = members.find((m) => m.id === data.authorId)?.firstName ?? (typeof data.authorName === 'string' ? data.authorName : null);
  const count = typeof data.storyCount === 'number' ? data.storyCount : null;
  return tellAll(db, send, recipients, tripId, trip, endFilmNotice(tripId, trip, count, author), uidOf(members, data.authorId));
}

// --- Le rappel du soir (récit 142, règle 11) --------------------------------------------------------
//
// At 20 h (Paris), during a trip, a participant who added photos to its album that day and put
// nothing in the story of the day is reminded once. Sent by arrivalReminder (every 30 min): no new
// onSchedule. storyReminders/{day} marks the evening done, so a second run of 20 h sends nothing.
// Its own Android channel (storyReminder) turns it off; it is a notice of the trips for the
// settings of the app, and keeps the cap of 3 an hour.

export const STORY_REMINDER_HOUR = 20;
const STORY_REMINDERS = 'storyReminders';

function parisHourOf(now: Date): number {
  return Number(new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/Paris', hour: '2-digit', hourCycle: 'h23' }).format(now));
}

function parisDayOf(at: Date): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Europe/Paris', year: 'numeric', month: '2-digit', day: '2-digit' }).format(at);
}

/** « Clairval : ta story du jour ? » or, the story begun, « Ajoute tes photos à la story de Clairval ». */
export function storyReminderNotice(tripId: string, trip: TripData, photos: number, storyExists: boolean): Notice {
  if (storyExists) {
    return { channel: 'storyReminder', title: trip.title, body: `Ajoute tes photos à la story de ${trip.title}. Touche pour les choisir.`, tripId };
  }
  const added = photos === 1 ? '1 photo' : `${photos} photos`;
  return { channel: 'storyReminder', title: `${trip.title} : ta story du jour ?`, body: `Tu as ajouté ${added} aujourd'hui. Touche pour partager ta story.`, tripId };
}

/**
 * Who of [participants] is reminded: the authors of photos added [today], with nothing of their
 * own in the story of the day. Returns each with how many photos they added.
 */
export function storyReminderTargets(participants: string[], photoAuthors: string[], story: StoryData | undefined): Map<string, number> {
  const counts = new Map<string, number>();
  for (const author of photoAuthors) if (participants.includes(author)) counts.set(author, (counts.get(author) ?? 0) + 1);
  const entries = storyEntries(story);
  for (const id of [...counts.keys()]) {
    const own = entries[id];
    if (own && entryPhotos(own).length + entryVideos(own).length > 0) counts.delete(id);
  }
  return counts;
}

/** The reminders of the evening, once a day at 20 h; 0 the rest of the time. */
export async function sendStoryReminders(db: Firestore, send: Sender, now: Date): Promise<number> {
  if (parisHourOf(now) !== STORY_REMINDER_HOUR) return 0;
  const today = parisDayOf(now);
  // Marked first: a run that fails halfway never reminds twice.
  const marker = db.collection(STORY_REMINDERS).doc(today);
  const done = await db.runTransaction(async (tx) => {
    if ((await tx.get(marker)).exists) return true;
    tx.set(marker, { at: Timestamp.fromDate(now) });
    return false;
  });
  if (done) return 0;
  const trips = await db.collection('trips').where('endDate', '>=', today).get();
  let members: Member[] | null = null;
  let sent = 0;
  const since = Timestamp.fromMillis(now.getTime() - 24 * 60 * 60 * 1000);
  for (const tripDoc of trips.docs) {
    const trip = tripDoc.data() as TripData & { startDate?: unknown };
    if (typeof trip.startDate !== 'string' || trip.startDate > today) continue;
    const photos = await tripDoc.ref.collection('photos').where('createdAt', '>=', since).select('authorId', 'createdAt').get();
    const authors = photos.docs
      .filter((d) => {
        const at = d.get('createdAt');
        return at instanceof Timestamp && parisDayOf(at.toDate()) === today;
      })
      .map((d) => d.get('authorId'))
      .filter((a): a is string => typeof a === 'string');
    if (authors.length === 0) continue;
    const story = await tripDoc.ref.collection('stories').doc(today).get();
    const targets = storyReminderTargets(trip.participantIds ?? [], authors, story.exists ? (story.data() as StoryData) : undefined);
    if (targets.size === 0) continue;
    members ??= await loadMembers(db);
    for (const [memberId, count] of targets) {
      const recipients = withApp(members, [memberId], null);
      if (recipients.length > 0) sent += await notify(db, send, recipients, storyReminderNotice(tripDoc.id, trip, count, story.exists));
    }
  }
  return sent;
}
