import assert from 'node:assert/strict';
import { after, beforeEach, describe, test } from 'node:test';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
import { albumAccess } from '../src/albumIndex';
import { familyMembers } from '../src/audience';
import { startBirthdays } from '../src/birthdayWishes';
import { membersWithApp } from '../src/defis';
import { sendBirthdayGiftReminders } from '../src/gifts';
import { Notice } from '../src/logic';
import { deliver } from '../src/prefs';
import { loadWeek, sendWeeklyRecap } from '../src/recap';
import { migrateToSingleList } from '../src/singleList';
import { giveYearSouvenirs } from '../src/souvenirs';
import { Sender } from '../src/store';
import { scopedFirestore } from '../src/familyScope';
import { writeTaleEnd } from '../src/tales';
import { realMembers } from '../src/testHousehold';
import { revealEarlyIfAllAnswered } from '../src/whoIsItReveal';

// AUDIT-2 (22/12): the member « Contrôle » of the foyer de test is never told anything, and nothing
// waits for them nor counts them.
describe('le foyer de test, against the emulator', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  const app = initializeApp({ projectId: 'demo-familia' }, 'test-household-test');
  const db = getFirestore(app);
  after(() => deleteApp(app));
  const now = new Date('2026-12-20T12:00:00Z'); // A Sunday, 13 h in Paris.

  function fakeSender() {
    const sent: string[] = [];
    const send: Sender = async (token) => {
      sent.push(token);
      return 'ok';
    };
    return { sent, send };
  }

  async function seed(root = db) {
    const batch = db.batch();
    batch.set(root.doc('households/h1'), { name: 'Foyer 1' });
    batch.set(root.doc('households/hTest'), { name: 'Foyer de test', isTest: true });
    for (const [id, householdId] of [['camille', 'h1'], ['ines', 'h1'], ['controle', 'hTest']]) {
      batch.set(root.doc(`members/${id}`), { firstName: id, profile: 'adult', householdId, parentIds: [], uid: `u-${id}`, birthDate: '1990-12-20' });
      batch.set(root.doc(`members/${id}/devices/token-${id}`), { updatedAt: now });
    }
    await batch.commit();
  }

  beforeEach(async () => {
    for (const c of await db.listCollections()) await db.recursiveDelete(c);
    await seed();
  });

  test('realMembers leaves them out', async () => {
    assert.deepEqual((await realMembers(db)).map((m) => m.id), ['camille', 'ines']);
    assert.deepEqual((await familyMembers(db)).map((m) => m.id), ['camille', 'ines']);
  });

  test('a member without a foyer stays, and so does everyone when no foyer is marked', async () => {
    await db.doc('members/sam').set({ firstName: 'Sam', profile: 'adult', householdId: null });
    assert.deepEqual((await realMembers(db)).map((m) => m.id), ['camille', 'ines', 'sam']);
    await db.doc('households/hTest').update({ isTest: false });
    assert.equal((await realMembers(db)).length, 4);
  });

  test('no notice reaches them, whoever sends it', async () => {
    const { sent, send } = fakeSender();
    const notice: Notice = { channel: 'comments', title: 'Bonjour', body: 'Un mot' };
    assert.equal(await deliver(db, send, ['controle', 'camille'], notice, now), 1);
    assert.deepEqual(sent, ['token-camille']);
    assert.equal(await deliver(db, send, ['controle'], notice, now), 0);
  });

  test('nothing is held for them at night either', async () => {
    const { sent, send } = fakeSender();
    await deliver(db, send, ['controle', 'camille'], { channel: 'comments', title: 'Bonjour', body: 'Un mot' }, new Date('2026-12-20T22:30:00Z'));
    assert.deepEqual(sent, []);
    const held: string[] = [];
    for (const c of await db.listCollections()) held.push(...(await c.get()).docs.filter((d) => JSON.stringify(d.data()).includes('Bonjour')).map((d) => `${d.id} ${JSON.stringify(d.data())}`));
    assert.equal(held.length > 0, true);
    assert.equal(held.some((h) => h.includes('controle')), false);
  });

  test('another family has its own foyer de test', async () => {
    const other = scopedFirestore(db, 'f2');
    await seed(other);
    await db.doc('households/hTest').update({ isTest: false });
    assert.equal((await realMembers(db)).length, 3);
    assert.deepEqual((await realMembers(other)).map((m) => m.id), ['camille', 'ines']);
  });

  test('their birthday is neither wished nor announced', async () => {
    const { sent, send } = fakeSender();
    assert.deepEqual((await startBirthdays(db, send, now)).sort(), ['camille', 'ines']);
    assert.equal(sent.includes('token-controle'), false);
    assert.equal((await loadWeek(db, now)).family.birthdays, 2);
  });

  test('nobody is reminded to find them a birthday gift', async () => {
    for (const id of ['camille', 'ines']) await db.doc(`members/${id}`).update({ birthDate: null });
    const { sent, send } = fakeSender();
    const threeWeeksBefore = new Date('2026-11-29T09:00:00Z');
    assert.equal(await sendBirthdayGiftReminders(db, send, threeWeeksBefore), 0);
    await db.doc('members/ines').update({ birthDate: '1990-12-20' });
    await sendBirthdayGiftReminders(db, send, threeWeeksBefore);
    assert.deepEqual(sent, ['token-camille']);
  });

  test('the recap of Sunday counts only the family', async () => {
    const { send } = fakeSender();
    assert.equal(await sendWeeklyRecap(db, send, now), 2);
  });

  test('no souvenir of the first year', async () => {
    const { send } = fakeSender();
    const later = new Date(Date.now() + 400 * 24 * 3600 * 1000);
    assert.deepEqual((await giveYearSouvenirs(db, send, later)).sort(), ['camille', 'ines']);
  });

  test('the défi does not wait for them', async () => {
    assert.deepEqual((await membersWithApp(db)).sort(), ['camille', 'ines']);
  });

  test('« Qui est-ce ? » reveals once the family answered', async () => {
    await db.doc('whoIsIt/p1').set({ authorId: 'camille', revealEarly: true, revealAt: Timestamp.fromDate(new Date('2026-12-25T17:00:00Z')), guessers: ['ines'] });
    assert.equal(await revealEarlyIfAllAnswered(db, 'p1', now), true);
  });

  test('the vote of the story opens once the family wrote its ends', async () => {
    const { send } = fakeSender();
    await db.doc('tales/t1').set({ status: 'ending', authorId: 'camille', lines: [], endsCount: 1 });
    await db.doc('taleEnds/t1').set({ ends: { camille: { text: 'Fin.', key: 'k1' } }, votes: {} });
    await writeTaleEnd(db, send, { memberId: 'ines' } as never, 't1', 'Ils rentrent tous à la maison.', null, now);
    assert.equal((await db.doc('tales/t1').get()).get('status'), 'voting');
  });

  test('the photos of a trip the whole family follows still move, without them among its followers', async () => {
    await db.doc('trips/t1').set({ title: 'Lac', readerIds: ['camille', 'ines'] });
    assert.equal((await albumAccess(db, 'trips:t1')).movable, true);
    await db.doc('trips/t2').set({ title: 'Surprise', readerIds: ['camille'] });
    assert.equal((await albumAccess(db, 'trips:t2')).movable, false);
  });

  test('an old list is still copied when only they could not read it', async () => {
    await db.doc('giftLists/l1').set({ kind: 'surprise', beneficiaryId: 'camille', viewerIds: ['ines'], creatorId: 'ines', creatorName: 'Inès', revealed: false });
    await db.doc('giftLists/l1/items/i1').set({ title: 'Un livre' });
    assert.equal(await migrateToSingleList(db), 1);
  });
});
