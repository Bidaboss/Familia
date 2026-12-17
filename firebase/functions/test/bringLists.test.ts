// « À apporter » dans la gazette (récit 155): bringLists/{eventId} follows the lines of an event.
// Runs against the Firestore emulator. Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore as adminFirestore, Timestamp } from 'firebase-admin/firestore';
import { asFamily, getFirestore } from '../src/familyScope';
import { BRING_LISTS, moveBringList, syncBringList } from '../src/bringLists';
import { deleteEventAnswers, releaseBringOf } from '../src/store';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

// asFamily and getFirestore() use the default app, as the deployed functions do.
const app = initializeApp({ projectId: 'demo-familia' });
const db = adminFirestore(app);
after(() => deleteApp(app));

const event = { title: 'Raclette', date: '2026-12-26', authorId: 'camille', authorName: 'Camille' };

function line(label: string, createdAt: number, extra: Record<string, unknown> = {}) {
  return { label, authorId: 'camille', takerId: null, takerName: null, createdAt: Timestamp.fromMillis(createdAt), updatedAt: Timestamp.fromMillis(createdAt), ...extra };
}

beforeEach(async () => {
  await db.recursiveDelete(db.collection('events'));
  await db.recursiveDelete(db.collection(BRING_LISTS));
  await db.recursiveDelete(db.collection('families'));
  await db.doc('events/e1').set(event);
});

describe('the list of an event', () => {
  test('is born with the first line and counts what is taken', async () => {
    await db.doc('events/e1/bring/b1').set(line('Le pain', 2000));
    await db.doc('events/e1/bring/b2').set(line('Le fromage', 1000, { takerId: 'ines', takerName: 'Inès' }));
    await db.doc('events/e1/bring/b3').set(line('Les boissons', 3000, { many: true, takerIds: [] }));
    await syncBringList(db, 'e1');
    const list = await db.doc(`${BRING_LISTS}/e1`).get();
    assert.equal(list.get('date'), '2026-12-26');
    assert.equal(list.get('lines'), 3);
    assert.equal(list.get('taken'), 1);
    assert.equal((list.get('firstAt') as Timestamp).toMillis(), 1000);
  });

  test('a line « plusieurs possibles » counts as taken from its first taker', async () => {
    await db.doc('events/e1/bring/b1').set(line('Les boissons', 1000, { many: true, takerIds: ['ines'] }));
    await syncBringList(db, 'e1');
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).get('taken'), 1);
  });

  test('keeps its first time while it lives, and goes with its last line', async () => {
    await db.doc('events/e1/bring/b1').set(line('Le pain', 5000));
    await syncBringList(db, 'e1');
    await db.doc('events/e1/bring/b0').set(line('Le vin', 9000));
    await db.doc('events/e1/bring/b1').delete();
    await syncBringList(db, 'e1');
    assert.equal(((await db.doc(`${BRING_LISTS}/e1`).get()).get('firstAt') as Timestamp).toMillis(), 5000);
    await db.doc('events/e1/bring/b0').delete();
    await syncBringList(db, 'e1');
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).exists, false);
  });

  test('follows the event to its new day, and leaves with it', async () => {
    await db.doc('events/e1/bring/b1').set(line('Le pain', 1000));
    await syncBringList(db, 'e1');
    await moveBringList(db, 'e1', '2026-12-26', '2026-12-27');
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).get('date'), '2026-12-27');
    await deleteEventAnswers(db, 'e1');
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).exists, false);
  });

  test('an event without a list gets none when it moves', async () => {
    await moveBringList(db, 'e1', '2026-12-26', '2026-12-27');
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).exists, false);
  });
});

describe('another family', () => {
  test('keeps its list in its own folder, never in today\'s family', async () => {
    await db.doc('families/f2').set({ name: 'Famille 2' });
    await db.doc('families/f2/events/e1').set(event);
    await db.doc('families/f2/events/e1/bring/b1').set(line('Le pain', 1000));
    await asFamily('f2', () => syncBringList(getFirestore(), 'e1'));
    assert.equal((await db.doc(`families/f2/${BRING_LISTS}/e1`).get()).get('lines'), 1);
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).exists, false);
  });
});

describe('a member who leaves', () => {
  test('leaves the takers of « plusieurs possibles », in their family only', async () => {
    await db.doc('events/e1/bring/b1').set(line('Les boissons', 1000, { many: true, takerIds: ['ines', 'camille'] }));
    await db.doc('families/f2').set({ name: 'Famille 2' });
    await db.doc('families/f2/events/e1/bring/b1').set(line('Les boissons', 1000, { many: true, takerIds: ['ines'] }));
    await releaseBringOf(db, 'ines');
    assert.deepEqual((await db.doc('events/e1/bring/b1').get()).get('takerIds'), ['camille']);
    assert.deepEqual((await db.doc('families/f2/events/e1/bring/b1').get()).get('takerIds'), ['ines']);
  });
});
