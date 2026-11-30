// Rules of the recipe book (PRD, récit 38). Fictional family: admin1 (admin principal), adult1,
// adult2 in h1, adult3 in h2.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { arrayRemove, arrayUnion, collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, Timestamp, updateDoc } from 'firebase/firestore';
import { ADMIN, ADULT, NEIGHBOUR, OTHER_ADULT, STRANGER, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });
beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
});

/** A valid new recipe written by [author]. */
function recipe(author, overrides = {}) {
  return {
    title: 'Gâteau aux pommes',
    origin: 'Mamie Jeanne',
    originMemberId: null,
    servings: 6,
    ingredients: '4 pommes\n150 g de farine\n3 œufs',
    steps: 'Couper les pommes.\nMélanger le reste.\nCuire 40 minutes.',
    tags: ['dimanche'],
    category: 'dessert',
    authorId: author.memberId,
    authorName: author.memberId,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

async function stored(id, author) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), `recipes/${id}`), {
      ...recipe(author),
      createdAt: Timestamp.fromMillis(0),
      updatedAt: Timestamp.fromMillis(0),
    });
  });
}

describe('recipes (récit 38)', () => {
  test('a member writes a recipe in their own name, and the whole family reads it', async () => {
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'recipes/r1'), recipe(ADULT)));
    await assertSucceeds(getDoc(doc(as(env, NEIGHBOUR), 'recipes/r1')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'recipes/r1')));
  });

  test('the origin may be a member of the family, never an unknown one', async () => {
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'recipes/r1'), recipe(ADULT, { originMemberId: 'adult2', origin: '' })));
    await assertFails(setDoc(doc(as(env, ADULT), 'recipes/r2'), recipe(ADULT, { originMemberId: 'nobody' })));
  });

  test('not in the name of someone else, and not an empty or oversized recipe', async () => {
    const db = as(env, ADULT);
    await assertFails(setDoc(doc(db, 'recipes/r1'), recipe(OTHER_ADULT)));
    await assertFails(setDoc(doc(db, 'recipes/r2'), recipe(ADULT, { title: '' })));
    await assertFails(setDoc(doc(db, 'recipes/r3'), recipe(ADULT, { ingredients: '' })));
    await assertFails(setDoc(doc(db, 'recipes/r4'), recipe(ADULT, { steps: 'x'.repeat(6001) })));
    await assertFails(setDoc(doc(db, 'recipes/r5'), recipe(ADULT, { servings: 0 })));
    await assertFails(setDoc(doc(db, 'recipes/r6'), recipe(ADULT, { tags: ['a', 'b', 'c', 'd', 'e', 'f', 'g'] })));
    await assertFails(setDoc(doc(db, 'recipes/r7'), recipe(ADULT, { secret: true })));
  });

  test('only its author edits and removes it, not even the admin principal (récit 114)', async () => {
    await stored('r1', ADULT);
    const edit = { title: 'Gâteau de Mamie', updatedAt: serverTimestamp() };
    await assertFails(updateDoc(doc(as(env, OTHER_ADULT), 'recipes/r1'), edit));
    await assertFails(updateDoc(doc(as(env, ADMIN), 'recipes/r1'), edit));
    await assertSucceeds(updateDoc(doc(as(env, ADULT), 'recipes/r1'), edit));
    await assertFails(updateDoc(doc(as(env, ADULT), 'recipes/r1'), { authorId: 'adult2', updatedAt: serverTimestamp() }));
    await assertFails(deleteDoc(doc(as(env, NEIGHBOUR), 'recipes/r1')));
    await assertFails(deleteDoc(doc(as(env, ADMIN), 'recipes/r1')));
    await assertSucceeds(deleteDoc(doc(as(env, ADULT), 'recipes/r1')));
  });

  test('its category is one of 8, and an older app may still leave it out (récit 114)', async () => {
    const db = as(env, ADULT);
    for (const [i, category] of ['aperitif', 'entree', 'plat', 'accompagnement', 'dessert', 'boisson', 'sauce', 'divers'].entries()) {
      await assertSucceeds(setDoc(doc(db, `recipes/c${i}`), recipe(ADULT, { category })));
    }
    await assertFails(setDoc(doc(db, 'recipes/bad1'), recipe(ADULT, { category: 'goûter' })));
    await assertFails(setDoc(doc(db, 'recipes/bad2'), recipe(ADULT, { category: 3 })));
    const { category, ...old } = recipe(ADULT);
    await assertSucceeds(setDoc(doc(db, 'recipes/old'), old));
    await assertSucceeds(updateDoc(doc(db, 'recipes/old'), { category: 'plat', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(db, 'recipes/old'), { category: 'Plat', updatedAt: serverTimestamp() }));
  });

  test('a recipe may have a little story and say a child is on its photos (récit 47)', async () => {
    const db = as(env, ADULT);
    await assertSucceeds(setDoc(doc(db, 'recipes/r1'), recipe(ADULT, { story: 'Le gâteau des dimanches.' })));
    await assertFails(setDoc(doc(db, 'recipes/r2'), recipe(ADULT, { story: 'x'.repeat(601) })));
    await assertFails(setDoc(doc(db, 'recipes/r3'), recipe(ADULT, { story: 12 })));
    await stored('r4', ADULT);
    const child = { childInPhotos: true, updatedAt: serverTimestamp() };
    await assertFails(updateDoc(doc(as(env, OTHER_ADULT), 'recipes/r4'), child));
    await assertSucceeds(updateDoc(doc(db, 'recipes/r4'), child));
    await assertFails(updateDoc(doc(as(env, ADMIN), 'recipes/r4'), { childInPhotos: false, updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(db, 'recipes/r4'), { childInPhotos: 'oui', updatedAt: serverTimestamp() }));
  });

  test('a recipe may say how long it takes, a day at most (liste v2)', async () => {
    const db = as(env, ADULT);
    await assertSucceeds(setDoc(doc(db, 'recipes/r1'), recipe(ADULT, { minutes: 45 })));
    await assertSucceeds(setDoc(doc(db, 'recipes/r2'), recipe(ADULT, { minutes: 1440 })));
    await assertFails(setDoc(doc(db, 'recipes/r3'), recipe(ADULT, { minutes: 0 })));
    await assertFails(setDoc(doc(db, 'recipes/r4'), recipe(ADULT, { minutes: 1441 })));
    await assertFails(setDoc(doc(db, 'recipes/r5'), recipe(ADULT, { minutes: '45 min' })));
    await assertFails(setDoc(doc(db, 'recipes/r6'), recipe(ADULT, { minutes: 4.5 })));
  });

  test('each member keeps their « ♥ Favorites », read and written by them only (liste v2)', async () => {
    const mine = doc(as(env, ADULT), `members/${ADULT.memberId}/settings/recipes`);
    await assertSucceeds(setDoc(mine, { favoriteIds: arrayUnion('r1'), updatedAt: serverTimestamp() }, { merge: true }));
    await assertSucceeds(setDoc(mine, { favoriteIds: arrayRemove('r1'), updatedAt: serverTimestamp() }, { merge: true }));
    await assertSucceeds(getDoc(mine));
    await assertFails(getDoc(doc(as(env, OTHER_ADULT), `members/${ADULT.memberId}/settings/recipes`)));
    await assertFails(getDoc(doc(as(env, ADMIN), `members/${ADULT.memberId}/settings/recipes`)));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), `members/${ADULT.memberId}/settings/recipes`), { favoriteIds: ['r1'], updatedAt: serverTimestamp() }));
    await assertFails(setDoc(mine, { favoriteIds: ['r1'], updatedAt: serverTimestamp(), secret: true }));
    await assertFails(setDoc(mine, { favoriteIds: 'r1', updatedAt: serverTimestamp() }));
    await assertFails(setDoc(mine, { favoriteIds: ['r1'], updatedAt: Timestamp.fromMillis(0) }));
  });

  test('every tag is a short text', async () => {
    const db = as(env, ADULT);
    await assertSucceeds(setDoc(doc(db, 'recipes/r1'), recipe(ADULT, { tags: ['dessert', 'Noël', 'x'.repeat(24)] })));
    await assertFails(setDoc(doc(db, 'recipes/r2'), recipe(ADULT, { tags: ['dessert', 42] })));
    await assertFails(setDoc(doc(db, 'recipes/r3'), recipe(ADULT, { tags: [''] })));
    await assertFails(setDoc(doc(db, 'recipes/r4'), recipe(ADULT, { tags: ['a', 'b', 'c', 'd', 'e', 'x'.repeat(25)] })));
  });

  test('a recipe whose origin left the family can still be changed, but not pointed at someone unknown', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'recipes/r1'), {
        ...recipe(ADULT, { originMemberId: 'gone', origin: '' }),
        createdAt: Timestamp.fromMillis(0),
        updatedAt: Timestamp.fromMillis(0),
      });
    });
    const db = as(env, ADULT);
    await assertSucceeds(updateDoc(doc(db, 'recipes/r1'), { title: 'Gâteau de Mamie', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(db, 'recipes/r1'), { originMemberId: 'nobody', updatedAt: serverTimestamp() }));
  });

  test('only its author adds up to 3 photos, and the family sees them', async () => {
    await stored('r1', ADULT);
    const photo = (author, slot) => ({ authorId: author.memberId, authorName: author.memberId, slot, createdAt: serverTimestamp() });
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'recipes/r1/photos/adult1_1'), photo(ADULT, 1)));
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'recipes/r1/photos/adult1_3'), photo(ADULT, 3)));
    await assertFails(setDoc(doc(as(env, ADMIN), 'recipes/r1/photos/admin1_2'), photo(ADMIN, 2)));
    await assertFails(setDoc(doc(as(env, ADULT), 'recipes/r1/photos/adult1_4'), photo(ADULT, 4)));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'recipes/r1/photos/adult2_1'), photo(OTHER_ADULT, 1)));
    await assertSucceeds(getDocs(collection(as(env, NEIGHBOUR), 'recipes/r1/photos')));
    await assertFails(getDocs(collection(as(env, STRANGER), 'recipes/r1/photos')));
    await assertFails(deleteDoc(doc(as(env, OTHER_ADULT), 'recipes/r1/photos/adult1_1')));
    await assertFails(deleteDoc(doc(as(env, ADMIN), 'recipes/r1/photos/adult1_1')));
    await assertSucceeds(deleteDoc(doc(as(env, ADULT), 'recipes/r1/photos/adult1_1')));
  });

  test('every member comments in their own name; the author or the recipe author removes it, not the admin', async () => {
    await stored('r1', ADULT);
    const comment = (author, text = 'Avec moins de sucre, parfait.') => ({
      text, authorId: author.memberId, authorName: author.memberId, createdAt: serverTimestamp(),
    });
    await assertSucceeds(setDoc(doc(as(env, NEIGHBOUR), 'recipes/r1/comments/c1'), comment(NEIGHBOUR)));
    await assertSucceeds(setDoc(doc(as(env, OTHER_ADULT), 'recipes/r1/comments/c2'), comment(OTHER_ADULT)));
    await assertSucceeds(setDoc(doc(as(env, OTHER_ADULT), 'recipes/r1/comments/c3'), comment(OTHER_ADULT)));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'recipes/r1/comments/c4'), comment(NEIGHBOUR)));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'recipes/r1/comments/c5'), comment(OTHER_ADULT, '')));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'recipes/r1/comments/c6'), comment(OTHER_ADULT, 'x'.repeat(501))));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'recipes/nope/comments/c7'), comment(OTHER_ADULT)));
    await assertFails(setDoc(doc(as(env, STRANGER), 'recipes/r1/comments/c8'), { ...comment(OTHER_ADULT), authorId: 'stranger' }));
    await assertSucceeds(setDoc(doc(as(env, OTHER_ADULT), 'recipes/r1/comments/c9'), { ...comment(OTHER_ADULT, '@Noé à tester'), mentionIds: [NEIGHBOUR.memberId] }));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'recipes/r1/comments/c10'), { ...comment(OTHER_ADULT), mentionIds: ['a', 'a'] }));
    await assertSucceeds(getDocs(collection(as(env, NEIGHBOUR), 'recipes/r1/comments')));
    await assertFails(updateDoc(doc(as(env, NEIGHBOUR), 'recipes/r1/comments/c1'), { text: 'Changé' }));
    await assertFails(deleteDoc(doc(as(env, NEIGHBOUR), 'recipes/r1/comments/c2')));
    await assertSucceeds(deleteDoc(doc(as(env, NEIGHBOUR), 'recipes/r1/comments/c1')));
    await assertSucceeds(deleteDoc(doc(as(env, ADULT), 'recipes/r1/comments/c2')));
    await assertFails(deleteDoc(doc(as(env, ADMIN), 'recipes/r1/comments/c3')));
    await assertSucceeds(deleteDoc(doc(as(env, OTHER_ADULT), 'recipes/r1/comments/c3')));
  });
});
