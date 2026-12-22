// Rules of the accounts of a trip or an event (récit 16 bis), read only since they left the app (VOY-3,
// 21/12/2026). Fictional family: admin1 (admin principal), adult1, adult2, admin2 in h1, adult3 in h2,
// kid1 (child with the app, parent adult1). The trip t1 is created by adult1; adult1, adult3 and kid1
// take part, adult2 only follows it.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, serverTimestamp, setDoc, Timestamp, updateDoc } from 'firebase/firestore';
import { ADULT, NEIGHBOUR, OTHER_ADULT, adultDoc, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

const KID = { memberId: 'kid1', email: 'kid1@example.com', uid: 'uid-kid1' };
const TRIP_BOOK = 'expenseBooks/trip_t1';
const EVENT_BOOK = 'expenseBooks/event_e1';
const OLD = Timestamp.fromMillis(0);

const bookOf = (containerType, containerId, creatorId) => ({
  containerType, containerId, creatorId, shares: { h1: 2.5, h2: 1 }, closed: false, createdAt: OLD, updatedAt: OLD,
});
const expense = (authorId, householdId) => ({
  title: 'Courses', amountCents: 6000, date: '2027-07-12', payerId: authorId, payerHouseholdId: householdId,
  category: 'groceries', mode: 'shares', householdIds: ['h1', 'h2'], amounts: {}, currency: 'EUR',
  originalCents: 6000, rate: 1, authorId, authorName: authorId, createdAt: OLD, updatedAt: OLD,
});
const settlement = {
  fromHouseholdId: 'h2', toHouseholdId: 'h1', amountCents: 2000, confirmedBy: 'adult1', confirmedByName: 'adult1', createdAt: OLD,
};

/** Every document under a book. */
const under = (book) => [book, `${book}/expenses/x1`, `${book}/expenses/x1/history/l1`, `${book}/settlements/s1`];

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `memberEmails/${KID.email}`), { memberId: KID.memberId });
    await setDoc(doc(db, `members/${KID.memberId}`), adultDoc(KID, { profile: 'childWithApp', parentIds: ['adult1'] }));
    await setDoc(doc(db, 'trips/t1'), {
      title: 'Corse', startDate: '2027-07-10', endDate: '2027-07-20',
      participantIds: ['adult1', 'adult3', 'kid1'], readerIds: ['adult1', 'adult2', 'adult3', 'kid1'],
      creatorId: 'adult1', creatorName: 'adult1', createdAt: OLD, updatedAt: OLD,
    });
    // PRODUIT-57: the event e1 is written by adult2; adult3 and kid1 come, adult1 only answered « Peut-être ».
    await setDoc(doc(db, 'events/e1'), { title: 'Week-end au lac', date: '2027-05-08', authorId: 'adult2', authorName: 'adult2' });
    for (const [id, status] of [['adult3', 'yes'], ['kid1', 'yes'], ['adult1', 'maybe']]) {
      await setDoc(doc(db, `events/e1/rsvps/${id}`), { status, answeredBy: id, updatedAt: OLD });
    }
    for (const [path, data] of [[TRIP_BOOK, bookOf('trip', 't1', 'adult1')], [EVENT_BOOK, bookOf('event', 'e1', 'adult2')]]) {
      await setDoc(doc(db, path), data);
      await setDoc(doc(db, `${path}/expenses/x1`), expense('adult3', 'h2'));
      await setDoc(doc(db, `${path}/expenses/x1/history/l1`), { action: 'created', byId: 'adult3', byName: 'adult3', title: 'Courses', amountCents: 6000, changed: [], at: OLD });
      await setDoc(doc(db, `${path}/settlements/s1`), settlement);
    }
  });
});

describe('the accounts already written are still read', () => {
  test('of a trip: by its adult participants only', async () => {
    for (const path of under(TRIP_BOOK)) {
      await assertSucceeds(getDoc(doc(as(env, ADULT), path)));
      await assertSucceeds(getDoc(doc(as(env, NEIGHBOUR), path)));
      await assertFails(getDoc(doc(as(env, OTHER_ADULT), path)));
      await assertFails(getDoc(doc(as(env, KID), path)));
    }
  });

  test('of an event: by the adults who come and its author, never « Peut-être » nor a child', async () => {
    for (const path of under(EVENT_BOOK)) {
      await assertSucceeds(getDoc(doc(as(env, NEIGHBOUR), path)));
      await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), path)));
      await assertFails(getDoc(doc(as(env, ADULT), path)));
      await assertFails(getDoc(doc(as(env, KID), path)));
    }
  });

  test('who changes « Je viens » for « Non » loses them at once', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), 'events/e1/rsvps/adult3'), { status: 'no' });
    });
    for (const path of under(EVENT_BOOK)) await assertFails(getDoc(doc(as(env, NEIGHBOUR), path)));
  });

  test('a missing book reads as missing', async () => {
    await assertSucceeds(getDoc(doc(as(env, NEIGHBOUR), 'expenseBooks/trip_none')));
  });
});

describe('nobody writes the accounts any more', () => {
  test('the creator of the trip neither changes, closes nor deletes anything', async () => {
    const db = as(env, ADULT);
    await assertFails(updateDoc(doc(db, TRIP_BOOK), { closed: true, updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(db, TRIP_BOOK), { shares: { h1: 1, h2: 1 }, updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(db, `${TRIP_BOOK}/expenses/x1`), { title: 'Resto', updatedAt: serverTimestamp() }));
    for (const path of under(TRIP_BOOK)) await assertFails(deleteDoc(doc(db, path)));
  });

  test('no book, expense, history line nor reimbursement is added, valid as it was', async () => {
    const db = as(env, ADULT);
    await assertFails(setDoc(doc(db, `${TRIP_BOOK}/expenses/x2`), { ...expense('adult1', 'h1'), createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
    await assertFails(setDoc(doc(db, `${TRIP_BOOK}/expenses/x1/history/l2`), { action: 'edited' }));
    await assertFails(setDoc(doc(db, `${TRIP_BOOK}/settlements/s2`), { ...settlement, createdAt: serverTimestamp() }));
    await env.withSecurityRulesDisabled(async (ctx) => { await deleteDoc(doc(ctx.firestore(), TRIP_BOOK)); });
    await assertFails(setDoc(doc(db, TRIP_BOOK), { ...bookOf('trip', 't1', 'adult1'), createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
  });
});
