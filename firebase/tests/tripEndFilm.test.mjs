// Le film du voyage (récit 142, fin de voyage): trips/{tripId}/tripFilm/voyage, published once by
// the creator of the trip alone from the day after its end. Fictional family: adult1 created the trip and
// takes part with adult3; admin1 (admin principal) and adult2 follow it; the neighbour of nothing
// else. Dates of the trip are relative to today so that the end can be past or to come.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, serverTimestamp, setDoc, Timestamp, updateDoc } from 'firebase/firestore';
import { ADMIN, ADULT, NEIGHBOUR, OTHER_ADULT, STRANGER, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

function day(offset) {
  return new Date(Date.now() + offset * 86400000).toISOString().slice(0, 10);
}

async function trip(endOffset) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'trips/t1'), {
      title: 'Clairval',
      startDate: day(endOffset - 5),
      endDate: day(endOffset),
      participantIds: ['adult1', 'adult3'],
      readerIds: ['admin1', 'adult1', 'adult2', 'adult3'],
      creatorId: 'adult1',
      creatorName: 'adult1',
      createdAt: Timestamp.fromMillis(0),
      updatedAt: Timestamp.fromMillis(0),
    });
  });
}

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await trip(-3);
});

function film(author, overrides = {}) {
  return { authorId: author.memberId, authorName: author.memberId, seconds: 100, storyCount: 5, createdAt: serverTimestamp(), ...overrides };
}

const path = 'trips/t1/tripFilm/voyage';

describe('the film of the trip', () => {
  test('the creator publishes it once the trip is over; the followers read it', async () => {
    await assertSucceeds(setDoc(doc(as(env, ADULT), path), film(ADULT)));
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), path)));
    await assertSucceeds(getDoc(doc(as(env, NEIGHBOUR), path)));
    await assertFails(getDoc(doc(as(env, STRANGER), path)));
  });

  test('never by the admin principal either: only the creator can send its file', async () => {
    await assertFails(setDoc(doc(as(env, ADMIN), path), film(ADMIN)));
  });

  test('never by another participant or a follower, never in someone else\'s name', async () => {
    await assertFails(setDoc(doc(as(env, NEIGHBOUR), path), film(NEIGHBOUR)));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), path), film(OTHER_ADULT)));
    await assertFails(setDoc(doc(as(env, ADULT), path), film(NEIGHBOUR)));
    await assertFails(setDoc(doc(as(env, ADULT), path), film(ADULT, { authorName: 'quelqu\'un' })));
  });

  test('never before the day after the end', async () => {
    await trip(0);
    await assertFails(setDoc(doc(as(env, ADULT), path), film(ADULT)));
    await trip(3);
    await assertFails(setDoc(doc(as(env, ADULT), path), film(ADULT)));
  });

  test('one film, of the right shape', async () => {
    await assertFails(setDoc(doc(as(env, ADULT), 'trips/t1/tripFilm/autre'), film(ADULT)));
    await assertFails(setDoc(doc(as(env, ADULT), path), film(ADULT, { seconds: 121 })));
    await assertFails(setDoc(doc(as(env, ADULT), path), film(ADULT, { seconds: 0 })));
    await assertFails(setDoc(doc(as(env, ADULT), path), film(ADULT, { storyCount: 0 })));
    await assertFails(setDoc(doc(as(env, ADULT), path), film(ADULT, { storyCount: 101 })));
    await assertFails(setDoc(doc(as(env, ADULT), path), film(ADULT, { extra: true })));
    await assertFails(setDoc(doc(as(env, ADULT), path), film(ADULT, { createdAt: Timestamp.fromMillis(0) })));
  });

  test('never edited; removed by its author or who manages the trip', async () => {
    await assertSucceeds(setDoc(doc(as(env, ADULT), path), film(ADULT)));
    await assertFails(updateDoc(doc(as(env, ADULT), path), { seconds: 50 }));
    await assertFails(setDoc(doc(as(env, ADULT), path), film(ADULT)));
    await assertFails(deleteDoc(doc(as(env, NEIGHBOUR), path)));
    await assertSucceeds(deleteDoc(doc(as(env, ADMIN), path)));
  });
});
