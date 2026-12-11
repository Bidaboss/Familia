// « Notre année 2026 » dans la gazette (récit 154): one tile per family and per year, written the
// 31/12 from 6 h in Paris. Runs against the Firestore emulator. Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore as adminFirestore } from 'firebase-admin/firestore';
import { asFamily, getFirestore } from '../src/familyScope';
import { writeYearTile, YEAR_TILES, yearTileDue } from '../src/yearTile';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

// asFamily and getFirestore() use the default app, as the deployed functions do.
const app = initializeApp({ projectId: 'demo-familia' });
const db = adminFirestore(app);
after(() => deleteApp(app));

// 31 December 2026, 7 h 30 in Paris (6 h 30 UTC).
const MORNING = new Date('2026-12-31T06:30:00Z');

beforeEach(async () => {
  await db.recursiveDelete(db.collection(YEAR_TILES));
  await db.recursiveDelete(db.collection('families'));
});

describe('the day of the tile', () => {
  test('the 31/12 from 6 h in Paris, from 2026', () => {
    assert.equal(yearTileDue(MORNING), 2026);
    assert.equal(yearTileDue(new Date('2026-12-31T05:00:00Z')), 2026); // 6 h in Paris
    assert.equal(yearTileDue(new Date('2026-12-31T22:59:00Z')), 2026); // 23 h 59 in Paris
    assert.equal(yearTileDue(new Date('2027-12-31T08:00:00Z')), 2027);
  });

  test('never before 6 h, never another day, never before 2026', () => {
    assert.equal(yearTileDue(new Date('2026-12-31T04:59:00Z')), null); // 5 h 59 in Paris
    assert.equal(yearTileDue(new Date('2026-12-30T12:00:00Z')), null);
    assert.equal(yearTileDue(new Date('2026-12-31T23:30:00Z')), null); // already the 1/1 in Paris
    assert.equal(yearTileDue(new Date('2027-01-01T08:00:00Z')), null);
    assert.equal(yearTileDue(new Date('2026-12-26T08:00:00Z')), null);
    assert.equal(yearTileDue(new Date('2025-12-31T08:00:00Z')), null);
  });
});

describe('one tile per family and per year', () => {
  test('written once: the next runs of the day write nothing more', async () => {
    assert.equal(await writeYearTile(db, MORNING), 2026);
    const doc = await db.collection(YEAR_TILES).doc('2026').get();
    assert.equal(doc.get('year'), 2026);
    assert.ok(doc.get('createdAt'));
    const createdAt = doc.get('createdAt');
    assert.equal(await writeYearTile(db, new Date('2026-12-31T07:00:00Z')), null);
    assert.equal(await writeYearTile(db, new Date('2026-12-31T21:30:00Z')), null);
    const all = await db.collection(YEAR_TILES).get();
    assert.equal(all.size, 1);
    assert.ok(all.docs[0].get('createdAt').isEqual(createdAt));
  });

  test('two runs at the same time: one document, no error', async () => {
    const results = await Promise.all([writeYearTile(db, MORNING), writeYearTile(db, MORNING), writeYearTile(db, MORNING)]);
    assert.equal(results.filter((r) => r === 2026).length, 1);
    assert.equal((await db.collection(YEAR_TILES).get()).size, 1);
  });

  test('another day, nothing is read nor written', async () => {
    assert.equal(await writeYearTile(db, new Date('2026-12-30T12:00:00Z')), null);
    assert.equal(await writeYearTile(db, new Date('2026-12-31T04:00:00Z')), null);
    assert.equal((await db.collection(YEAR_TILES).get()).size, 0);
  });

  test('each family its own tile, in its own folder, never in another', async () => {
    await db.doc('families/racine').set({ name: 'Famille 1' });
    await db.doc('families/f2').set({ name: 'Famille 2' });
    await db.doc('families/f3').set({ name: 'Famille 3' });
    // As arrivalReminder runs: today's family, then each other family (familyScope.onSchedule).
    assert.equal(await writeYearTile(getFirestore(), MORNING), 2026);
    assert.equal(await asFamily('f2', () => writeYearTile(getFirestore(), MORNING)), 2026);
    assert.equal((await db.doc('yearTiles/2026').get()).exists, true);
    assert.equal((await db.doc('families/f2/yearTiles/2026').get()).exists, true);
    // f3 has not had its run yet: nothing of the others reaches it.
    assert.equal((await db.doc('families/f3/yearTiles/2026').get()).exists, false);
    // The run of f2 again, then of f3: still one tile each.
    assert.equal(await asFamily('f2', () => writeYearTile(getFirestore(), new Date('2026-12-31T07:00:00Z'))), null);
    assert.equal(await asFamily('f3', () => writeYearTile(getFirestore(), new Date('2026-12-31T07:00:00Z'))), 2026);
    assert.equal((await db.collection(YEAR_TILES).get()).size, 1);
    assert.equal((await db.collection('families/f2/yearTiles').get()).size, 1);
    assert.equal((await db.collection('families/f3/yearTiles').get()).size, 1);
    await db.recursiveDelete(db.doc('families/f2'));
    await db.recursiveDelete(db.doc('families/f3'));
  });
});
