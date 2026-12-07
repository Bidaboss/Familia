// Une personne, une fiche (récit 145): the card and photo of a member of two families stay the same
// in both; role, household and parents stay each family's own; a removal never spreads.
import assert from 'node:assert/strict';
import { after, beforeEach, describe, test } from 'node:test';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore as adminFirestore } from 'firebase-admin/firestore';
import { cardChanges, syncCard, syncPhoto } from '../src/cardSync';

describe('cardSync, without the emulator', () => {
  test('only what differs, a phone for an adult only, a field gone is removed', () => {
    assert.equal(cardChanges({ firstName: 'Sam', nickname: 'Sami' }, { firstName: 'Sam', nickname: 'Sami', profile: 'adult' }), null);
    const changes = cardChanges({ firstName: 'Sami' }, { firstName: 'Sam', phone: '0600000000', nickname: 'S', profile: 'adult', householdId: 'h9' });
    assert.equal(changes?.firstName, 'Sami');
    assert.ok(changes?.phone instanceof FieldValue);
    assert.equal('nickname' in (changes ?? {}), false);
    assert.equal('householdId' in (changes ?? {}), false);
    assert.equal(cardChanges({ firstName: 'Sami', email: 'a@example.com' }, { firstName: 'Sam', email: 'b@example.com', profile: 'adult' }), null);
    assert.equal(cardChanges({ firstName: 'Noé', phone: '0600000000' }, { firstName: 'Noé', profile: 'childWithApp' }), null);
  });
});

describe('cardSync against the emulator', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  const app = initializeApp({ projectId: 'demo-familia' }, 'cardSync');
  const db = adminFirestore(app);
  after(() => deleteApp(app));

  beforeEach(async () => {
    for (const c of ['families', 'members', 'memberPhotos']) await db.recursiveDelete(db.collection(c));
    await db.doc('families/racine').set({ name: 'Famille 1' });
    await db.doc('families/f2').set({ name: 'Famille 2' });
    await db.doc('families/f3').set({ name: 'Famille 3' });
    await db.doc('members/sam').set({ firstName: 'Sam', profile: 'adult', householdId: 'h1' });
    await db.doc('families/f2/members/sam').set({ firstName: 'Sam', profile: 'adult', householdId: 'h7' });
    await db.doc('families/f3/members/ali').set({ firstName: 'Ali', profile: 'adult', householdId: 'h3' });
  });

  test('a new first name in f2 reaches the family of today, not a family Sam is not in', async () => {
    const edited = { firstName: 'Sami', nickname: 'Le grand', profile: 'adult', householdId: 'h7' };
    await db.doc('families/f2/members/sam').set(edited);
    const written = await syncCard('f2', 'sam', edited, db);
    assert.equal(written, 1);
    const root = (await db.doc('members/sam').get()).data();
    assert.equal(root?.firstName, 'Sami');
    assert.equal(root?.nickname, undefined);
    assert.equal(root?.householdId, 'h1');
    assert.equal((await db.doc('families/f3/members/sam').get()).exists, false);
    // The twin of the family of today then finds nothing to copy back.
    assert.equal(await syncCard('racine', 'sam', root ?? {}, db), 0);
  });

  test('a new photo reaches the other family once; a photo removed with its member stays elsewhere', async () => {
    const jpeg = Buffer.from([1, 2, 3]);
    await db.doc('memberPhotos/sam').set({ jpeg });
    assert.equal(await syncPhoto('racine', 'sam', jpeg, db), 1);
    assert.deepEqual(Buffer.from((await db.doc('families/f2/memberPhotos/sam').get()).get('jpeg')), jpeg);
    assert.equal(await syncPhoto('f2', 'sam', jpeg, db), 0);
    assert.equal((await db.doc('families/f3/memberPhotos/sam').get()).exists, false);

    await db.doc('members/sam').delete();
    assert.equal(await syncPhoto('racine', 'sam', null, db), 0);
    assert.equal((await db.doc('families/f2/memberPhotos/sam').get()).exists, true);
  });

  test('a photo removed by its member is removed in the other family too', async () => {
    await db.doc('families/f2/memberPhotos/sam').set({ jpeg: Buffer.from([1]) });
    assert.equal(await syncPhoto('racine', 'sam', null, db), 1);
    assert.equal((await db.doc('families/f2/memberPhotos/sam').get()).exists, false);
  });
});
