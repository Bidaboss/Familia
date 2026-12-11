// « Notre année » dans la gazette (récit 154): yearTiles/{AAAA} is written by the functions only,
// one per family and per year, read by that family. Its J'aime live on the thread « year:{AAAA} »,
// which takes no comment. Non-fuite: a member of one family never reads the tile of the other.
// Fictional families of helpers.mjs at the root; family f2: adult2 (also at the root) and adult9
// (only in f2), household h9.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, serverTimestamp, setDoc, updateDoc } from 'firebase/firestore';
import { ADMIN, ADULT, OTHER_ADULT, STRANGER, adultDoc, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

const F2 = 'families/f2';
const ONLY_F2 = { memberId: 'adult9', email: 'adult9@example.com', uid: 'uid-adult9' };
const TILE = { year: 2026, createdAt: new Date(0) };

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'families/racine'), { name: 'Famille 1', colorIndex: 0 });
    await setDoc(doc(db, 'families/f2'), { name: 'Famille 2', colorIndex: 5 });
    await setDoc(doc(db, `${F2}/households/h9`), { name: 'Foyer 9' });
    for (const m of [OTHER_ADULT, ONLY_F2]) {
      await setDoc(doc(db, `${F2}/memberEmails/${m.email}`), { memberId: m.memberId });
      await setDoc(doc(db, `${F2}/members/${m.memberId}`), adultDoc(m, { householdId: 'h9' }));
      await setDoc(doc(db, `familyAccess/${m.email}`), { families: ['f2'] });
    }
    await setDoc(doc(db, 'yearTiles/2026'), TILE);
    await setDoc(doc(db, `${F2}/yearTiles/2026`), TILE);
  });
});

describe('the tile of the year', () => {
  test('a member reads the tile of their family, someone outside does not', async () => {
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'yearTiles/2026')));
    await assertSucceeds(getDoc(doc(as(env, ONLY_F2), `${F2}/yearTiles/2026`)));
    await assertFails(getDoc(doc(as(env, STRANGER), 'yearTiles/2026')));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'yearTiles/2026')));
  });

  test('non-fuite: never the tile of the other family', async () => {
    await assertFails(getDoc(doc(as(env, ADULT), `${F2}/yearTiles/2026`)));
    await assertFails(getDoc(doc(as(env, ONLY_F2), 'yearTiles/2026')));
    // A member of both reads each in its own place.
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), 'yearTiles/2026')));
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), `${F2}/yearTiles/2026`)));
  });

  test('nobody writes it from the app, not even the admin principal', async () => {
    for (const [who, base] of [[ADULT, ''], [ADMIN, ''], [ONLY_F2, `${F2}/`]]) {
      const db = as(env, who);
      await assertFails(setDoc(doc(db, `${base}yearTiles/2027`), { ...TILE, year: 2027 }));
      await assertFails(updateDoc(doc(db, `${base}yearTiles/2026`), { year: 2025 }));
      await assertFails(deleteDoc(doc(db, `${base}yearTiles/2026`)));
    }
  });
});

describe('its J\'aime, no comment', () => {
  test('a member gives and takes back their reaction', async () => {
    const db = as(env, ADULT);
    await assertSucceeds(setDoc(doc(db, 'gazetteThreads/year:2026'), { reactions: { adult1: '❤️' } }));
    await assertSucceeds(getDoc(doc(db, 'gazetteThreads/year:2026')));
    await assertSucceeds(updateDoc(doc(as(env, ADMIN), 'gazetteThreads/year:2026'), { 'reactions.admin1': '🎉' }));
    await assertFails(updateDoc(doc(as(env, ADMIN), 'gazetteThreads/year:2026'), { 'reactions.adult1': '😂' }));
  });

  test('no comment on the tile, so no mention either', async () => {
    const comment = { text: 'Belle année @adult1', authorId: 'adult1', authorName: 'adult1', createdAt: serverTimestamp() };
    await assertFails(setDoc(doc(as(env, ADULT), 'gazetteThreads/year:2026/comments/c1'), comment));
    await assertFails(setDoc(doc(as(env, ONLY_F2), `${F2}/gazetteThreads/year:2026/comments/c1`), { ...comment, authorId: 'adult9', authorName: 'adult9' }));
  });

  test('non-fuite: the J\'aime of one family stay in it', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `${F2}/gazetteThreads/year:2026`), { reactions: { adult9: '❤️' } });
    });
    await assertSucceeds(getDoc(doc(as(env, ONLY_F2), `${F2}/gazetteThreads/year:2026`)));
    await assertFails(getDoc(doc(as(env, ADULT), `${F2}/gazetteThreads/year:2026`)));
    await assertFails(updateDoc(doc(as(env, ADULT), `${F2}/gazetteThreads/year:2026`), { 'reactions.adult1': '❤️' }));
  });
});
