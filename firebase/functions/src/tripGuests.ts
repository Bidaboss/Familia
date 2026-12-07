// Voyage partagé (DEV-9, récit 145): a trip stays in the family of its creator, and its followers
// from another family (trip.guestUids, their family in trip.guestFamilies) are told of the arrival
// and of the photos, what their page of the trip shows (films and stories come later). Each guest
// is told in THEIR family (its name before the title, its settings and cap), and the notice carries
// tripFamilyId so the app opens the trip where it is. Nothing is ever written in the guest's family.

import type { Notice } from './logic';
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
  const origin = servedFamily()?.fid ?? ROOT_FAMILY;
  const byFamily = guestsByFamily(trip, origin, exceptUid);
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
