// Souvenirs (PRD, récit 34), against the Firestore emulator. Fictional family only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { Notice } from '../src/logic';
import {
  countGesture, deleteSouvenirsOf, giveSouvenir, giveYearSouvenirs, SOUVENIRS, souvenirMark,
} from '../src/souvenirs';
import { Sender } from '../src/store';

describe('the list', () => {
  test('keys are unique, and a counted souvenir has its threshold', () => {
    assert.equal(new Set(SOUVENIRS.map((s) => s.key)).size, SOUVENIRS.length);
    assert.ok(SOUVENIRS.every((s) => (s.counter === undefined) === (s.threshold === undefined)));
  });
});

describe('against the emulator', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  const app = initializeApp({ projectId: 'demo-familia' }, 'souvenirs-test');
  const db = getFirestore(app);
  after(() => deleteApp(app));
  const now = new Date('2026-12-01T17:00:00Z');

  function fakeSender() {
    const sent: { token: string; notice: Notice }[] = [];
    const send: Sender = async (token, notice) => {
      sent.push({ token, notice });
      return 'ok';
    };
    return { sent, send };
  }

  beforeEach(async () => {
    for (const c of ['members', 'souvenirCounters', 'souvenirMarks', 'helpRequests']) await db.recursiveDelete(db.collection(c));
    const batch = db.batch();
    for (const [id, profile] of [['camille', 'adult'], ['ines', 'adult'], ['lou', 'childWithoutApp']]) {
      batch.set(db.doc(`members/${id}`), { firstName: id, profile, parentIds: [] });
      batch.set(db.doc(`members/${id}/devices/token-${id}`), { updatedAt: now });
    }
    batch.set(db.doc('members/ines/settings/notifications'), { souvenirs: false });
    await batch.commit();
  });

  test('a souvenir is given once, public (récit 114), and its member is told once', async () => {
    const { sent, send } = fakeSender();
    assert.equal(await giveSouvenir(db, send, 'camille', 'firstGoodNews', now), true);
    assert.equal(await giveSouvenir(db, send, 'camille', 'firstGoodNews', now), false);
    const s = await db.doc('members/camille/souvenirs/firstGoodNews').get();
    assert.equal(s.get('shown'), true);
    assert.deepEqual(sent.map((x) => x.token), ['token-camille']);
    assert.equal(sent[0].notice.channel, 'souvenirs');
    assert.equal(sent[0].notice.souvenirKey, 'firstGoodNews');
  });

  test('nobody is told when the member turned it off or has no app, but the souvenir is kept', async () => {
    const { sent, send } = fakeSender();
    assert.equal(await giveSouvenir(db, send, 'ines', 'firstArrival', now), true);
    assert.equal(await giveSouvenir(db, send, 'lou', 'firstArrival', now), true);
    assert.deepEqual(sent, []);
    assert.equal((await db.doc('members/lou/souvenirs/firstArrival').get()).exists, true);
  });

  test('a counted gesture counts once, and the souvenir comes at its threshold', async () => {
    const { send } = fakeSender();
    for (let i = 1; i <= 9; i++) await countGesture(db, send, 'camille', 'reactions', souvenirMark.reaction(`n${i}`, 'camille'), now);
    assert.deepEqual(await countGesture(db, send, 'camille', 'reactions', souvenirMark.reaction('n9', 'camille'), now), []);
    assert.equal((await db.doc('members/camille/souvenirs/reactions10').get()).exists, false);
    assert.deepEqual(await countGesture(db, send, 'camille', 'reactions', souvenirMark.reaction('n10', 'camille'), now), ['reactions10']);
    assert.equal((await db.doc('souvenirCounters/camille').get()).get('reactions'), 10);
  });

  test('a year after the member was added, « Un an dans Familia »', async () => {
    const { send } = fakeSender();
    assert.deepEqual(await giveYearSouvenirs(db, send, new Date()), []);
    const inAYear = new Date(Date.now() + 366 * 24 * 3600 * 1000);
    assert.deepEqual((await giveYearSouvenirs(db, send, inAYear)).sort(), ['camille', 'ines', 'lou']);
    assert.deepEqual(await giveYearSouvenirs(db, send, inAYear), []);
  });

  test('a member removed takes their souvenirs, counters and gesture marks (EXPERT-1)', async () => {
    const { send } = fakeSender();
    await giveSouvenir(db, send, 'camille', 'firstGoodNews', now);
    await countGesture(db, send, 'camille', 'reactions', 'reaction-n1-camille', now);
    await countGesture(db, send, 'ines', 'reactions', 'reaction-n1-ines', now);
    assert.equal((await db.doc('souvenirMarks/reaction-n1-camille').get()).exists, true);
    await deleteSouvenirsOf(db, 'camille');
    assert.equal((await db.collection('members/camille/souvenirs').get()).size, 0);
    assert.equal((await db.doc('souvenirCounters/camille').get()).exists, false);
    assert.equal((await db.collection('souvenirMarks').where('memberId', '==', 'camille').get()).size, 0);
    assert.equal((await db.doc('souvenirMarks/reaction-n1-ines').get()).exists, true);
  });
});
