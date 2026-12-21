// « L'histoire sans fin » (récits 158, 158 bis, 158 ter): a phone reads the story (number of
// sentences, last one without its author) and its own « mine », never the hidden sentences, ends or votes, and
// writes nothing: every action goes through the function « tale ». Fictional data only.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDoc, getDocs, setDoc, updateDoc } from 'firebase/firestore';
import { ADMIN, ADULT, OTHER_ADULT, STRANGER, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'tales/t1'), { status: 'open', count: 2, last: 'Le chat est revenu.', startedAt: new Date(0), revealAt: new Date(0) });
    await setDoc(doc(db, `tales/t1/mine/${ADULT.memberId}`), { started: true, lastAt: 1, skipped: false });
    await setDoc(doc(db, `tales/t1/mine/${OTHER_ADULT.memberId}`), { lastAt: 2 });
    await setDoc(doc(db, 'taleLines/t1'), { starterId: ADULT.memberId, lines: [{ text: 'Un matin.', authorId: ADULT.memberId }, { text: 'Le chat est revenu.', authorId: OTHER_ADULT.memberId }] });
    await setDoc(doc(db, 'tales/t0'), { status: 'revealed', count: 2, last: 'Fin.', lines: [] });
    await setDoc(doc(db, 'taleEnds/t1'), { ends: { [ADULT.memberId]: { text: 'Et ils rentrèrent.', key: 'k1' } }, votes: { [OTHER_ADULT.memberId]: 'k1' } });
  });
});

describe('the story', () => {
  test('every member reads it, a stranger does not', async () => {
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), 'tales/t1')));
    await assertSucceeds(getDocs(collection(as(env, ADULT), 'tales')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'tales/t1')));
    await assertFails(getDoc(doc(as(env, ADULT, { verified: false }), 'tales/t1')));
  });

  test('nobody writes it from a phone, not even the admin principal', async () => {
    for (const who of [ADULT, ADMIN]) {
      await assertFails(setDoc(doc(as(env, who), 'tales/t2'), { status: 'open', count: 1, last: 'Bonjour' }));
      await assertFails(updateDoc(doc(as(env, who), 'tales/t1'), { status: 'revealed' }));
      await assertFails(deleteDoc(doc(as(env, who), 'tales/t1')));
    }
  });
});

describe('the hidden sentences', () => {
  test('nobody reads nor writes them, not even who began the story or the admin principal', async () => {
    for (const who of [ADULT, OTHER_ADULT, ADMIN]) {
      await assertFails(getDoc(doc(as(env, who), 'taleLines/t1')));
      await assertFails(getDocs(collection(as(env, who), 'taleLines')));
      await assertFails(setDoc(doc(as(env, who), 'taleLines/t1'), { lines: [] }));
    }
  });
});

describe('the ends and the votes (concours de fins)', () => {
  test('nobody reads nor writes them, not even who wrote an end or the admin principal', async () => {
    for (const who of [ADULT, OTHER_ADULT, ADMIN]) {
      await assertFails(getDoc(doc(as(env, who), 'taleEnds/t1')));
      await assertFails(getDocs(collection(as(env, who), 'taleEnds')));
      await assertFails(setDoc(doc(as(env, who), 'taleEnds/t1'), { ends: {}, votes: {} }));
      await assertFails(updateDoc(doc(as(env, who), 'tales/t1'), { status: 'voting', ends: [] }));
    }
  });
});

describe('« mine »', () => {
  test('each member reads their own only, and never writes it', async () => {
    await assertSucceeds(getDoc(doc(as(env, ADULT), `tales/t1/mine/${ADULT.memberId}`)));
    await assertFails(getDoc(doc(as(env, OTHER_ADULT), `tales/t1/mine/${ADULT.memberId}`)));
    await assertFails(getDoc(doc(as(env, ADMIN), `tales/t1/mine/${ADULT.memberId}`)));
    await assertFails(getDocs(collection(as(env, ADULT), 'tales/t1/mine')));
    await assertFails(setDoc(doc(as(env, ADULT), `tales/t1/mine/${ADULT.memberId}`), { skipped: true }));
  });
});

describe('the J\'aime and comments of a story', () => {
  test('only once it is revealed', async () => {
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'gazetteThreads/tale:t0')));
    await assertFails(getDoc(doc(as(env, ADULT), 'gazetteThreads/tale:t1')));
    await assertFails(getDoc(doc(as(env, ADULT), 'gazetteThreads/tale:nope')));
    await assertFails(getDoc(doc(as(env, ADULT), 'gazetteThreads/tale:')));
  });
});
