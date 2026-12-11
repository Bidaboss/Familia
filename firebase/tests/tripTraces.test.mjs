// Tracer ma journée (récit 151): trips/{tripId}/traces/{day}_{memberId}, one document per person
// and day. Private: its author alone reads, writes and deletes it; nobody else, not even the admin
// principal or a member of another family.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { Timestamp, collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc } from 'firebase/firestore';
import { ADMIN, ADULT, OTHER_ADULT, NEIGHBOUR, STRANGER, adultDoc, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

const DAY = '2027-07-12';
const ONLY_F2 = { memberId: 'adult9', email: 'adult9@example.com', uid: 'uid-adult9' };

function trip(participants, overrides = {}) {
  return {
    title: 'Océan', startDate: '2027-07-10', endDate: '2027-07-20',
    participantIds: participants, readerIds: [...participants, 'admin1', 'adult3'],
    creatorId: participants[0], creatorName: participants[0],
    createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0), ...overrides,
  };
}

const trace = (memberId, overrides = {}) => ({
  memberId, day: DAY, points: '46.10000,-1.20000,552;46.10100,-1.20100,553',
  startedAt: Timestamp.fromMillis(0), updatedAt: serverTimestamp(), ...overrides,
});

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'trips/t1'), trip([ADULT.memberId, OTHER_ADULT.memberId], { guestUids: [ONLY_F2.uid] }));
    await setDoc(doc(db, `trips/t1/traces/${DAY}_${OTHER_ADULT.memberId}`), trace(OTHER_ADULT.memberId));
    await setDoc(doc(db, 'families/f2'), { name: 'Famille 2' });
    await setDoc(doc(db, `families/f2/memberEmails/${ONLY_F2.email}`), { memberId: ONLY_F2.memberId });
    await setDoc(doc(db, `families/f2/members/${ONLY_F2.memberId}`), adultDoc(ONLY_F2));
    await setDoc(doc(db, `families/f2/trips/t9`), trip([ONLY_F2.memberId]));
  });
});

describe('the trace of a day', () => {
  test('one who goes writes, updates, reads and deletes their own', async () => {
    const db = as(env, ADULT);
    const ref = doc(db, `trips/t1/traces/${DAY}_${ADULT.memberId}`);
    await assertSucceeds(setDoc(ref, trace(ADULT.memberId)));
    await assertSucceeds(setDoc(ref, trace(ADULT.memberId, { points: '46.1,-1.2,552' }), { merge: true }));
    await assertSucceeds(getDoc(ref));
    await assertSucceeds(deleteDoc(ref));
  });

  test('reading my trace of a day not yet traced is allowed (empty)', async () => {
    await assertSucceeds(getDoc(doc(as(env, ADULT), `trips/t1/traces/2027-07-13_${ADULT.memberId}`)));
  });

  test('nobody else reads, changes or deletes it: another traveller, the admin, a follower', async () => {
    const id = `trips/t1/traces/${DAY}_${OTHER_ADULT.memberId}`;
    for (const who of [ADULT, ADMIN, NEIGHBOUR]) {
      const db = as(env, who);
      await assertFails(getDoc(doc(db, id)));
      await assertFails(setDoc(doc(db, id), trace(OTHER_ADULT.memberId)));
      await assertFails(deleteDoc(doc(db, id)));
      await assertFails(getDocs(collection(db, 'trips/t1/traces')));
    }
  });

  test('never under the name of someone else, nor with a wrong day in its id', async () => {
    const db = as(env, ADULT);
    await assertFails(setDoc(doc(db, `trips/t1/traces/${DAY}_${OTHER_ADULT.memberId}`), trace(ADULT.memberId)));
    await assertFails(setDoc(doc(db, `trips/t1/traces/2027-07-13_${ADULT.memberId}`), trace(ADULT.memberId)));
  });

  test('only those who go trace, and the points stay within 60 000 signs', async () => {
    await assertFails(setDoc(doc(as(env, NEIGHBOUR), `trips/t1/traces/${DAY}_${NEIGHBOUR.memberId}`), trace(NEIGHBOUR.memberId)));
    await assertFails(setDoc(doc(as(env, ADULT), `trips/t1/traces/${DAY}_${ADULT.memberId}`), trace(ADULT.memberId, { points: 'x'.repeat(60001) })));
  });

  test('a stranger reads nothing', async () => {
    await assertFails(getDoc(doc(as(env, STRANGER), `trips/t1/traces/${DAY}_${OTHER_ADULT.memberId}`)));
  });
});

describe('two families (non-fuite)', () => {
  test('a follower of another family never reads a trace, and traces in their own family only', async () => {
    const db = as(env, ONLY_F2);
    await assertFails(getDoc(doc(db, `trips/t1/traces/${DAY}_${OTHER_ADULT.memberId}`)));
    await assertFails(setDoc(doc(db, `trips/t1/traces/${DAY}_${ONLY_F2.memberId}`), trace(ONLY_F2.memberId)));
    const own = doc(db, `families/f2/trips/t9/traces/${DAY}_${ONLY_F2.memberId}`);
    await assertSucceeds(setDoc(own, trace(ONLY_F2.memberId)));
    await assertSucceeds(getDoc(own));
  });

  test('a member of the first family never reads a trace of the second', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `families/f2/trips/t9/traces/${DAY}_${ONLY_F2.memberId}`), trace(ONLY_F2.memberId));
    });
    for (const who of [ADULT, ADMIN]) {
      await assertFails(getDoc(doc(as(env, who), `families/f2/trips/t9/traces/${DAY}_${ONLY_F2.memberId}`)));
    }
  });
});

const shared = (memberId, overrides = {}) => ({
  memberId, name: memberId, day: DAY, line: '46.10000,-1.20000;46.10100,-1.20100', km: 1.2,
  fromMinute: 552, toMinute: 1120, stops: [{ name: 'Le Phare', lat: 46.1, lng: -1.2 }], sharedAt: serverTimestamp(), ...overrides,
});

describe('a shared trace (écran F)', () => {
  test('its author shares and takes it back; the followers of the trip read it', async () => {
    const ref = `trips/t1/sharedTraces/${DAY}_${ADULT.memberId}`;
    await assertSucceeds(setDoc(doc(as(env, ADULT), ref), shared(ADULT.memberId)));
    for (const who of [OTHER_ADULT, NEIGHBOUR, ADMIN]) await assertSucceeds(getDoc(doc(as(env, who), ref)));
    await assertFails(deleteDoc(doc(as(env, OTHER_ADULT), ref)));
    await assertSucceeds(deleteDoc(doc(as(env, ADULT), ref)));
  });

  test('the admin principal may remove it; nobody shares in the name of someone else', async () => {
    const ref = `trips/t1/sharedTraces/${DAY}_${ADULT.memberId}`;
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), ref), shared(ADULT.memberId)));
    await assertFails(setDoc(doc(as(env, NEIGHBOUR), `trips/t1/sharedTraces/${DAY}_${NEIGHBOUR.memberId}`), shared(NEIGHBOUR.memberId)));
    await assertSucceeds(setDoc(doc(as(env, ADULT), ref), shared(ADULT.memberId)));
    await assertSucceeds(deleteDoc(doc(as(env, ADMIN), ref)));
  });

  test('its size is bounded: the line and 30 steps at most', async () => {
    const ref = doc(as(env, ADULT), `trips/t1/sharedTraces/${DAY}_${ADULT.memberId}`);
    await assertFails(setDoc(ref, shared(ADULT.memberId, { line: 'x'.repeat(30001) })));
    await assertFails(setDoc(ref, shared(ADULT.memberId, { stops: Array.from({ length: 31 }, () => ({ name: 'a', lat: 0, lng: 0 })) })));
  });

  test('no other field: the hour of each point cannot reach the followers (renfort C1)', async () => {
    const ref = doc(as(env, ADULT), `trips/t1/sharedTraces/${DAY}_${ADULT.memberId}`);
    await assertFails(setDoc(ref, shared(ADULT.memberId, { points: '45.1,1.2,540' })));
    await assertSucceeds(setDoc(ref, shared(ADULT.memberId)));
  });

  test('a follower of another family (guest) and a stranger never read it (non-fuite)', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `trips/t1/sharedTraces/${DAY}_${ADULT.memberId}`), shared(ADULT.memberId));
    });
    await assertFails(getDoc(doc(as(env, ONLY_F2), `trips/t1/sharedTraces/${DAY}_${ADULT.memberId}`)));
    await assertFails(getDoc(doc(as(env, STRANGER), `trips/t1/sharedTraces/${DAY}_${ADULT.memberId}`)));
  });
});
