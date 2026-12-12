// Voyage partagé (DEV-9 suite): the photos, videos and films of a trip, for its followers from
// another family (trip.guestUids). Their app asks this function for the links of the files it shows,
// instead of reading Storage: a rule of storage.rules for them would read documents of another family
// (2 at most per request in production, and twice a rule that passed the emulator broke the photos
// of everyone, 06-07/12). So storage.rules stays as it is, and the files of everyone with it.
//
// Only the album (photos and its videos), the covers and the films of the trip: never its stories
// (kept to each family, 145 quindecies), its documents or its voice notes. Nothing is ever written.

import { getFirestore as adminFirestore, type Firestore } from 'firebase-admin/firestore';
import { getDownloadURL, getStorage as adminStorage } from 'firebase-admin/storage';
import { inFamily, ROOT_FAMILY } from './familyScope';

/** The most links asked at once (a page of the guest's screen asks far fewer). */
export const MAX_GUEST_PATHS = 60;

const ID = '[A-Za-z0-9_-]{1,64}';
const PHOTO = '[A-Za-z0-9]{1,40}';
/** Folders of a trip that are not a participant's album folder. */
const NOT_AN_AUTHOR = new Set(['cover', 'stepcover', 'films', 'tripfilm', 'stories', 'documents', 'voice', 'photos']);

const ALBUM = new RegExp(`^(${ID})/(([1-9]|[12][0-9]|30)(-thumb)?[.]jpg|3[12][.]mp4|3[12]-thumb[.]jpg)$`);
const OTHERS = [
  new RegExp(`^cover/${ID}/${PHOTO}(-thumb)?[.]jpg$`),
  new RegExp(`^stepcover/${ID}/${ID}/${PHOTO}(-thumb)?[.]jpg$`),
  new RegExp(`^films/${ID}/${ID}_[0-9]{8}[.]mp4$`),
  new RegExp(`^tripfilm/${ID}/voyage[.]mp4$`),
];

export function isId(value: unknown): value is string {
  return typeof value === 'string' && new RegExp(`^${ID}$`).test(value);
}

/**
 * True for a file of the trip [tripId] its guests may see, as the app names it (relative to the
 * family of the trip): « trips/t1/m1/3-thumb.jpg », « trips/t1/films/m1/s1_20270711.mp4 »…
 */
export function isGuestMedia(tripId: string, path: string): boolean {
  const prefix = `trips/${tripId}/`;
  if (!isId(tripId) || typeof path !== 'string' || !path.startsWith(prefix)) return false;
  const rest = path.slice(prefix.length);
  const album = ALBUM.exec(rest);
  if (album) return !NOT_AN_AUTHOR.has(album[1]);
  return OTHERS.some((re) => re.test(rest));
}

/** The file in the bucket: at the root for the family of today, under families/{fid}/ for another. */
export function bucketPath(familyId: string, path: string): string {
  return familyId === ROOT_FAMILY ? path : inFamily(familyId, path);
}

/** True when [uid] follows the trip [tripId] of [familyId] as a guest. */
export async function isGuestOfTrip(db: Firestore, familyId: string, tripId: string, uid: string): Promise<boolean> {
  const trip = await db.doc(bucketPath(familyId, `trips/${tripId}`)).get();
  const guests = trip.get('guestUids');
  return trip.exists && Array.isArray(guests) && guests.includes(uid);
}

export type LinkMaker = (bucketPath: string) => Promise<string | null>;

/** The default: the link of the file with its token, as the app's own getDownloadUrl; null when missing. */
export const downloadLink: LinkMaker = async (path) => {
  try {
    return await getDownloadURL(adminStorage().bucket().file(path));
  } catch {
    return null;
  }
};

export class GuestMediaRefused extends Error {}

/**
 * The links of [paths] for the guest [uid]: { path: link } for each file of the trip a guest may
 * see and that exists. Refused when the call is malformed or [uid] does not follow the trip.
 */
export async function guestTripLinks(
  input: { familyId?: unknown; tripId?: unknown; paths?: unknown },
  uid: string | null | undefined,
  db: Firestore = adminFirestore(),
  link: LinkMaker = downloadLink,
): Promise<Record<string, string>> {
  const { familyId, tripId, paths } = input ?? {};
  if (!uid || !isId(familyId) || !isId(tripId) || !Array.isArray(paths) || paths.length > MAX_GUEST_PATHS) {
    throw new GuestMediaRefused('invalid');
  }
  if (!(await isGuestOfTrip(db, familyId, tripId, uid))) throw new GuestMediaRefused('not a guest');
  const wanted = [...new Set(paths.filter((p): p is string => typeof p === 'string' && isGuestMedia(tripId, p)))];
  const links: Record<string, string> = {};
  await Promise.all(wanted.map(async (p) => {
    const url = await link(bucketPath(familyId, p));
    if (url) links[p] = url;
  }));
  return links;
}

/** A participant of a trip as its guests see them: no address, phone or birth date. */
export interface GuestTripPerson { id: string; firstName: string; nickname: string | null; colorIndex: number | null; profile: string; householdId: string }

/**
 * The participants of the trip [tripId] of [familyId] (and its creator), for the guest [uid]: their
 * first name, surnom and color, so the guest's screen of the trip names them as the family's does.
 * Refused when the call is malformed or [uid] does not follow the trip.
 */
export async function guestTripPeople(
  input: { familyId?: unknown; tripId?: unknown },
  uid: string | null | undefined,
  db: Firestore = adminFirestore(),
): Promise<GuestTripPerson[]> {
  const { familyId, tripId } = input ?? {};
  if (!uid || !isId(familyId) || !isId(tripId)) throw new GuestMediaRefused('invalid');
  const trip = await db.doc(bucketPath(familyId, `trips/${tripId}`)).get();
  const guests = trip.get('guestUids');
  if (!trip.exists || !Array.isArray(guests) || !guests.includes(uid)) throw new GuestMediaRefused('not a guest');
  const participants = trip.get('participantIds');
  const ids = [...new Set([...(Array.isArray(participants) ? participants : []), trip.get('creatorId')])]
    .filter((id): id is string => isId(id))
    .slice(0, 30);
  if (ids.length === 0) return [];
  const docs = await db.getAll(...ids.map((id) => db.doc(bucketPath(familyId, `members/${id}`))));
  return docs.filter((d) => d.exists).map((d) => ({
    id: d.id,
    firstName: String(d.get('firstName') ?? ''),
    nickname: typeof d.get('nickname') === 'string' ? d.get('nickname') : null,
    colorIndex: typeof d.get('colorIndex') === 'number' ? d.get('colorIndex') : null,
    profile: String(d.get('profile') ?? 'adult'),
    householdId: String(d.get('householdId') ?? ''),
  }));
}
