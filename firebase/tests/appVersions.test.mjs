// « Versions de l'appli » (l'admin, 20/12): each member's phone writes the version it runs in
// appVersions/{memberId}; only the admin principal reads the list. Fictional family: adult1 and
// adult2 in h1 with admin2 (chef of h1), admin1 (admin principal).
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, getDocs, collection, serverTimestamp, setDoc, Timestamp } from 'firebase/firestore';
import { ADMIN, ADULT, OTHER_ADULT, SECOND_ADMIN, STRANGER, adultDoc, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
});

const version = (db, id) => doc(db, `appVersions/${id}`);
const sent = (overrides = {}) => ({ versionCode: 120, versionName: '1.0.42', seenAt: serverTimestamp(), ...overrides });

describe('writing', () => {
  test('a member writes the version of their own phone, again at each launch', async () => {
    const db = as(env, ADULT);
    await assertSucceeds(setDoc(version(db, ADULT.memberId), sent()));
    await assertSucceeds(setDoc(version(db, ADULT.memberId), sent({ versionCode: 121, versionName: '1.0.43' })));
  });

  test('never for another member, the admin principal included', async () => {
    await assertFails(setDoc(version(as(env, ADULT), OTHER_ADULT.memberId), sent()));
    await assertFails(setDoc(version(as(env, ADMIN), ADULT.memberId), sent()));
  });

  test('only the three fields, a short name and the time of the server', async () => {
    const db = as(env, ADULT);
    await assertFails(setDoc(version(db, ADULT.memberId), { ...sent(), device: 'Pixel' }));
    await assertFails(setDoc(version(db, ADULT.memberId), sent({ versionName: 'x'.repeat(41) })));
    await assertFails(setDoc(version(db, ADULT.memberId), sent({ seenAt: Timestamp.fromMillis(0) })));
    await assertFails(setDoc(version(db, ADULT.memberId), { versionCode: 120, versionName: '1.0.42' }));
  });

  test('someone outside the family writes nothing', async () => {
    await assertFails(setDoc(version(as(env, STRANGER), 'uid-stranger'), sent()));
  });
});

describe('a member of two families (lead test, 20/12)', () => {
  // adult2 is also in family f2, under another id there.
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      await setDoc(doc(db, 'families/f2'), { name: 'Famille 2', colorIndex: 5 });
      await setDoc(doc(db, `families/f2/memberEmails/${OTHER_ADULT.email}`), { memberId: 'x9' });
      await setDoc(doc(db, 'families/f2/members/x9'), adultDoc({ ...OTHER_ADULT, memberId: 'x9' }, { householdId: 'h9' }));
    });
  });

  test('writes their version in the other family too, under who they are there', async () => {
    await assertSucceeds(setDoc(doc(as(env, OTHER_ADULT), 'families/f2/appVersions/x9'), sent()));
  });

  test('never under the id of the first family, and never by someone outside f2', async () => {
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), `families/f2/appVersions/${OTHER_ADULT.memberId}`), sent()));
    await assertFails(setDoc(doc(as(env, ADULT), `families/f2/appVersions/${ADULT.memberId}`), sent()));
  });
});

describe('reading', () => {
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(version(ctx.firestore(), ADULT.memberId), { versionCode: 120, versionName: '1.0.42', seenAt: Timestamp.fromMillis(0) });
    });
  });

  test('the admin principal reads the list', async () => {
    await assertSucceeds(getDocs(collection(as(env, ADMIN), 'appVersions')));
    await assertSucceeds(getDoc(version(as(env, ADMIN), ADULT.memberId)));
  });

  test('nobody else, not even a chef or the member', async () => {
    await assertFails(getDoc(version(as(env, SECOND_ADMIN), ADULT.memberId)));
    await assertFails(getDoc(version(as(env, ADULT), ADULT.memberId)));
    await assertFails(getDocs(collection(as(env, OTHER_ADULT), 'appVersions')));
  });

  test('nobody removes one', async () => {
    await assertFails(deleteDoc(version(as(env, ADMIN), ADULT.memberId)));
    await assertFails(deleteDoc(version(as(env, ADULT), ADULT.memberId)));
  });
});
