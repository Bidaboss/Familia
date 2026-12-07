// Une personne, une fiche (récit 145): a member of several families has the same id in each, and
// the same card. When the first name, birth date, phone, nickname or photo changes in one family,
// the others get it too. Role, household, parents and color stay each family's own.
//
// The copy is written only where it differs, so the twin trigger of the other family finds nothing
// to do and the copies stop there. A member removed from one family is never removed elsewhere.
//
// Known limit: the same card changed in two families at nearly the same moment makes copies that
// cross; the last one to land wins everywhere, and a family may show the value in between for a
// moment. Acceptable: only the admin edits a card, and a member edits only their own phone/surnom.

import { FieldValue, getFirestore as adminFirestore, type Firestore } from 'firebase-admin/firestore';
import { otherFamilies, ROOT_FAMILY } from './familyScope';

/** The fields of the card shared by all the families of a person. */
export const CARD_FIELDS = ['firstName', 'birthDate', 'phone', 'nickname'] as const;

type Data = Record<string, unknown>;

/** The folder of [fid]: « » for the family of today, « families/f2/ » for another. */
export function folderOf(fid: string): string {
  return fid === ROOT_FAMILY ? '' : `families/${fid}/`;
}

/**
 * What to write on [there] (a copy of the card in another family) so it shows [source]: null when
 * nothing differs. A phone only goes to an adult (rules); a field left out of the source is removed.
 */
export function cardChanges(source: Data, there: Data): Data | null {
  const changes: Data = {};
  for (const field of CARD_FIELDS) {
    if (field === 'phone' && there.profile !== 'adult') continue;
    const wanted = source[field] ?? null;
    const now = there[field] ?? null;
    if (wanted === now) continue;
    changes[field] = wanted === null && field !== 'firstName' && field !== 'birthDate' ? FieldValue.delete() : wanted;
  }
  return Object.keys(changes).length > 0 ? changes : null;
}

/** Every family, the family of today first. */
async function allFamilies(db: Firestore): Promise<string[]> {
  return [ROOT_FAMILY, ...(await otherFamilies(db))];
}

/** Copies the card [after] of [memberId] in [from] to the other families where the same person is. */
export async function syncCard(from: string, memberId: string, after: Data, db: Firestore = adminFirestore()): Promise<number> {
  let written = 0;
  for (const fid of await allFamilies(db)) {
    if (fid === from) continue;
    const ref = db.doc(`${folderOf(fid)}members/${memberId}`);
    const there = await ref.get();
    if (!there.exists) continue;
    const changes = cardChanges(after, there.data() as Data);
    if (!changes) continue;
    await ref.update(changes);
    written++;
  }
  return written;
}

/**
 * Copies the photo of [memberId] in [from] ([jpeg], null when removed) to the other families where
 * the same person is. A photo removed with its member (the member is gone from [from]) stays elsewhere.
 */
export async function syncPhoto(from: string, memberId: string, jpeg: Buffer | Uint8Array | null, db: Firestore = adminFirestore()): Promise<number> {
  if (jpeg === null && !(await db.doc(`${folderOf(from)}members/${memberId}`).get()).exists) return 0;
  let written = 0;
  for (const fid of await allFamilies(db)) {
    if (fid === from) continue;
    if (!(await db.doc(`${folderOf(fid)}members/${memberId}`).get()).exists) continue;
    const ref = db.doc(`${folderOf(fid)}memberPhotos/${memberId}`);
    const there = await ref.get();
    const current = there.exists ? (there.get('jpeg') as { toBase64?: () => string } | Buffer | undefined) : undefined;
    if (jpeg === null) {
      if (!there.exists) continue;
      await ref.delete();
    } else {
      if (current && sameBytes(current, jpeg)) continue;
      await ref.set({ jpeg, updatedAt: FieldValue.serverTimestamp() });
    }
    written++;
  }
  return written;
}

function sameBytes(a: unknown, b: Buffer | Uint8Array): boolean {
  const left = Buffer.isBuffer(a) ? a : a instanceof Uint8Array ? Buffer.from(a) : null;
  return left !== null && left.equals(Buffer.from(b));
}
