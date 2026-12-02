// Rules of the photo of a trip: only the one added by hand (récit 124 b, demande du 29/11 soir);
// the photos once chosen with « Autre photo » are only read and removed; récit 140, the photo chosen for a step. Fictional family: adult1 creates the trip, adult3
// takes part, adult2 only follows it.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, serverTimestamp, setDoc, Timestamp } from 'firebase/firestore';
import { ADMIN, ADULT, NEIGHBOUR, OTHER_ADULT, SECOND_ADMIN, STRANGER, adultDoc, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'trips/t1'), {
      title: 'Corse',
      startDate: '2027-07-10',
      endDate: '2027-07-20',
      participantIds: [ADULT.memberId, NEIGHBOUR.memberId],
      readerIds: ['admin1', 'adult1', 'adult2', 'adult3'],
      creatorId: ADULT.memberId,
      creatorName: ADULT.memberId,
      createdAt: Timestamp.fromMillis(0),
      updatedAt: Timestamp.fromMillis(0),
    });
    await setDoc(doc(db, 'trips/t1/steps/s1'), { type: 'lodging', place: 'Ajaccio', departDate: '2027-07-10' });
  });
});

/** A valid chosen photo, signed by [who]. */
function cover(who, overrides = {}) {
  return {
    url: 'https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Port.jpg/960px-Port.jpg',
    credit: 'Camille, CC BY-SA 4.0, Wikimedia Commons',
    byId: who.memberId,
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

async function storedCover() {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'trips/t1/covers/s1'), { ...cover(ADULT), updatedAt: Timestamp.fromMillis(0) });
  });
}

describe('the photos once chosen with « Autre photo » (removed on 29/11)', () => {
  test('no photo of Wikimedia Commons is written any more, under a destination nor « _trip »', async () => {
    await assertFails(setDoc(doc(as(env, ADULT), 'trips/t1/covers/s1'), cover(ADULT)));
    await assertFails(setDoc(doc(as(env, NEIGHBOUR), 'trips/t1/covers/_trip'), cover(NEIGHBOUR)));
    await assertFails(setDoc(doc(as(env, ADMIN), 'trips/t1/covers/s1'), cover(ADMIN)));
  });

  test('an old one is still read by the followers and removed by a participant or the admin principal', async () => {
    await storedCover();
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), 'trips/t1/covers/s1')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'trips/t1/covers/s1')));
    await assertFails(deleteDoc(doc(as(env, OTHER_ADULT), 'trips/t1/covers/s1')));
    await assertSucceeds(deleteDoc(doc(as(env, NEIGHBOUR), 'trips/t1/covers/s1')));
    await storedCover();
    await assertSucceeds(deleteDoc(doc(as(env, ADMIN), 'trips/t1/covers/s1')));
  });
});

/** A photo of their own, sent by [who] to their folder of Storage. */
function ownCover(who, overrides = {}) {
  return {
    photo: `trips/t1/cover/${who.memberId}/p1`,
    credit: `Photo de ${who.memberId}`,
    byId: who.memberId,
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

describe('a photo of their own for the cover (récit 124 b)', () => {
  test('the creator of the trip and the admin principal send one, the followers read it', async () => {
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'trips/t1/covers/_own'), ownCover(ADULT)));
    await assertSucceeds(setDoc(doc(as(env, ADMIN), 'trips/t1/covers/_own'), ownCover(ADMIN)));
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), 'trips/t1/covers/_own')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'trips/t1/covers/_own')));
  });

  test('a chef de famille sends one only when they take part in the trip; another participant never', async () => {
    await assertFails(setDoc(doc(as(env, NEIGHBOUR), 'trips/t1/covers/_own'), ownCover(NEIGHBOUR)));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'trips/t1/covers/_own'), ownCover(OTHER_ADULT)));
    await assertFails(setDoc(doc(as(env, SECOND_ADMIN), 'trips/t1/covers/_own'), ownCover(SECOND_ADMIN)));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `members/${NEIGHBOUR.memberId}`), adultDoc(NEIGHBOUR, { householdId: 'h2', isAdmin: true }));
    });
    await assertSucceeds(setDoc(doc(as(env, NEIGHBOUR), 'trips/t1/covers/_own'), ownCover(NEIGHBOUR)));
  });

  test('only a photo of their own folder of this trip, credited with their first name', async () => {
    const db = as(env, ADULT);
    await assertFails(setDoc(doc(db, 'trips/t1/covers/_own'), ownCover(ADULT, { photo: 'trips/t1/cover/adult3/p1' })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/_own'), ownCover(ADULT, { photo: 'trips/t2/cover/adult1/p1' })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/_own'), ownCover(ADULT, { photo: 'trips/t1/cover/adult1/p.1' })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/_own'), ownCover(ADULT, { credit: 'Photo de quelqu’un' })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/_own'), ownCover(ADULT, { byId: NEIGHBOUR.memberId })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/_own'), ownCover(ADULT, { url: 'https://upload.wikimedia.org/a.jpg' })));
    // « Autre photo » never goes under « _own », nor a photo of their own under a destination.
    await assertFails(setDoc(doc(as(env, NEIGHBOUR), 'trips/t1/covers/_own'), cover(NEIGHBOUR)));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/s1'), ownCover(ADULT)));
  });

  test('those who may send one remove it, never another participant', async () => {
    await setDoc(doc(as(env, ADULT), 'trips/t1/covers/_own'), ownCover(ADULT));
    await assertFails(deleteDoc(doc(as(env, NEIGHBOUR), 'trips/t1/covers/_own')));
    await assertFails(deleteDoc(doc(as(env, OTHER_ADULT), 'trips/t1/covers/_own')));
    await assertSucceeds(deleteDoc(doc(as(env, ADMIN), 'trips/t1/covers/_own')));
    await setDoc(doc(as(env, ADULT), 'trips/t1/covers/_own'), ownCover(ADULT));
    await assertSucceeds(deleteDoc(doc(as(env, ADULT), 'trips/t1/covers/_own')));
  });
});

/** A photo chosen by [who] for the step s1 (récit 140). */
function stepCover(who, overrides = {}) {
  return {
    photo: `trips/t1/stepcover/s1/${who.memberId}/p1`,
    credit: `Photo de ${who.memberId}`,
    byId: who.memberId,
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

describe('the photo chosen for a step (récit 140)', () => {
  test('a participant puts a photo they sent, or one of the album of the trip; the followers read it', async () => {
    await assertSucceeds(setDoc(doc(as(env, NEIGHBOUR), 'trips/t1/covers/s1'), stepCover(NEIGHBOUR)));
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'trips/t1/covers/s1'), stepCover(ADULT, { photo: 'trips/t1/adult3/7' })));
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), 'trips/t1/covers/s1')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'trips/t1/covers/s1')));
  });

  test('never a follower who does not go, nor a step that does not exist', async () => {
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'trips/t1/covers/s1'), stepCover(OTHER_ADULT)));
    await assertFails(setDoc(doc(as(env, ADMIN), 'trips/t1/covers/s1'), stepCover(ADMIN)));
    await assertFails(setDoc(doc(as(env, ADULT), 'trips/t1/covers/s9'), stepCover(ADULT, { photo: 'trips/t1/stepcover/s9/adult1/p1' })));
  });

  test('only a photo of their own folder of this step, or of the album of this trip, credited with their first name', async () => {
    const db = as(env, ADULT);
    await assertFails(setDoc(doc(db, 'trips/t1/covers/s1'), stepCover(ADULT, { photo: 'trips/t1/stepcover/s1/adult3/p1' })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/s1'), stepCover(ADULT, { photo: 'trips/t1/stepcover/s2/adult1/p1' })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/s1'), stepCover(ADULT, { photo: 'trips/t2/adult3/7' })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/s1'), stepCover(ADULT, { photo: 'trips/t1/adult3/31' })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/s1'), stepCover(ADULT, { photo: 'trips/t1/cover/adult1/p1' })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/s1'), stepCover(ADULT, { credit: 'Photo de quelqu’un' })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/s1'), stepCover(ADULT, { byId: NEIGHBOUR.memberId })));
    await assertFails(setDoc(doc(db, 'trips/t1/covers/s1'), stepCover(ADULT, { url: 'https://upload.wikimedia.org/a.jpg' })));
    // A photo of a step never goes under « _own ».
    await assertFails(setDoc(doc(db, 'trips/t1/covers/_own'), stepCover(ADULT)));
  });

  test('« Remettre la photo automatique »: any participant takes it back, never a follower', async () => {
    await setDoc(doc(as(env, ADULT), 'trips/t1/covers/s1'), stepCover(ADULT));
    await assertFails(deleteDoc(doc(as(env, OTHER_ADULT), 'trips/t1/covers/s1')));
    await assertSucceeds(deleteDoc(doc(as(env, NEIGHBOUR), 'trips/t1/covers/s1')));
  });
});
