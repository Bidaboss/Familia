// Plusieurs familles (F10, 21/12): a member of two families gets one night and one count of the
// hour (règle du 06/12, « comptés ensemble »): quietQueue and notifyLog stay at the root.
import assert from 'node:assert/strict';
import { after, before, beforeEach, describe, test } from 'node:test';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore as adminFirestore } from 'firebase-admin/firestore';
import { asFamily, scopedFirestore, servedFamily } from '../src/familyScope';
import { Notice } from '../src/logic';
import { capBursts, deleteQuietQueueOf, deliver, nightFamily, sendHeldNotices } from '../src/prefs';
import { Sender } from '../src/store';

describe('the night of a member of two families, without the emulator', () => {
  const names = new Map([['f2', 'Famille 2'], ['f3', 'Famille 3']]);

  test('a night of today\'s family and another goes as today\'s, the other items named', () => {
    const { fid, items } = nightFamily<Notice>([
      { channel: 'goodNews', title: 'Bonne nouvelle', body: 'a', heldAt: 'x' },
      { channel: 'comments', title: 'Sam a commenté', body: 'b', heldIn: 'f2', heldAt: 'x' },
    ], names);
    assert.equal(fid, 'racine');
    assert.deepEqual(items.map((n) => n.title), ['Bonne nouvelle', 'Famille 2 · Sam a commenté']);
    assert.ok(items.every((n) => !('heldIn' in n) && !('heldAt' in n)));
  });

  test('a night of one other family goes as that family, the titles untouched', () => {
    const { fid, items } = nightFamily<Notice>([{ channel: 'comments', title: 'Sam a commenté', body: 'b', heldIn: 'f2' }], names);
    assert.equal(fid, 'f2');
    assert.equal(items[0].title, 'Sam a commenté');
  });
});

describe('the night and the hour of a member of two families, against the emulator', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  // asFamily uses the default app, as the deployed functions do.
  const app = initializeApp({ projectId: 'demo-familia' });
  const db = adminFirestore(app);
  const f2 = scopedFirestore(db, 'f2');
  after(() => deleteApp(app));
  before(() => capBursts());
  after(() => capBursts(false));
  const night = new Date('2026-11-23T22:30:00Z'); // 23 h 30 in Paris.
  const morning = new Date('2026-11-24T07:00:00Z'); // 8 h.
  const afternoon = new Date('2026-11-24T13:00:00Z');

  /** Records each send with the family being served when it went. */
  function fakeSender() {
    const sent: { token: string; notice: Notice; family: string }[] = [];
    const send: Sender = async (token, notice) => {
      sent.push({ token, notice, family: servedFamily()?.fid ?? 'racine' });
      return 'ok';
    };
    return { sent, send };
  }

  beforeEach(async () => {
    for (const c of ['families', 'members', 'quietQueue', 'notifyLog', 'burstQueue']) await db.recursiveDelete(db.collection(c));
    await db.doc('families/racine').set({ name: 'Famille 1' });
    await db.doc('families/f2').set({ name: 'Famille 2' });
    // Lou is in both families (same id, same address), with this phone registered in each (F9).
    for (const where of [db, f2]) {
      await where.doc('members/lou').set({ firstName: 'Lou', email: 'lou@example.com', profile: 'adult', parentIds: [] });
      await where.doc('members/lou/devices/token-lou').set({ updatedAt: night });
    }
  });

  const news: Notice = { channel: 'goodNews', title: 'Bonne nouvelle', body: 'Code !' };
  const comment: Notice = { channel: 'comments', title: 'Sam a commenté', body: 'Bravo' };

  test('the night of both families waits in one queue at the root, and goes out as one notice', async () => {
    const { sent, send } = fakeSender();
    await deliver(db, send, ['lou'], news, night);
    await asFamily('f2', () => deliver(f2, send, ['lou'], comment, night));
    assert.equal(sent.length, 0);
    const items = (await db.doc('quietQueue/lou').get()).get('items') as { heldIn?: string }[];
    assert.deepEqual(items.map((n) => n.heldIn ?? null), [null, 'f2']);
    assert.equal((await f2.doc('quietQueue/lou').get()).exists, false);

    // The run of the other family sends nothing: the root sends it all.
    assert.equal(await asFamily('f2', () => sendHeldNotices(f2, send, morning)), 0);
    assert.equal(await sendHeldNotices(db, send, morning), 1);
    assert.equal(sent.length, 1);
    assert.equal(sent[0].family, 'racine');
    assert.equal(sent[0].notice.body, '2 notifications\u00a0: Bonne nouvelle · Famille 2 · Sam a commenté');
    assert.equal((await db.doc('quietQueue/lou').get()).exists, false);
  });

  test('the same id for two different people never mixes their nights (C1 du renfort)', async () => {
    const { sent, send } = fakeSender();
    await f2.doc('members/lou').set({ email: 'autre@example.com' }, { merge: true });
    await deliver(db, send, ['lou'], news, night);
    await asFamily('f2', () => deliver(f2, send, ['lou'], comment, night));
    assert.equal(await sendHeldNotices(db, send, morning), 2);
    assert.deepEqual(sent.map((s) => [s.family, s.notice.title]).sort(), [['f2', 'Sam a commenté'], ['racine', 'Bonne nouvelle']]);
  });

  test('a night of the other family only goes out as that family, to its phones', async () => {
    const { sent, send } = fakeSender();
    await asFamily('f2', () => deliver(f2, send, ['lou'], comment, night));
    await db.doc('members/lou/devices/token-lou').delete();
    assert.equal(await sendHeldNotices(db, send, morning), 1);
    assert.deepEqual(sent.map((s) => [s.token, s.family, s.notice.title]), [['token-lou', 'f2', 'Sam a commenté']]);
  });

  test('what a family folder still held from before 21/12 goes out with that family\'s run', async () => {
    const { sent, send } = fakeSender();
    await f2.doc('quietQueue/lou').set({ items: [{ ...comment, heldAt: night.toISOString() }] });
    assert.equal(await asFamily('f2', () => sendHeldNotices(f2, send, morning)), 1);
    assert.equal(sent[0].family, 'f2');
    assert.equal((await f2.doc('quietQueue/lou').get()).exists, false);
  });

  test('the two families share the 3 notices of the hour', async () => {
    const { sent, send } = fakeSender();
    await deliver(db, send, ['lou'], news, afternoon);
    await deliver(db, send, ['lou'], { ...news, title: 'Deux' }, afternoon);
    await asFamily('f2', () => deliver(f2, send, ['lou'], comment, afternoon));
    assert.equal(sent.length, 3);
    await asFamily('f2', () => deliver(f2, send, ['lou'], { ...comment, title: 'Quatre' }, afternoon));
    assert.equal(sent.length, 3);
    assert.equal(((await db.doc('notifyLog/lou').get()).get('at') as string[]).length, 3);
    assert.equal((await f2.doc('notifyLog/lou').get()).exists, false);
    assert.equal(((await f2.doc('burstQueue/lou').get()).get('items') as unknown[]).length, 1);
  });

  test('leaving one family takes only the night held for it', async () => {
    const send = fakeSender().send;
    await deliver(db, send, ['lou'], news, night);
    await asFamily('f2', () => deliver(f2, send, ['lou'], comment, night));
    await deliver(db, send, ['lou'], news, afternoon);
    await asFamily('f2', () => deleteQuietQueueOf(f2, 'lou'));
    const items = (await db.doc('quietQueue/lou').get()).get('items') as { title: string }[];
    assert.deepEqual(items.map((n) => n.title), ['Bonne nouvelle']);
    assert.equal((await db.doc('notifyLog/lou').get()).exists, true);
    await deleteQuietQueueOf(db, 'lou');
    assert.equal((await db.doc('quietQueue/lou').get()).exists, false);
  });
});
