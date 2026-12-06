// Les défis du mois (PRD, récit 35 ter): defiList (the admin principal's list), defis (server only)
// and the chip « 🏆 Défi » of a gazette publication. Fictional family from helpers.mjs.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, deleteField, doc, getDoc, serverTimestamp, setDoc, updateDoc } from 'firebase/firestore';
import { ADMIN, ADULT, SECOND_ADMIN, STRANGER, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

/** A valid défi of the list. */
function item(overrides = {}) {
  return {
    title: 'Le mois des crêpes', sentence: 'Montrez vos crêpes.', emoji: '🥞', color: 'rust',
    button: 'Partager mes crêpes', participation: 'photoOrWord', rank: 3, proposedMonth: null,
    createdAt: serverTimestamp(), ...overrides,
  };
}

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'defiList/done'), { ...item({ createdAt: null }), proposedMonth: '2026-12' });
    await setDoc(doc(db, 'defis/2026-12'), { title: 'Noël', participantIds: [], posts: 0 });
    await setDoc(doc(db, 'defis/2026-12/posts/p1'), { authorId: ADULT.memberId });
  });
});

describe('the list of the défis', () => {
  test('the admin principal creates, changes, orders and removes; the family reads', async () => {
    const db = as(env, ADMIN);
    await assertSucceeds(setDoc(doc(db, 'defiList/d1'), item()));
    await assertSucceeds(updateDoc(doc(db, 'defiList/d1'), { title: 'Autre titre', rank: 0, updatedAt: serverTimestamp() }));
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'defiList/d1')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'defiList/d1')));
    await assertSucceeds(deleteDoc(doc(db, 'defiList/d1')));
  });

  test('nobody else writes it, not even a chef de famille', async () => {
    for (const who of [ADULT, SECOND_ADMIN]) {
      await assertFails(setDoc(doc(as(env, who), 'defiList/d2'), item()));
      await assertFails(updateDoc(doc(as(env, who), 'defiList/done'), { rank: 0 }));
      await assertFails(deleteDoc(doc(as(env, who), 'defiList/done')));
    }
  });

  test('a défi is checked: title of 60, a known tint, a known way to take part, no month at creation', async () => {
    const db = as(env, ADMIN);
    await assertFails(setDoc(doc(db, 'defiList/d1'), item({ title: 'x'.repeat(61) })));
    await assertFails(setDoc(doc(db, 'defiList/d1'), item({ title: '  ' })));
    await assertFails(setDoc(doc(db, 'defiList/d1'), item({ color: 'pink' })));
    await assertFails(setDoc(doc(db, 'defiList/d1'), item({ participation: 'video' })));
    await assertFails(setDoc(doc(db, 'defiList/d1'), item({ proposedMonth: '2027-01' })));
    await assertFails(setDoc(doc(db, 'defiList/d1'), item({ score: 3 })));
  });

  test('the admin puts a défi already proposed back, but never sets its month', async () => {
    const db = as(env, ADMIN);
    await assertFails(updateDoc(doc(db, 'defiList/done'), { proposedMonth: '2027-01' }));
    await assertSucceeds(updateDoc(doc(db, 'defiList/done'), { proposedMonth: null, rank: 20 }));
  });
});

describe('the défi of the month', () => {
  test('the family reads it, nobody writes it, the marks stay closed', async () => {
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'defis/2026-12')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'defis/2026-12')));
    await assertFails(updateDoc(doc(as(env, ADMIN), 'defis/2026-12'), { posts: 9 }));
    await assertFails(getDoc(doc(as(env, ADULT), 'defis/2026-12/posts/p1')));
  });

  test('a gazette publication carries the month of its défi; its author can tick or untick it afterwards', async () => {
    const db = as(env, ADULT);
    const post = (defi) => ({
      authorId: ADULT.memberId, authorName: ADULT.memberId, text: 'Notre sapin', photoIds: [], mentionIds: [],
      createdAt: serverTimestamp(), ...(defi === undefined ? {} : { defi }),
    });
    await assertFails(setDoc(doc(db, 'gazettePosts/p0'), post('décembre')));
    await assertFails(setDoc(doc(db, 'gazettePosts/p0'), post(true)));
    await assertSucceeds(setDoc(doc(db, 'gazettePosts/p1'), post('2026-12')));
    await assertFails(updateDoc(doc(db, 'gazettePosts/p1'), { defi: 'décembre', editedAt: serverTimestamp() }));
    await assertSucceeds(updateDoc(doc(db, 'gazettePosts/p1'), { defi: deleteField(), editedAt: serverTimestamp() }));
    await assertSucceeds(setDoc(doc(db, 'gazettePosts/p2'), post(undefined)));
    await assertSucceeds(updateDoc(doc(db, 'gazettePosts/p2'), { defi: '2026-12', editedAt: serverTimestamp() }));
    // Only its author.
    await assertFails(updateDoc(doc(as(env, ADMIN), 'gazettePosts/p2'), { defi: deleteField(), editedAt: serverTimestamp() }));
  });
});
