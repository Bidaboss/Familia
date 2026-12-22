// Le foyer de test : households/{householdId}.isTest == true, written by the admin principal only.
// A member is « de test » when their foyer is. One source of truth: the flag is never copied on
// members/{id}. Other modules use these helpers to keep test profiles away from the real family:
// deliver() (prefs.ts) never sends them anything, and whatever counts or celebrates « tout le
// monde » reads realMembers. loadMembers (store.ts) still knows them, to name who acts.

import type { Firestore, QueryDocumentSnapshot } from 'firebase-admin/firestore';

/** What is known of a member's foyer: test, real, or none (member or foyer missing). */
export type HouseholdKind = 'test' | 'real' | 'none';

export async function householdKindOf(db: Firestore, memberId: string): Promise<HouseholdKind> {
  const member = await db.doc(`members/${memberId}`).get();
  const householdId = member.exists ? (member.get('householdId') as string | null | undefined) : null;
  if (!householdId) return 'none';
  const household = await db.doc(`households/${householdId}`).get();
  if (!household.exists) return 'none';
  return household.get('isTest') === true ? 'test' : 'real';
}

/** True only for a member of a foyer marked isTest; a missing member or foyer counts as real. */
export async function isTestMember(db: Firestore, memberId: string): Promise<boolean> {
  return (await householdKindOf(db, memberId)) === 'test';
}

/** The foyers de test of the family being served: one query, of no document or one. */
async function testHouseholdIds(db: Firestore): Promise<string[]> {
  return (await db.collection('households').where('isTest', '==', true).select().get()).docs.map((h) => h.id);
}

/**
 * The members of the family, those of the foyer de test left out: for whatever counts, waits for or
 * celebrates everyone. One query more than members/, whatever the number of members.
 */
export async function realMembers(db: Firestore): Promise<QueryDocumentSnapshot[]> {
  const [members, test] = await Promise.all([db.collection('members').get(), testHouseholdIds(db)]);
  return members.docs.filter((m) => !test.includes(m.get('householdId')));
}

/** [memberIds] without those of the foyer de test. One query when there is none, two otherwise. */
export async function withoutTestMembers(db: Firestore, memberIds: string[]): Promise<string[]> {
  if (memberIds.length === 0) return memberIds;
  const test = await testHouseholdIds(db);
  if (test.length === 0) return memberIds;
  const hidden = await db.collection('members').where('householdId', 'in', test).select().get();
  const ids = new Set(hidden.docs.map((m) => m.id));
  return memberIds.filter((id) => !ids.has(id));
}
