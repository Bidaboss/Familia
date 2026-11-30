// The question of the week is gone (l'admin, 30/11): its data goes once, and only its data.
// Runs against the Firestore emulator (npm run test:functions in firebase/). Fictional data only.
import { after, beforeEach, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { purgeWeeklyQuestionsOnce, WEEKLY_PURGE_MARKER } from '../src/weeklyQuestionPurge';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

const app = initializeApp({ projectId: 'demo-familia' }, 'weekly-purge-test');
const db = getFirestore(app);
after(() => deleteApp(app));

const NOW = new Date('2026-12-01T08:00:00Z');

beforeEach(async () => {
  for (const c of ['weeklyQuestions', 'gazetteThreads', 'engagementDigests', 'config', 'souvenirs', 'polls']) {
    await db.recursiveDelete(db.collection(c));
  }
});

test('the questions, their answers, their cards and photos go once; the rest stays', async () => {
  await db.doc('weeklyQuestions/2026-11-30').set({ weekId: '2026-11-30', text: 'Ton plat préféré ?', answerCount: 1 });
  await db.doc('weeklyQuestions/2026-11-30/answers/m1').set({ text: 'Les crêpes', skipped: false, photoId: 'p1' });
  await db.doc('gazetteThreads/weekly:2026-11-30').set({ reactions: { m2: true } });
  await db.doc('gazetteThreads/weekly:2026-11-30/comments/c1').set({ text: 'Miam' });
  await db.doc('gazetteThreads/poll:x1').set({ reactions: {} });
  await db.doc('engagementDigests/m1').set({ pending: true, weekly: '2026-11-30', souvenirs: ['firstGoodNews'] });
  await db.doc('engagementDigests/m2').set({ pending: false, weekly: null });
  await db.doc('souvenirs/m1').set({ firstWeeklyAnswer: true });
  await db.doc('polls/x1').set({ kind: 'help' });
  const prefixes: string[] = [];
  const removePrefix = async (prefix: string) => {
    prefixes.push(prefix);
    return 2;
  };

  const done = await purgeWeeklyQuestionsOnce(db, removePrefix, NOW);
  assert.deepEqual(done, { questions: 1, threads: 1, files: 2, digests: 1 });
  assert.equal((await db.collection('weeklyQuestions').get()).size, 0);
  assert.equal((await db.collection('weeklyQuestions/2026-11-30/answers').get()).size, 0);
  assert.equal((await db.doc('gazetteThreads/weekly:2026-11-30').get()).exists, false);
  assert.equal((await db.collection('gazetteThreads/weekly:2026-11-30/comments').get()).size, 0);
  assert.deepEqual(prefixes, ['weeklyQuestions/']);
  const digest = (await db.doc('engagementDigests/m1').get()).data();
  assert.equal(digest?.weekly, null);
  assert.deepEqual(digest?.souvenirs, ['firstGoodNews']);
  assert.equal(digest?.pending, true);
  // Nothing else is touched: the coup de main by sondage, its card, the souvenirs.
  assert.equal((await db.doc('gazetteThreads/poll:x1').get()).exists, true);
  assert.equal((await db.doc('polls/x1').get()).exists, true);
  assert.equal((await db.doc('souvenirs/m1').get()).exists, true);
  assert.equal((await db.doc(WEEKLY_PURGE_MARKER).get()).get('questions'), 1);

  // A second run does nothing, even if a question came back.
  await db.doc('weeklyQuestions/2026-12-07').set({ weekId: '2026-12-07' });
  assert.equal(await purgeWeeklyQuestionsOnce(db, removePrefix, NOW), null);
  assert.equal((await db.doc('weeklyQuestions/2026-12-07').get()).exists, true);
  assert.deepEqual(prefixes, ['weeklyQuestions/']);
});
