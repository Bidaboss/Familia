// Image du jour et Ce jour-là (PRD, récit 139): thisDay is written by the functions only and read
// by the family. Fictional family from helpers.mjs.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, setDoc, updateDoc } from 'firebase/firestore';
import { ADMIN, ADULT, STRANGER, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

const DAY = {
  day: '2026-12-02', imageUrl: 'https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Lac.jpg/1280px-Lac.jpg',
  caption: 'Un lac.', author: 'Jean Exemple', license: 'CC BY-SA 4.0', licenseUrl: null, pageUrl: null,
  events: [{ year: 1804, text: 'Sacre.' }], eventsUrl: 'https://fr.wikipedia.org/wiki/2_d%C3%A9cembre', source: 'wikipedia-fr',
};

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'thisDay/2026-12-02'), DAY);
  });
});

describe('the image of the day', () => {
  test('a member reads it, someone outside the family does not', async () => {
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'thisDay/2026-12-02')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'thisDay/2026-12-02')));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'thisDay/2026-12-02')));
  });

  test('nobody writes it from the app, not even the admin principal', async () => {
    for (const who of [ADULT, ADMIN]) {
      const db = as(env, who);
      await assertFails(setDoc(doc(db, 'thisDay/2026-12-03'), { ...DAY, day: '2026-12-03' }));
      await assertFails(updateDoc(doc(db, 'thisDay/2026-12-02'), { caption: 'Autre' }));
      await assertFails(deleteDoc(doc(db, 'thisDay/2026-12-02')));
    }
  });
});
