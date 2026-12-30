// Rules of « Qui est-ce ? » (PRD, récits 43 et 131): an old photo, the family guesses who and when.
// v2: nothing of the answers shows before the date of the reveal; a photo without a date (from
// before v2) counts as revealed. Fictional family: admin1 (admin principal), adult1 and adult2 in
// h1, adult3 in h2, kid1 (child with the app, parent adult1).
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, Timestamp, updateDoc, writeBatch } from 'firebase/firestore';
import { ADMIN, ADULT, NEIGHBOUR, OTHER_ADULT, SECOND_ADMIN, STRANGER, adultDoc, as, createEnv, seed } from './helpers.mjs';

const KID = { memberId: 'kid1', email: 'kid1@example.com', uid: 'uid-kid1' };

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });
beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), `memberEmails/${KID.email}`), { memberId: KID.memberId });
    await setDoc(doc(ctx.firestore(), `members/${KID.memberId}`), adultDoc(KID, { profile: 'childWithApp', parentIds: ['adult1'] }));
  });
});

const DAY = 24 * 60 * 60 * 1000;
const inDays = (n) => Timestamp.fromMillis(Date.now() + n * DAY);

const post = (author, overrides = {}) => ({
  authorId: author.memberId, authorName: author.memberId, hint: 'Un mariage, au printemps', createdAt: serverTimestamp(), ...overrides,
});
const guess = (who, overrides = {}) => ({ who: 'Mamie Jeanne', year: 1962, name: who.memberId, createdAt: serverTimestamp(), ...overrides });

/** A post of [author] with its answer, written without the rules; [extra] gives it a date (v2). */
async function stored(extra = {}, author = ADULT) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'whoIsIt/w1'), { ...post(author), createdAt: Timestamp.fromMillis(0), ...extra });
    await setDoc(doc(ctx.firestore(), 'whoIsIt/w1/answer/main'), { who: 'Mamie Jeanne', year: 1961 });
  });
}

describe('« Qui est-ce ? » (récit 43)', () => {
  test('a member posts a photo in their own name, and the whole family sees it', async () => {
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'whoIsIt/w1'), post(ADULT)));
    await assertSucceeds(getDoc(doc(as(env, NEIGHBOUR), 'whoIsIt/w1')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'whoIsIt/w1')));
    await assertFails(setDoc(doc(as(env, ADULT), 'whoIsIt/w2'), post(OTHER_ADULT)));
    await assertFails(setDoc(doc(as(env, ADULT), 'whoIsIt/w3'), post(ADULT, { hint: 'x'.repeat(141) })));
    await assertFails(setDoc(doc(as(env, ADULT), 'whoIsIt/w4'), post(ADULT, { score: 3 })));
  });

  test('the app publishes the post and its answer in one batch, in its own name only', async () => {
    const db = as(env, ADULT);
    const batch = writeBatch(db);
    batch.set(doc(db, 'whoIsIt/w5'), post(ADULT));
    batch.set(doc(db, 'whoIsIt/w5/answer/main'), { who: 'Mamie Jeanne', year: 1961 });
    await assertSucceeds(batch.commit());

    const other = as(env, OTHER_ADULT);
    const forged = writeBatch(other);
    forged.set(doc(other, 'whoIsIt/w6'), post(ADULT));
    forged.set(doc(other, 'whoIsIt/w6/answer/main'), { who: 'Moi', year: 1990 });
    await assertFails(forged.commit());
  });

  test('only the author writes the answer', async () => {
    await stored();
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'whoIsIt/w1/answer/main'), { who: 'Mamie Jeanne et Papi Louis', year: 1961, personId: 'kin1' }));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'whoIsIt/w1/answer/main'), { who: 'Moi', year: 1990 }));
    await assertFails(setDoc(doc(as(env, ADULT), 'whoIsIt/w1/answer/main'), { who: 'Mamie', year: 1700 }));
    await assertFails(setDoc(doc(as(env, ADULT), 'whoIsIt/w1/answer/other'), { who: 'Mamie', year: 1961 }));
  });

  test('the author corrects the hint and the answer in one batch, before and after the reveal', async () => {
    // Before v2 (no date), waiting for its date, revealed.
    for (const extra of [{}, { revealAt: inDays(3), guessers: ['adult2'] }, { revealAt: inDays(-1), revealedAt: inDays(-1) }]) {
      await stored(extra);
      const db = as(env, ADULT);
      const batch = writeBatch(db);
      batch.update(doc(db, 'whoIsIt/w1'), { hint: 'Un baptême' });
      batch.set(doc(db, 'whoIsIt/w1/answer/main'), { who: 'Mamie Rose', year: 1963 });
      await assertSucceeds(batch.commit());
      await assertSucceeds(updateDoc(doc(db, 'whoIsIt/w1'), { hint: '' }));
      await assertFails(updateDoc(doc(db, 'whoIsIt/w1'), { hint: 'x'.repeat(141) }));
      await assertFails(updateDoc(doc(db, 'whoIsIt/w1'), { hint: 12 }));
      await assertFails(updateDoc(doc(db, 'whoIsIt/w1'), { hint: 'Autre', authorName: 'Moi' }));
      await assertFails(updateDoc(doc(as(env, OTHER_ADULT), 'whoIsIt/w1'), { hint: 'Autre' }));
      await assertFails(updateDoc(doc(as(env, ADMIN), 'whoIsIt/w1'), { hint: 'Autre' }));
    }
  });

  test('a photo from before v2 (no date) counts as revealed: the answer and the guesses show', async () => {
    await stored();
    const other = as(env, OTHER_ADULT);
    await assertSucceeds(getDoc(doc(other, 'whoIsIt/w1/answer/main')));
    await assertSucceeds(setDoc(doc(other, 'whoIsIt/w1/guesses/adult2'), guess(OTHER_ADULT)));
    await assertSucceeds(getDocs(collection(as(env, NEIGHBOUR), 'whoIsIt/w1/guesses')));
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'whoIsIt/w1/guesses/adult2')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'whoIsIt/w1/answer/main')));
  });

  test('before v2: one guess in one\'s own name, « Je ne sais pas » allowed, never changed, not by the author', async () => {
    await stored();
    const other = as(env, OTHER_ADULT);
    await assertFails(setDoc(doc(other, 'whoIsIt/w1/guesses/adult3'), guess(NEIGHBOUR)));
    await assertSucceeds(setDoc(doc(as(env, NEIGHBOUR), 'whoIsIt/w1/guesses/adult3'), guess(NEIGHBOUR, { who: '', year: null })));
    await assertSucceeds(setDoc(doc(other, 'whoIsIt/w1/guesses/adult2'), guess(OTHER_ADULT)));
    await assertFails(updateDoc(doc(other, 'whoIsIt/w1/guesses/adult2'), { year: 1963 }));
    await assertFails(deleteDoc(doc(other, 'whoIsIt/w1/guesses/adult2')));
    await assertFails(setDoc(doc(as(env, ADULT), 'whoIsIt/w1/guesses/adult1'), guess(ADULT)));
    await assertFails(setDoc(doc(as(env, ADMIN), 'whoIsIt/w1/guesses/admin1'), guess(ADMIN, { year: 1800 })));
  });

  test('removed as a publication: its author, the admin principal, nobody else', async () => {
    await stored();
    await assertFails(deleteDoc(doc(as(env, OTHER_ADULT), 'whoIsIt/w1')));
    await assertSucceeds(deleteDoc(doc(as(env, ADMIN), 'whoIsIt/w1')));
    await stored();
    await assertSucceeds(deleteDoc(doc(as(env, ADULT), 'whoIsIt/w1')));
  });

  test('the photo of a child: also a responsible adult and the chef of its household (récit 131)', async () => {
    await stored({}, KID);
    await assertFails(deleteDoc(doc(as(env, OTHER_ADULT), 'whoIsIt/w1')));
    await assertFails(deleteDoc(doc(as(env, NEIGHBOUR), 'whoIsIt/w1')));
    await assertSucceeds(deleteDoc(doc(as(env, ADULT), 'whoIsIt/w1')));
    await stored({}, KID);
    await assertSucceeds(deleteDoc(doc(as(env, SECOND_ADMIN), 'whoIsIt/w1')));
    await stored({}, KID);
    await assertSucceeds(deleteDoc(doc(as(env, KID), 'whoIsIt/w1')));
  });
});

describe('« Qui est-ce ? » v2: the reveal at a date (récit 131)', () => {
  test('the author picks a date, now or within 31 days, and the early reveal', async () => {
    const db = as(env, ADULT);
    await assertSucceeds(setDoc(doc(db, 'whoIsIt/a'), post(ADULT, { revealAt: inDays(3), revealEarly: true })));
    await assertSucceeds(setDoc(doc(db, 'whoIsIt/b'), post(ADULT, { revealAt: inDays(30), revealEarly: false })));
    await assertFails(setDoc(doc(db, 'whoIsIt/c'), post(ADULT, { revealAt: inDays(32) })));
    await assertFails(setDoc(doc(db, 'whoIsIt/d'), post(ADULT, { revealAt: inDays(-1) })));
    // What the server keeps is never written by the app.
    await assertFails(setDoc(doc(db, 'whoIsIt/f'), post(ADULT, { revealAt: inDays(3), guessers: [] })));
    await assertFails(setDoc(doc(db, 'whoIsIt/g'), post(ADULT, { revealAt: inDays(3), revealedAt: inDays(0) })));
  });

  test('before the date nobody reads the answer nor the guesses of the others, the author included', async () => {
    await stored({ revealAt: inDays(3), revealEarly: true });
    const other = as(env, OTHER_ADULT);
    await assertSucceeds(setDoc(doc(other, 'whoIsIt/w1/guesses/adult2'), guess(OTHER_ADULT)));
    await assertFails(getDoc(doc(other, 'whoIsIt/w1/answer/main')));
    await assertSucceeds(getDoc(doc(other, 'whoIsIt/w1/guesses/adult2')));
    await assertFails(getDocs(collection(other, 'whoIsIt/w1/guesses')));
    await assertFails(getDoc(doc(as(env, NEIGHBOUR), 'whoIsIt/w1/guesses/adult2')));
    await assertFails(getDoc(doc(as(env, ADULT), 'whoIsIt/w1/guesses/adult2')));
    await assertFails(getDocs(collection(as(env, ADULT), 'whoIsIt/w1/guesses')));
    // The author still reads and corrects the answer they wrote.
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'whoIsIt/w1/answer/main')));
  });

  test('one\'s own guess changes until the reveal, never by someone else, never deleted', async () => {
    await stored({ revealAt: inDays(3) });
    const other = as(env, OTHER_ADULT);
    await assertSucceeds(setDoc(doc(other, 'whoIsIt/w1/guesses/adult2'), guess(OTHER_ADULT, { who: '', year: null })));
    await assertSucceeds(setDoc(doc(other, 'whoIsIt/w1/guesses/adult2'), guess(OTHER_ADULT, { who: 'Papi Louis', year: 1958 })));
    await assertFails(setDoc(doc(as(env, NEIGHBOUR), 'whoIsIt/w1/guesses/adult2'), guess(NEIGHBOUR)));
    await assertFails(setDoc(doc(other, 'whoIsIt/w1/guesses/adult2'), guess(OTHER_ADULT, { year: 1700 })));
    await assertFails(deleteDoc(doc(other, 'whoIsIt/w1/guesses/adult2')));
    await assertFails(setDoc(doc(as(env, ADULT), 'whoIsIt/w1/guesses/adult1'), guess(ADULT)));
  });

  test('once the date passed, everything shows and the guesses are closed', async () => {
    await stored({ revealAt: Timestamp.fromMillis(Date.now() - 1000) });
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'whoIsIt/w1/guesses/adult2'), guess(OTHER_ADULT, { createdAt: Timestamp.fromMillis(0) }));
    });
    await assertSucceeds(getDoc(doc(as(env, NEIGHBOUR), 'whoIsIt/w1/answer/main')));
    await assertSucceeds(getDocs(collection(as(env, NEIGHBOUR), 'whoIsIt/w1/guesses')));
    await assertSucceeds(getDocs(collection(as(env, ADULT), 'whoIsIt/w1/guesses')));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'whoIsIt/w1/guesses/adult2'), guess(OTHER_ADULT, { year: 1963 })));
    await assertFails(setDoc(doc(as(env, NEIGHBOUR), 'whoIsIt/w1/guesses/adult3'), guess(NEIGHBOUR)));
  });

  test('the author reveals now or pushes the date back, until it is revealed; nothing else changes', async () => {
    await stored({ revealAt: inDays(3), revealEarly: true });
    const db = as(env, ADULT);
    await assertSucceeds(updateDoc(doc(db, 'whoIsIt/w1'), { revealAt: inDays(10) }));
    await assertSucceeds(updateDoc(doc(db, 'whoIsIt/w1'), { revealEarly: false }));
    await assertFails(updateDoc(doc(db, 'whoIsIt/w1'), { revealAt: inDays(40) }));
    await assertFails(updateDoc(doc(db, 'whoIsIt/w1'), { guessers: ['adult1'] }));
    await assertFails(updateDoc(doc(as(env, OTHER_ADULT), 'whoIsIt/w1'), { revealAt: serverTimestamp() }));
    await assertSucceeds(updateDoc(doc(db, 'whoIsIt/w1'), { revealAt: serverTimestamp() }));
    // Revealed: its date no longer moves.
    await assertFails(updateDoc(doc(db, 'whoIsIt/w1'), { revealAt: inDays(5) }));
  });

  test('a photo from before v2 gets no date afterwards', async () => {
    await stored();
    await assertFails(updateDoc(doc(as(env, ADULT), 'whoIsIt/w1'), { revealAt: inDays(3) }));
  });
});

describe('« Qui est-ce ? » with several faces (30/12)', () => {
  const FACES = [{ x: 0.2, y: 0.3 }, { x: 0.6, y: 0.35 }];
  const named = (overrides = {}) => ({ who: 'Mamie Jeanne, Papi Louis', year: 1961, names: ['Mamie Jeanne', 'Papi Louis'], people: ['kin1', ''], ...overrides });
  const guessed = (who, overrides = {}) => guess(who, { names: ['Mamie Jeanne', ''], people: ['kin1', ''], ...overrides });
  const VERDICTS = 'whoIsIt/w1/answer/verdicts';

  /** A photo with two faces, its answer, the guess of adult2 and the verdict of its author. */
  async function storedFaces(extra = {}) {
    await stored({ revealAt: inDays(3), revealEarly: true, faces: FACES, ...extra });
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      await setDoc(doc(db, 'whoIsIt/w1/answer/main'), named());
      await setDoc(doc(db, 'whoIsIt/w1/guesses/adult2'), { ...guessed(OTHER_ADULT), createdAt: Timestamp.fromMillis(0) });
      await setDoc(doc(db, VERDICTS), { verdicts: { 0: { 'p:kin1': true } } });
    });
  }

  /** Publishes in one batch, as the app does. */
  function publish(id, postExtra, answer) {
    const db = as(env, ADULT);
    const batch = writeBatch(db);
    batch.set(doc(db, `whoIsIt/${id}`), post(ADULT, { revealAt: inDays(3), revealEarly: true, ...postExtra }));
    batch.set(doc(db, `whoIsIt/${id}/answer/main`), answer);
    return batch.commit();
  }

  test('the author publishes 1 to 20 faces, with one name each', async () => {
    await assertSucceeds(publish('a', { faces: FACES }, named()));
    const many = Array.from({ length: 20 }, () => ({ x: 0.5, y: 0.5 }));
    const names = (n, name) => Array.from({ length: n }, () => name);
    await assertSucceeds(publish('b', { faces: many }, named({ names: names(20, 'x'.repeat(80)), people: names(20, '') })));
    await assertFails(publish('c', { faces: [...many, FACES[0]] }, named({ names: names(21, 'x'), people: names(21, '') })));
    await assertFails(publish('d', { faces: [] }, { who: 'Mamie', year: null }));
    await assertFails(publish('e', { faces: FACES }, named({ names: ['Mamie Jeanne'] })));
    await assertFails(publish('f', { faces: FACES }, named({ people: ['kin1'] })));
    await assertFails(publish('g', { faces: FACES }, named({ names: ['x'.repeat(1601), ''] })));
    await assertFails(publish('h', {}, named()));
  });

  test('an older app of the author never erases the names, and the faces never move', async () => {
    await storedFaces();
    const db = as(env, ADULT);
    await assertFails(setDoc(doc(db, 'whoIsIt/w1/answer/main'), { who: 'Mamie', year: 1961 }));
    await assertFails(updateDoc(doc(db, 'whoIsIt/w1'), { faces: [FACES[0]] }));
    await assertSucceeds(setDoc(doc(db, 'whoIsIt/w1/answer/main'), named({ names: ['Mamie Rose', ''] })));
    // A photo published without faces never gets any: its guesses stay secret, even from its author.
    await stored({ revealAt: inDays(3) });
    await assertFails(updateDoc(doc(db, 'whoIsIt/w1'), { faces: FACES }));
  });

  test('a guess names some faces; one from an older app still goes', async () => {
    await storedFaces();
    const mine = doc(as(env, OTHER_ADULT), 'whoIsIt/w1/guesses/adult2');
    await assertSucceeds(setDoc(mine, guessed(OTHER_ADULT)));
    await assertSucceeds(setDoc(mine, guess(OTHER_ADULT)));
    await assertFails(setDoc(mine, guessed(OTHER_ADULT, { names: ['a', 'b', 'c'], people: ['', '', ''] })));
    await assertFails(setDoc(mine, guessed(OTHER_ADULT, { people: [] })));
    await assertFails(setDoc(mine, guessed(OTHER_ADULT, { score: 2 })));
  });

  test('before the date the author reads the guesses, and nobody else reads a name, a guess or a verdict', async () => {
    await storedFaces();
    const author = as(env, ADULT);
    await assertSucceeds(getDocs(collection(author, 'whoIsIt/w1/guesses')));
    await assertSucceeds(getDoc(doc(author, 'whoIsIt/w1/guesses/adult2')));
    await assertSucceeds(getDoc(doc(author, VERDICTS)));
    for (const who of [NEIGHBOUR, ADMIN, KID, STRANGER]) {
      await assertFails(getDoc(doc(as(env, who), 'whoIsIt/w1/guesses/adult2')));
      await assertFails(getDocs(collection(as(env, who), 'whoIsIt/w1/guesses')));
    }
    // The one who guessed reads their own guess, never how it was judged.
    for (const who of [OTHER_ADULT, NEIGHBOUR, ADMIN, KID, STRANGER]) {
      await assertFails(getDoc(doc(as(env, who), 'whoIsIt/w1/answer/main')));
      await assertFails(getDoc(doc(as(env, who), VERDICTS)));
      await assertFails(getDocs(collection(as(env, who), 'whoIsIt/w1/answer')));
    }
  });

  test('only the author judges, before and after the reveal, on a photo with faces', async () => {
    for (const revealAt of [inDays(3), inDays(-1)]) {
      await storedFaces({ revealAt });
      const judged = { verdicts: { 0: { 'p:kin1': true, 't:la maman de paul': false } } };
      await assertSucceeds(setDoc(doc(as(env, ADULT), VERDICTS), judged));
      await assertFails(setDoc(doc(as(env, OTHER_ADULT), VERDICTS), judged));
      await assertFails(setDoc(doc(as(env, ADMIN), VERDICTS), judged));
      await assertFails(setDoc(doc(as(env, ADULT), VERDICTS), { ...judged, score: 1 }));
      await assertFails(deleteDoc(doc(as(env, ADULT), VERDICTS)));
    }
    await stored({ revealAt: inDays(3) });
    await assertFails(setDoc(doc(as(env, ADULT), VERDICTS), { verdicts: {} }));
  });

  test('once the date passed, the family reads the names, the guesses and the verdicts', async () => {
    await storedFaces({ revealAt: inDays(-1) });
    const db = as(env, NEIGHBOUR);
    await assertSucceeds(getDoc(doc(db, 'whoIsIt/w1/answer/main')));
    await assertSucceeds(getDoc(doc(db, VERDICTS)));
    await assertSucceeds(getDocs(collection(db, 'whoIsIt/w1/guesses')));
    await assertFails(getDoc(doc(as(env, STRANGER), VERDICTS)));
  });
});
