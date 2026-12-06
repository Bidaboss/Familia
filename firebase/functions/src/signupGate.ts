// « Verrouiller les inscriptions » (audit du 03/12/2026, AUDIT-7): only an address already in the
// family list may create a Firebase account. The security rules already refuse every read to an
// outsider; this stops the account itself from being created, so the list of users stays the
// family. Wired in index.ts as the blocking function beforeUserCreated (needs the project upgraded
// to « Firebase Authentication avec Identity Platform »).
//
// An invited member is never blocked: the admin principal writes memberEmails/{email} in the same
// batch as the member (firestore.rules, récit 114), and first-admin.mjs does the same for the first
// admin, so the entry is there before the first sign-in. Existing accounts are not concerned: the
// function runs only when an account is created.

import type { Firestore } from 'firebase-admin/firestore';

/** The text the app looks for in the refusal, to show « pas dans la famille » (FirebaseAuthRepository). */
export const NOT_IN_FAMILY = 'FAMILIA_NOT_IN_FAMILY';

/** Emails are stored lower-case (firestore.rules, myEmail()); Google may return any casing. */
export function familyKey(email: string | null | undefined): string | null {
  const key = (email ?? '').trim().toLowerCase();
  // A document id can hold neither « / » nor be « . » or « .. »: such an address is never in the list.
  if (key === '' || key.includes('/') || key === '.' || key === '..') return null;
  return key;
}

/**
 * True when the account may be created: a verified address present in memberEmails, or invited
 * to another family only (familyAccess/{email}, plusieurs familles, récit 145). At most two reads
 * of one document, well inside the 7 seconds Google gives a blocking function.
 */
export async function mayCreateAccount(
  db: Firestore,
  email: string | null | undefined,
  emailVerified: boolean | null | undefined,
): Promise<boolean> {
  const key = familyKey(email);
  if (key === null || emailVerified !== true) return false;
  if ((await db.collection('memberEmails').doc(key).get()).exists) return true;
  const access = await db.collection('familyAccess').doc(key).get();
  const families = access.get('families');
  return Array.isArray(families) && families.length > 0;
}
