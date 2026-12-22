// « Carnet de baroudeur », the companions of a trip (récit 123 suite). A member who adds a trip to
// their carnet may say who came: members/{authorId}/travelPlaces/{placeId}.companionIds. The carnet
// stays private (each member reads only their own), so the server copies each place into the
// carnet of each companion, at members/{companionId}/travelPlaces/{authorId}_{placeId}, with who
// shared it. The copies follow the place: changed with it, gone with it or when the companion is
// taken out. A companion who removes the trip from their carnet leaves a mark in
// members/{companionId}/travelPlaceLeft/{tripKey}, and the trip is not copied to them again.
//
// Who may receive a copy: a member with the app, not the author. A child's trip goes only to its
// parents (parentIds) or to other children, never to another adult. A copy never starts a copy: it
// carries sharedById, and the trigger ignores it, so there is no loop. The trigger is idempotent.
//
// A member without the app may be listed too (demande de l'admin du 29/11): their name shows on the
// trip of the author, and nothing is copied. Once they have the app (their account linked, or a child
// given the app), partMemberCarnet of onMemberWritten copies to them the trips that list them.

import { FieldValue, type DocumentData, type Firestore } from 'firebase-admin/firestore';
import { inRootFamily } from './families';

/** At most this many companions for one trip (rules). */
export const MAX_COMPANIONS = 12;

export interface CarnetMember {
  id: string;
  firstName: string;
  profile: string;
  parentIds: string[];
  uid: string | null;
}

/** The id of the copy of [placeId] in a companion's carnet. */
export function copyId(authorId: string, placeId: string): string {
  return `${authorId}_${placeId}`;
}

/** The trip of a place as a companion sees it: the same for all the places of one trip, kept when the trip is edited. */
export function tripKey(authorId: string, placeId: string, data: DocumentData): string {
  const tripId = typeof data.tripId === 'string' && data.tripId.length > 0 ? data.tripId : placeId;
  return `${authorId}_${tripId}`;
}

/** A copy written by the server: never copied again. */
export function isCopy(data: DocumentData | null | undefined): boolean {
  return !!data && typeof data.sharedById === 'string';
}

/** The companions listed on a place written by its member, without doubles, the author or anything else than an id. */
export function listedCompanions(authorId: string, data: DocumentData | null | undefined): string[] {
  if (!data || isCopy(data) || !Array.isArray(data.companionIds)) return [];
  const ids = data.companionIds.filter((id: unknown): id is string => typeof id === 'string' && id.length > 0 && id !== authorId);
  return [...new Set(ids)].slice(0, MAX_COMPANIONS);
}

/**
 * May [companion] receive a trip of [author]? Only a member with the app, and a child's trip never
 * goes to an adult who is not one of its parents.
 */
export function mayReceive(author: CarnetMember, companion: CarnetMember): boolean {
  if (companion.id === author.id || !companion.uid || companion.profile === 'childWithoutApp') return false;
  if (author.profile !== 'adult' && companion.profile === 'adult') return author.parentIds.includes(companion.id);
  return true;
}

/** May [data] (a member) have a carnet at all: an account, and not a child without the app. */
export function hasCarnet(data: DocumentData | null | undefined): boolean {
  return !!data && typeof data.uid === 'string' && data.uid.length > 0 && data.profile !== 'childWithoutApp';
}

/**
 * The member [memberId] was written: when they get a carnet now (they had none), the trips that list
 * them as a companion come into it, with the same checks as always (a child's trip, a trip they left).
 * Returns how many copies were written.
 */
export async function catchUpTravelPlaceCopies(
  db: Firestore,
  memberId: string,
  before: DocumentData | null,
  after: DocumentData | null,
): Promise<number> {
  if (hasCarnet(before) || !hasCarnet(after)) return 0;
  const listing = await db.collectionGroup('travelPlaces').where('companionIds', 'array-contains', memberId).get();
  let written = 0;
  for (const place of listing.docs) {
    if (!inRootFamily(place.ref)) continue;
    const authorId = place.ref.parent.parent?.id;
    if (!authorId || authorId === memberId) continue;
    written += (await syncTravelPlaceCopies(db, authorId, place.id, null, place.data())).written;
  }
  return written;
}

function toMember(id: string, data: DocumentData | undefined): CarnetMember | null {
  if (!data) return null;
  return {
    id,
    firstName: typeof data.firstName === 'string' ? data.firstName : '',
    profile: typeof data.profile === 'string' ? data.profile : 'adult',
    parentIds: Array.isArray(data.parentIds) ? data.parentIds.filter((p: unknown): p is string => typeof p === 'string') : [],
    uid: typeof data.uid === 'string' && data.uid.length > 0 ? data.uid : null,
  };
}

/** What a companion's carnet keeps of the place: the place itself and who shared it, never the list of companions. */
export function copyOf(authorId: string, author: CarnetMember, placeId: string, data: DocumentData): DocumentData {
  const copy: DocumentData = {
    name: data.name,
    country: data.country ?? null,
    countryCode: data.countryCode ?? null,
    lat: data.lat,
    lng: data.lng,
    date: data.date,
    days: data.days,
    createdAt: data.createdAt ?? FieldValue.serverTimestamp(),
    tripId: tripKey(authorId, placeId, data),
    sharedById: authorId,
    sharedByName: author.firstName,
  };
  if (typeof data.tripName === 'string' && data.tripName.length > 0) copy.tripName = data.tripName;
  return copy;
}

/**
 * A place of [authorId] was written ([before] → [after], null when absent): the copies follow.
 * Returns how many copies were written and deleted.
 */
export async function syncTravelPlaceCopies(
  db: Firestore,
  authorId: string,
  placeId: string,
  before: DocumentData | null,
  after: DocumentData | null,
): Promise<{ written: number; deleted: number }> {
  if (isCopy(before) || isCopy(after)) return { written: 0, deleted: 0 };
  const was = listedCompanions(authorId, before);
  const now = listedCompanions(authorId, after);
  if (was.length === 0 && now.length === 0) return { written: 0, deleted: 0 };
  const members = db.collection('members');
  const writer = db.bulkWriter();
  let written = 0;
  let deleted = 0;
  const drop = (companionId: string) => {
    writer.delete(members.doc(companionId).collection('travelPlaces').doc(copyId(authorId, placeId)));
    deleted++;
  };
  was.filter((id) => !now.includes(id)).forEach(drop);
  if (after && now.length > 0) {
    const snaps = await db.getAll(members.doc(authorId), ...now.map((id) => members.doc(id)));
    const author = toMember(authorId, snaps[0].data());
    const key = tripKey(authorId, placeId, after);
    const left = await db.getAll(...now.map((id) => members.doc(id).collection('travelPlaceLeft').doc(key)));
    now.forEach((companionId, i) => {
      const companion = toMember(companionId, snaps[i + 1].data());
      const allowed = author !== null && companion !== null && mayReceive(author, companion) && !left[i].exists;
      if (!allowed) {
        // Taken back from the trip, or never allowed: no copy, and none left from before.
        if (snaps[i + 1].exists) drop(companionId);
        return;
      }
      writer.set(members.doc(companionId).collection('travelPlaces').doc(copyId(authorId, placeId)), copyOf(authorId, author!, placeId, after));
      written++;
    });
  }
  await writer.close();
  return { written, deleted };
}

/** The member [authorId] goes: the copies of their trips leave the carnets of their companions. */
export async function deleteTravelPlaceCopiesOf(db: Firestore, authorId: string): Promise<number> {
  const places = await db.collection('members').doc(authorId).collection('travelPlaces').get();
  const writer = db.bulkWriter();
  let deleted = 0;
  for (const place of places.docs) {
    for (const companionId of listedCompanions(authorId, place.data())) {
      writer.delete(db.collection('members').doc(companionId).collection('travelPlaces').doc(copyId(authorId, place.id)));
      deleted++;
    }
  }
  await writer.close();
  return deleted;
}
