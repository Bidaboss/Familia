// Entraide is gone (récit 129 bis): its data goes once, and only its data.
// Runs against the Firestore emulator (npm run test:functions in firebase/). Fictional data only.
import { after, beforeEach, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { ENTRAIDE_PURGE_MARKER, purgeEntraideOnce } from '../src/entraidePurge';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

const app = initializeApp({ projectId: 'demo-familia' }, 'entraide-purge-test');
const db = getFirestore(app);
after(() => deleteApp(app));

const NOW = new Date('2026-12-01T08:00:00Z');

beforeEach(async () => {
  for (const c of ['helpRequests', 'goodDeals', 'lendItems', 'lendLoans', 'gazetteThreads', 'config', 'polls', 'souvenirs', 'tree']) {
    await db.recursiveDelete(db.collection(c));
  }
});

test('the coups de main, bons plans, things to lend and loans go once, with their cards and photos', async () => {
  await db.doc('helpRequests/h1').set({ title: 'Un trajet', status: 'open' });
  await db.doc('helpRequests/h1/replies/m2').set({ answer: 'no' });
  await db.doc('helpRequests/h2').set({ title: 'Une garde', status: 'taken' });
  await db.doc('goodDeals/d1').set({ title: 'Soldes', kind: 'deal' });
  await db.doc('lendItems/i1').set({ name: 'Perceuse', ownerId: 'm1' });
  await db.doc('lendLoans/i1').set({ status: 'asked', borrowerId: 'm2' });
  await db.doc('gazetteThreads/help:h1').set({ reactions: { m2: true } });
  await db.doc('gazetteThreads/help:h1/comments/c1').set({ text: 'Je peux' });
  await db.doc('gazetteThreads/deal:d1').set({ reactions: {} });
  await db.doc('gazetteThreads/poll:p1').set({ reactions: {} });
  await db.doc('polls/p1').set({ kind: 'help' });
  await db.doc('souvenirs/m1').set({ helpGiven5: true });
  await db.doc('tree/f1').set({ leaves: 12 });
  const prefixes: string[] = [];
  const removePrefix = async (prefix: string) => {
    prefixes.push(prefix);
    return 1;
  };

  const done = await purgeEntraideOnce(db, removePrefix, NOW);
  assert.deepEqual(done, { helpRequests: 2, goodDeals: 1, lendItems: 1, lendLoans: 1, threads: 2, files: 3 });
  for (const c of ['helpRequests', 'goodDeals', 'lendItems', 'lendLoans', 'helpRequests/h1/replies', 'gazetteThreads/help:h1/comments']) {
    assert.equal((await db.collection(c).get()).size, 0, c);
  }
  assert.deepEqual(prefixes, ['helpRequests/', 'goodDeals/', 'lendItems/']);
  // The new coup de main by sondage, its card, the souvenirs and the tree stay.
  for (const path of ['gazetteThreads/poll:p1', 'polls/p1', 'souvenirs/m1', 'tree/f1']) {
    assert.equal((await db.doc(path).get()).exists, true, path);
  }
  assert.equal((await db.doc(ENTRAIDE_PURGE_MARKER).get()).get('helpRequests'), 2);

  // A second run does nothing.
  await db.doc('goodDeals/d2').set({ title: 'Après' });
  assert.equal(await purgeEntraideOnce(db, removePrefix, NOW), null);
  assert.equal((await db.doc('goodDeals/d2').get()).exists, true);
  assert.equal(prefixes.length, 3);
});
