// Vœux d'anniversaire rules (PRD, récit 36, avis EXPERT n° 11). Fictional family from helpers.mjs:
// adult1 is celebrated, adult2 and adult3 write to them.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { Timestamp, deleteDoc, doc, getDoc, serverTimestamp, setDoc, updateDoc } from 'firebase/firestore';
import { ADULT, NEIGHBOUR, OTHER_ADULT, SECOND_ADMIN, STRANGER, adultDoc, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

const YEAR = 2026;
const cardId = (by, forId = ADULT.memberId) => `${YEAR}-${forId}-${by.memberId}`;

function card(by, overrides = {}) {
  return {
    forMemberId: ADULT.memberId, authorId: by.memberId, authorName: by.memberId, text: 'Joyeux anniversaire !',
    year: YEAR, createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...overrides,
  };
}

/** The Bonne nouvelle that Familia publishes on the morning of the birthday. */
async function birthdayStarted(hoursAgo = 1) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), `goodNews/birthday-${YEAR}-${ADULT.memberId}`), {
      text: 'x', birthdayOf: ADULT.memberId, createdAt: Timestamp.fromMillis(Date.now() - hoursAgo * 3600 * 1000),
    });
  });
}

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
});

describe('birthday cards', () => {
  test('on the day, a member writes one card to the person, signed with their name', async () => {
    await birthdayStarted();
    const db = as(env, OTHER_ADULT);
    await assertSucceeds(setDoc(doc(db, `birthdayCards/${cardId(OTHER_ADULT)}`), card(OTHER_ADULT)));
    await assertSucceeds(getDoc(doc(as(env, NEIGHBOUR), `birthdayCards/${cardId(OTHER_ADULT)}`)));
    await assertFails(getDoc(doc(as(env, STRANGER), `birthdayCards/${cardId(OTHER_ADULT)}`)));
  });

  test('not before the day, not to oneself, not for someone else, not under another name', async () => {
    const db = as(env, OTHER_ADULT);
    await assertFails(setDoc(doc(db, `birthdayCards/${cardId(OTHER_ADULT)}`), card(OTHER_ADULT)));
    await birthdayStarted();
    await assertFails(setDoc(doc(as(env, ADULT), `birthdayCards/${cardId(ADULT)}`), card(ADULT)));
    await assertFails(setDoc(doc(db, `birthdayCards/${cardId(NEIGHBOUR)}`), card(NEIGHBOUR)));
    await assertFails(setDoc(doc(db, `birthdayCards/${cardId(OTHER_ADULT)}`), card(OTHER_ADULT, { authorName: 'Mamie' })));
    await assertFails(setDoc(doc(db, `birthdayCards/other-id`), card(OTHER_ADULT)));
  });

  test('the next day, no more card: the Bonne nouvelle is more than 24 h old', async () => {
    await birthdayStarted(25);
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), `birthdayCards/${cardId(OTHER_ADULT)}`), card(OTHER_ADULT)));
  });

  test('a short word only, and nothing else', async () => {
    await birthdayStarted();
    const db = as(env, OTHER_ADULT);
    const ref = doc(db, `birthdayCards/${cardId(OTHER_ADULT)}`);
    await assertFails(setDoc(ref, card(OTHER_ADULT, { text: 'a'.repeat(281) })));
    await assertFails(setDoc(ref, card(OTHER_ADULT, { count: 3 })));
  });

  test('the author changes or removes their card; nobody else does', async () => {
    await birthdayStarted();
    await assertSucceeds(setDoc(doc(as(env, OTHER_ADULT), `birthdayCards/${cardId(OTHER_ADULT)}`), card(OTHER_ADULT)));
    await assertFails(updateDoc(doc(as(env, ADULT), `birthdayCards/${cardId(OTHER_ADULT)}`), { text: 'Changé', updatedAt: serverTimestamp() }));
    await assertFails(deleteDoc(doc(as(env, ADULT), `birthdayCards/${cardId(OTHER_ADULT)}`)));
    const mine = doc(as(env, OTHER_ADULT), `birthdayCards/${cardId(OTHER_ADULT)}`);
    await assertFails(updateDoc(mine, { forMemberId: NEIGHBOUR.memberId, updatedAt: serverTimestamp() }));
    await assertSucceeds(updateDoc(mine, { text: 'Bon anniversaire !', updatedAt: serverTimestamp() }));
    await assertSucceeds(deleteDoc(mine));
  });

  test('a member can turn the wishes notifications off', async () => {
    const settings = doc(as(env, ADULT), `members/${ADULT.memberId}/settings/notifications`);
    await assertSucceeds(setDoc(settings, { birthdayWishes: false }));
  });

  test('nobody fakes the Bonne nouvelle of Familia', async () => {
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), `goodNews/birthday-${YEAR}-${ADULT.memberId}`), {
      text: 'x', photoIds: ['p1'], authorId: OTHER_ADULT.memberId, authorName: OTHER_ADULT.memberId, forMemberId: OTHER_ADULT.memberId,
      householdId: 'h1', mentionIds: [], reactions: {}, hiddenByIds: [], birthdayOf: ADULT.memberId,
      createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    }));
  });

  // Récit 149: one heart per card, put by the person or by who looks after a child (caresFor).
  async function written(forId, by) {
    await env.withSecurityRulesDisabled(async (ctx) => {
      if (forId === 'kid1') {
        await setDoc(doc(ctx.firestore(), 'members/kid1'), adultDoc({ memberId: 'kid1', email: 'kid1@example.com' }, { profile: 'childWithApp', parentIds: [ADULT.memberId] }));
      }
      await setDoc(doc(ctx.firestore(), `birthdayCards/${cardId(by, forId)}`), { ...card(by, { forMemberId: forId }), createdAt: Timestamp.now(), updatedAt: Timestamp.now() });
    });
    return cardId(by, forId);
  }

  test('the person puts and takes back a heart, signed by them; nobody else does', async () => {
    const id = await written(ADULT.memberId, OTHER_ADULT);
    await assertSucceeds(updateDoc(doc(as(env, ADULT), `birthdayCards/${id}`), { likedBy: ADULT.memberId }));
    await assertSucceeds(updateDoc(doc(as(env, ADULT), `birthdayCards/${id}`), { likedBy: null }));
    await assertFails(updateDoc(doc(as(env, ADULT), `birthdayCards/${id}`), { likedBy: OTHER_ADULT.memberId }));
    await assertFails(updateDoc(doc(as(env, ADULT), `birthdayCards/${id}`), { likedBy: ADULT.memberId, text: 'Changé' }));
    await assertFails(updateDoc(doc(as(env, ADULT), `birthdayCards/${id}`), { likedBy: ADULT.memberId, likeNoticed: true }));
    await assertFails(updateDoc(doc(as(env, OTHER_ADULT), `birthdayCards/${id}`), { likedBy: OTHER_ADULT.memberId }));
    await assertFails(updateDoc(doc(as(env, NEIGHBOUR), `birthdayCards/${id}`), { likedBy: NEIGHBOUR.memberId }));
  });

  test('on a child\'s card, its parent and the chef of its household put the heart, another adult does not', async () => {
    const id = await written('kid1', OTHER_ADULT);
    await assertSucceeds(updateDoc(doc(as(env, ADULT), `birthdayCards/${id}`), { likedBy: ADULT.memberId }));
    await assertSucceeds(updateDoc(doc(as(env, SECOND_ADMIN), `birthdayCards/${id}`), { likedBy: SECOND_ADMIN.memberId }));
    await assertFails(updateDoc(doc(as(env, NEIGHBOUR), `birthdayCards/${id}`), { likedBy: NEIGHBOUR.memberId }));
    await assertFails(updateDoc(doc(as(env, OTHER_ADULT), `birthdayCards/${id}`), { likedBy: OTHER_ADULT.memberId }));
  });
});
