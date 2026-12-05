// « Documents » private by default (DESIGN-105): who stops reading when someone leaves the trip.
import assert from 'node:assert/strict';
import { after, beforeEach, describe, test } from 'node:test';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { readersToDrop, unshareDocuments } from '../src/documentsShared';

describe('who stops reading when someone leaves', () => {
  test('all who left but the owner of the document', () => {
    assert.deepEqual(readersToDrop(['noe', 'sam'], 'sam'), ['noe']);
    assert.deepEqual(readersToDrop(['noe'], 'lou'), ['noe']);
  });
});

describe('taking a traveller who left off the documents against the emulator', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  const app = initializeApp({ projectId: 'demo-familia' }, 'documents-unshared-test');
  const db = getFirestore(app);
  after(() => deleteApp(app));

  beforeEach(async () => {
    await db.recursiveDelete(db.collection('trips'));
    const batch = db.batch();
    batch.set(db.doc('trips/t2'), { title: 'Crète', participantIds: ['lou', 'sam'] });
    batch.set(db.doc('trips/t2/documents/d1'), { ownerId: 'lou', title: 'Billet', sharedWith: ['lou', 'sam', 'noe'] });
    batch.set(db.doc('trips/t2/documents/d2'), { ownerId: 'noe', title: 'Passeport', sharedWith: ['noe', 'lou'] });
    batch.set(db.doc('trips/t2/documents/d3'), { ownerId: 'sam', title: 'Hôtel', sharedWith: ['sam'] });
    await batch.commit();
  });

  test('the traveller who left reads none of the others; their own document stays theirs', async () => {
    assert.equal(await unshareDocuments(db, 't2', ['noe']), 1);
    assert.deepEqual((await db.doc('trips/t2/documents/d1').get()).get('sharedWith'), ['lou', 'sam']);
    assert.deepEqual((await db.doc('trips/t2/documents/d2').get()).get('sharedWith'), ['noe', 'lou']);
    assert.deepEqual((await db.doc('trips/t2/documents/d3').get()).get('sharedWith'), ['sam']);
  });

  test('nobody left: nothing changes', async () => {
    assert.equal(await unshareDocuments(db, 't2', []), 0);
  });
});
