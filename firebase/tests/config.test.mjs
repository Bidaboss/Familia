// Lot 10 rules: config/app holds the latest version and the link of its APK. Every member reads
// it; the module switches (features) left the app on 30/11: nobody writes them any more.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { arrayUnion, deleteDoc, deleteField, doc, getDoc, setDoc, updateDoc } from 'firebase/firestore';
import { ADMIN, ADULT, SECOND_ADMIN, STRANGER, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

const config = { latestVersionCode: 2, latestVersionName: '0.2.0' };

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), 'config/app'), config));
});

describe('config/app', () => {
  test('every member reads it', async () => {
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'config/app')));
  });

  test('a stranger does not', async () => {
    await assertFails(getDoc(doc(as(env, STRANGER), 'config/app')));
  });

  test('nobody writes it from the app, not even an admin', async () => {
    const db = as(env, ADMIN);
    await assertFails(setDoc(doc(db, 'config/app'), { ...config, latestVersionCode: 99 }));
    await assertFails(deleteDoc(doc(db, 'config/app')));
  });

  test('nobody switches a module any more, not even the admin principal', async () => {
    await assertFails(setDoc(doc(as(env, ADMIN), 'config/app'), { features: { gifts: true } }, { merge: true }));
    await assertFails(setDoc(doc(as(env, SECOND_ADMIN), 'config/app'), { features: { gifts: true } }, { merge: true }));
    await assertFails(setDoc(doc(as(env, ADULT), 'config/app'), { features: { gifts: true } }, { merge: true }));
  });

  test('the admin principal orders « À découvrir », a short list only', async () => {
    const db = as(env, ADMIN);
    await assertSucceeds(setDoc(doc(db, 'config/app'), { discoverOrder: ['recipes', 'polls'] }, { merge: true }));
    await assertSucceeds(updateDoc(doc(db, 'config/app'), { discoverOrder: [] }));
    await assertFails(updateDoc(doc(db, 'config/app'), { discoverOrder: Array.from({ length: 21 }, (_, i) => `m${i}`) }));
    await assertFails(updateDoc(doc(db, 'config/app'), { discoverOrder: ['recipes'], latestVersionCode: 99 }));
    await assertFails(setDoc(doc(as(env, ADULT), 'config/app'), { discoverOrder: ['recipes'] }, { merge: true }));
    await assertFails(setDoc(doc(as(env, SECOND_ADMIN), 'config/app'), { discoverOrder: ['recipes'] }, { merge: true }));
  });

  test('the admin principal chooses what a shake of the Accueil plays, one of the known ones', async () => {
    const db = as(env, ADMIN);
    await assertSucceeds(setDoc(doc(db, 'config/app'), { shakeShow: 'season' }, { merge: true }));
    await assertSucceeds(updateDoc(doc(db, 'config/app'), { shakeShow: 'santa' }));
    await assertFails(updateDoc(doc(db, 'config/app'), { shakeShow: 'fireworks' }));
    await assertFails(updateDoc(doc(db, 'config/app'), { shakeShow: 'season', latestVersionCode: 99 }));
    await assertFails(setDoc(doc(as(env, ADULT), 'config/app'), { shakeShow: 'season' }, { merge: true }));
    await assertFails(setDoc(doc(as(env, SECOND_ADMIN), 'config/app'), { shakeShow: 'season' }, { merge: true }));
  });

  test('the admin principal takes a souvenir away for everyone, and only them', async () => {
    const db = as(env, ADMIN);
    await assertSucceeds(setDoc(doc(db, 'config/app'), { memoriesHidden: arrayUnion('trip-t1-a_1') }, { merge: true }));
    await assertSucceeds(updateDoc(doc(db, 'config/app'), { memoriesHidden: arrayUnion('news-n1') }));
    await assertFails(updateDoc(doc(db, 'config/app'), { memoriesHidden: Array.from({ length: 301 }, (_, i) => `news-${i}`) }));
    await assertFails(updateDoc(doc(db, 'config/app'), { memoriesHidden: ['news-n2'], latestVersionCode: 99 }));
    await assertFails(setDoc(doc(as(env, ADULT), 'config/app'), { memoriesHidden: arrayUnion('news-n2') }, { merge: true }));
    await assertFails(setDoc(doc(as(env, SECOND_ADMIN), 'config/app'), { memoriesHidden: arrayUnion('news-n2') }, { merge: true }));
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'config/app')));
  });

  test('the switches already written stay, and the order of « À découvrir » still saves beside them', async () => {
    await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), 'config/app'), { features: { gifts: true } }, { merge: true }));
    const db = as(env, ADMIN);
    await assertFails(updateDoc(doc(db, 'config/app'), { features: deleteField() }));
    await assertSucceeds(updateDoc(doc(db, 'config/app'), { discoverOrder: ['recipes'] }));
  });

  test('config/family never changes from the app', async () => {
    await assertFails(setDoc(doc(as(env, ADMIN), 'config/family'), { ownerMemberId: ADMIN.memberId, features: {} }, { merge: true }));
  });

  test('other config documents stay closed', async () => {
    await assertFails(getDoc(doc(as(env, ADULT), 'config/other')));
  });
});

describe('config/presentation (Mode présentation removed on 18/11, PRODUIT-132)', () => {
  test('nobody reads or writes it any more, not even the admin principal', async () => {
    await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), 'config/presentation'), { on: true, until: null }));
    for (const who of [ADMIN, ADULT, SECOND_ADMIN, STRANGER]) {
      await assertFails(getDoc(doc(as(env, who), 'config/presentation')));
      await assertFails(updateDoc(doc(as(env, who), 'config/presentation'), { on: false }));
    }
    await assertFails(setDoc(doc(as(env, ADMIN), 'config/presentation'), { on: true, until: null }));
  });

  test('its old queue stays with the functions', async () => {
    await assertFails(getDoc(doc(as(env, ADMIN), 'presentationQueue/adult1')));
  });
});
