// Voyage partagé (DEV-9, récit 145): a trip stays in the family of its creator, and its followers
// from another family (trip.guestUids, their family in trip.guestFamilies) are told of the arrival
// and of the photos, what their page of the trip shows (films and stories come later). Each guest
// is told in THEIR family (its name before the title, its settings and cap), and the notice carries
// tripFamilyId so the app opens the trip where it is. Nothing is ever written in the guest's family.

import { FieldPath, FieldValue, type DocumentReference, type Firestore } from 'firebase-admin/firestore';
import type { Notice } from './logic';
import { familyKey } from './signupGate';
import { getFirestore, inFamilyOf, ROOT_FAMILY, servedFamily } from './familyScope';
import { loadMembers, memberForUid, notify, type Sender } from './store';

export interface GuestFields {
  guestUids?: unknown;
  guestFamilies?: unknown;
}

/** The guests of a trip of [origin] to tell, by family: [exceptUid] (the author) and anyone of [origin] left out. */
export function guestsByFamily(trip: GuestFields, origin: string, exceptUid: string | null): Map<string, string[]> {
  const uids = Array.isArray(trip.guestUids) ? trip.guestUids.filter((u): u is string => typeof u === 'string') : [];
  const families = trip.guestFamilies && typeof trip.guestFamilies === 'object' ? trip.guestFamilies as Record<string, unknown> : {};
  const byFamily = new Map<string, string[]>();
  for (const uid of uids) {
    const fid = families[uid];
    if (uid === exceptUid || typeof fid !== 'string' || fid === '' || fid === origin) continue;
    byFamily.set(fid, [...(byFamily.get(fid) ?? []), uid]);
  }
  return byFamily;
}

/** Tells the guests of the trip [tripId] (of the family being served) [notice], each in their family. */
export async function notifyTripGuests(
  send: Sender, tripId: string, trip: GuestFields, notice: Notice, exceptUid: string | null = null, now?: Date,
): Promise<number> {
  if (!Array.isArray(trip.guestUids) || trip.guestUids.length === 0) return 0;
  const origin = servedFamily()?.fid ?? ROOT_FAMILY;
  const details = await guestDetails(getFirestore().collection('trips').doc(tripId), trip);
  const byFamily = guestsByFamily({ guestUids: trip.guestUids, guestFamilies: familiesOf(details) }, origin, exceptUid);
  let sent = 0;
  for (const [fid, uids] of byFamily) {
    sent += await inFamilyOf(fid, async () => {
      const db = getFirestore();
      const members = await loadMembers(db);
      const ids = uids
        .map((uid) => memberForUid(members, uid))
        .filter((m) => m != null && m.profile !== 'childWithoutApp')
        .map((m) => m!.id);
      if (ids.length === 0) return 0;
      return notify(db, send, ids, { ...notice, tripId, tripFamilyId: origin }, now);
    });
  }
  return sent;
}

// --- Who may follow (audit d'étanchéité, M1) ------------------------------------------------------
// The rules let anyone with a familyAccess card name guests, which a member of a new family only
// has too. The server keeps only the guests of a family the creator of the trip is in (their
// familyAccess card, and the family of today when their address is listed there), and only an
// account that is a member of that family. Any other guest is taken off at once.

const GUEST_FIELDS = ['guestUids', 'guestNames', 'guestFamilies'] as const;

/** trips/{t}/guests/{uid}: the name and the family of a guest, read by those who manage the trip only (audit F1). */
export const GUESTS = 'guests';

export interface GuestDetail { name: string; familyId: string }

/** The name and family of each guest of [ref]: trips/{t}/guests, else the old fields of the trip. */
export async function guestDetails(ref: DocumentReference, trip?: GuestFields & { guestNames?: unknown }): Promise<Map<string, GuestDetail>> {
  const details = new Map<string, GuestDetail>();
  const names = trip?.guestNames && typeof trip.guestNames === 'object' ? trip.guestNames as Record<string, unknown> : {};
  const families = trip?.guestFamilies && typeof trip.guestFamilies === 'object' ? trip.guestFamilies as Record<string, unknown> : {};
  for (const uid of new Set([...Object.keys(names), ...Object.keys(families)])) {
    details.set(uid, { name: typeof names[uid] === 'string' ? names[uid] as string : '', familyId: typeof families[uid] === 'string' ? families[uid] as string : '' });
  }
  for (const d of (await ref.collection(GUESTS).get()).docs) {
    details.set(d.id, { name: String(d.get('name') ?? ''), familyId: String(d.get('familyId') ?? '') });
  }
  return details;
}

function familiesOf(details: Map<string, GuestDetail>): Record<string, string> {
  return Object.fromEntries([...details].filter(([, d]) => d.familyId !== '').map(([uid, d]) => [uid, d.familyId]));
}

/** The old guestNames and guestFamilies of [ref] (before audit F1) move to trips/{t}/guests. */
export async function moveOldGuestFields(ref: DocumentReference, trip: GuestFields & { guestNames?: unknown }): Promise<void> {
  if (trip.guestNames === undefined && trip.guestFamilies === undefined) return;
  const details = await guestDetails(ref, trip);
  const uids = new Set(Array.isArray(trip.guestUids) ? trip.guestUids.filter((u): u is string => typeof u === 'string') : []);
  const batch = ref.firestore.batch();
  for (const [uid, d] of details) if (uids.has(uid)) batch.set(ref.collection(GUESTS).doc(uid), { name: d.name.slice(0, 40), familyId: d.familyId });
  batch.update(ref, { guestNames: FieldValue.delete(), guestFamilies: FieldValue.delete() });
  await batch.commit();
}

/** True when the followers of another family changed between [before] and [after]. */
export function guestsChanged(before: Record<string, unknown> | undefined, after: Record<string, unknown> | undefined): boolean {
  return GUEST_FIELDS.some((k) => JSON.stringify(before?.[k] ?? null) !== JSON.stringify(after?.[k] ?? null));
}

/** The families of the creator of the trip [trip] (being served), the family of the trip left out. */
async function creatorFamilies(creatorId: unknown): Promise<Set<string>> {
  if (typeof creatorId !== 'string' || creatorId === '') return new Set();
  const creator = await getFirestore().collection('members').doc(creatorId).get();
  const key = familyKey(creator.get('email') as string | undefined);
  if (key === null) return new Set();
  const access = await getFirestore().collection('familyAccess').doc(key).get();
  const listed = access.get('families');
  const families = new Set<string>(Array.isArray(listed) ? listed.filter((f): f is string => typeof f === 'string') : []);
  const atRoot = await inFamilyOf(ROOT_FAMILY, async () => (await getFirestore().collection('memberEmails').doc(key).get()).exists);
  if (atRoot) families.add(ROOT_FAMILY);
  return families;
}

/** The guests of the trip [ref] (of the family being served) who may not follow it. */
export async function guestsToDrop(ref: DocumentReference, trip: GuestFields & { creatorId?: unknown }): Promise<string[]> {
  const uids = Array.isArray(trip.guestUids) ? trip.guestUids : [];
  if (uids.length === 0) return [];
  const origin = servedFamily()?.fid ?? ROOT_FAMILY;
  const allowed = await creatorFamilies(trip.creatorId);
  const families: Record<string, unknown> = familiesOf(await guestDetails(ref, trip));
  const drop: string[] = [];
  for (const uid of uids) {
    const fid = typeof uid === 'string' ? families[uid] : null;
    const ok = typeof uid === 'string' && typeof fid === 'string' && fid !== origin && allowed.has(fid)
      && await inFamilyOf(fid, async () => !(await getFirestore().collection('members').where('uid', '==', uid).limit(1).get()).empty);
    if (!ok) drop.push(String(uid));
  }
  return drop;
}

/** Takes [drop] off the followers of [ref], with their names and families. */
export async function dropGuests(ref: DocumentReference, drop: string[]): Promise<void> {
  if (drop.length === 0) return;
  for (const uid of drop) await ref.collection(GUESTS).doc(uid).delete();
  const update: unknown[] = ['guestUids', FieldValue.arrayRemove(...drop)];
  for (const uid of drop) {
    update.push(new FieldPath('guestNames', uid), FieldValue.delete(), new FieldPath('guestFamilies', uid), FieldValue.delete());
  }
  await (ref.update as (...args: unknown[]) => Promise<unknown>)(...update);
}

// --- Followers without the app yet (07/12) --------------------------------------------------------
// A member of another family who has no account yet can be ticked too: their line waits in
// trips/{t}/guests/m-{memberId} ({name, familyId}), nothing on the trip itself, so they read
// nothing. At their first sign-in in that family, the line becomes a real follower (guestUids).

/** The id of the waiting line of [memberId] in trips/{t}/guests. */
export const PENDING_PREFIX = 'm-';

export function pendingMemberId(guestId: string): string | null {
  return guestId.startsWith(PENDING_PREFIX) && guestId.length > PENDING_PREFIX.length ? guestId.slice(PENDING_PREFIX.length) : null;
}

/**
 * True when the waiting line of [memberId] of family [familyId] may stay on the trip [trip] (of the
 * family being served): another family the creator is in, where that member exists.
 */
export async function pendingGuestAllowed(trip: { creatorId?: unknown }, memberId: string, familyId: string): Promise<boolean> {
  const origin = servedFamily()?.fid ?? ROOT_FAMILY;
  if (familyId === '' || familyId === origin) return false;
  if (!(await creatorFamilies(trip.creatorId)).has(familyId)) return false;
  return inFamilyOf(familyId, async () => (await getFirestore().collection('members').doc(memberId).get()).exists);
}

/**
 * Bug 13/12: a waiting line written for a member who ALREADY has an account in their family (the
 * phone of the creator read the list before their sign-in, or from its copy) never became a follower:
 * the adoption only runs at the first sign-in, already past. So the line is adopted at once when
 * that member is linked. [line] is trips/{t}/guests/m-{memberId}; returns true when adopted.
 */
export async function adoptIfSignedIn(db: Firestore, line: DocumentReference, memberId: string, familyId: string): Promise<boolean> {
  const uid = await inFamilyOf(familyId, async () => (await getFirestore().collection('members').doc(memberId).get()).get('uid'));
  if (typeof uid !== 'string' || uid === '') return false;
  const trip = line.parent.parent;
  if (!trip) return false;
  const name = String((await line.get()).get('name') ?? '').slice(0, 40);
  const batch = db.batch();
  batch.set(trip.collection(GUESTS).doc(uid), { name, familyId });
  batch.update(trip, { guestUids: FieldValue.arrayUnion(uid) });
  batch.delete(line);
  await batch.commit();
  return true;
}

/**
 * [memberId] of the family being served just linked the account [uid]: each trip of another family
 * where they wait becomes one they follow. Returns how many trips. [db] is the unscoped database.
 */
export async function adoptPendingGuest(db: Firestore, memberId: string, uid: string): Promise<number> {
  const fid = servedFamily()?.fid ?? ROOT_FAMILY;
  const id = `${PENDING_PREFIX}${memberId}`;
  const lines = (await db.collectionGroup(GUESTS).get()).docs.filter((d) => d.id === id && d.get('familyId') === fid);
  let adopted = 0;
  for (const line of lines) {
    const trip = line.ref.parent.parent;
    if (!trip) continue;
    const batch = db.batch();
    batch.set(trip.collection(GUESTS).doc(uid), { name: String(line.get('name') ?? '').slice(0, 40), familyId: fid });
    batch.update(trip, { guestUids: FieldValue.arrayUnion(uid) });
    batch.delete(line.ref);
    try {
      await batch.commit();
      adopted++;
    } catch {
      // The trip is gone: its line goes with it.
      await line.ref.delete().catch(() => undefined);
    }
  }
  return adopted;
}
