// La gazette (récits 115, 116): the count and the 2 latest comments kept on the thread of a card,
// against the Firestore emulator. Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore, Timestamp } from 'firebase-admin/firestore';
import { commentersOf, deleteGazetteThread, deleteGazetteThreadsOfThing, lastText, refreshGazetteThread, refreshOwnCommenters } from '../src/gazetteThreads';
import { scopedFirestore } from '../src/familyScope';

const app = initializeApp({ projectId: 'demo-familia' }, 'gazette-threads');
const db = getFirestore(app);
after(async () => { await deleteApp(app); });

const thread = (id = 'post:p1') => db.collection('gazetteThreads').doc(id);

async function add(id: string, by: string, text: string, minute: number, threadId = 'post:p1') {
  await thread(threadId).collection('comments').doc(id).set({
    text, authorId: by, authorName: by, createdAt: Timestamp.fromMillis(minute * 60_000),
  });
}

beforeEach(async () => {
  await db.recursiveDelete(db.collection('gazetteThreads'));
  await db.recursiveDelete(db.collection('events'));
  await db.recursiveDelete(db.collection('recipes'));
  await db.recursiveDelete(db.collection('families'));
});

describe('the text of the card', () => {
  test('on one line, cut at 200 characters', () => {
    assert.equal(lastText('  Trop\n\nbien  '), 'Trop bien');
    assert.equal(lastText('a'.repeat(250)).length, 200);
    assert.ok(lastText('a'.repeat(250)).endsWith('…'));
  });
});

describe('count and 2 latest', () => {
  test('a new comment: the count goes up, the 2 latest are kept oldest first, the J\'aime stay', async () => {
    await thread().set({ reactions: { camille: '💛' } });
    await add('c1', 'camille', 'Un', 1);
    await add('c2', 'ines', 'Deux', 2);
    await add('c3', 'jules', 'Trois', 3);
    await refreshGazetteThread(db, 'post:p1');
    const data = (await thread().get()).data()!;
    assert.equal(data.commentCount, 3);
    assert.deepEqual(data.last.map((c: { id: string }) => c.id), ['c2', 'c3']);
    assert.equal(data.last[1].authorName, 'jules');
    assert.equal(data.last[1].text, 'Trois');
    assert.deepEqual(data.reactions, { camille: '💛' });
  });

  test('a removed comment: counted again; a thread with no J\'aime yet is made by the first comment', async () => {
    await add('c1', 'camille', 'Un', 1, 'poll:r1');
    await refreshGazetteThread(db, 'poll:r1');
    assert.equal((await thread('poll:r1').get()).get('commentCount'), 1);
    await thread('poll:r1').collection('comments').doc('c1').delete();
    await refreshGazetteThread(db, 'poll:r1');
    const data = (await thread('poll:r1').get()).data()!;
    assert.equal(data.commentCount, 0);
    assert.deepEqual(data.last, []);
  });

  test('run twice, the same; nothing written for a thread that never had anything', async () => {
    await add('c1', 'camille', 'Un', 1);
    await refreshGazetteThread(db, 'post:p1');
    await refreshGazetteThread(db, 'post:p1');
    assert.equal((await thread().get()).get('commentCount'), 1);
    await refreshGazetteThread(db, 'post:none');
    assert.equal((await thread('post:none').get()).exists, false);
  });

  test('a removed card takes its J\'aime and its comments', async () => {
    await thread().set({ reactions: { camille: '💛' } });
    await add('c1', 'camille', 'Un', 1);
    await deleteGazetteThread(db, 'post:p1');
    assert.equal((await thread().get()).exists, false);
    assert.equal((await thread().collection('comments').get()).size, 0);
  });
});

describe('a thing removed takes the threads of its cards', () => {
  const ids = async () => (await db.collection('gazetteThreads').get()).docs.map((d) => d.id).sort();

  test('a trip: every day of its album and its films, not those of another trip', async () => {
    for (const id of ['album:trips:t1:2026-07-01', 'album:trips:t1:2026-07-02', 'film:t1:f1', 'album:trips:t10:2026-07-01', 'film:t10:f1', 'recipe:r1']) {
      await thread(id).set({ reactions: { camille: '💛' } });
    }
    await add('c1', 'camille', 'Un', 1, 'album:trips:t1:2026-07-01');
    await deleteGazetteThreadsOfThing(db, { trip: 't1' });
    assert.deepEqual(await ids(), ['album:trips:t10:2026-07-01', 'film:t10:f1', 'recipe:r1']);
    assert.equal((await thread('album:trips:t1:2026-07-01').collection('comments').get()).size, 0);
  });

  test('an event: its card and its album; a recipe, a coup de main, a film: their card', async () => {
    for (const id of ['event:e1', 'album:events:e1:2026-07-01', 'event:e2', 'recipe:r1', 'poll:k1', 'film:t1:f1', 'film:t1:f2', 'post:p1', 'post:p10', 'whoisit:w1']) {
      await thread(id).set({ reactions: { camille: '💛' } });
    }
    await deleteGazetteThreadsOfThing(db, { event: 'e1' });
    await deleteGazetteThreadsOfThing(db, { recipe: 'r1' });
    await deleteGazetteThreadsOfThing(db, { poll: 'k1' });
    await deleteGazetteThreadsOfThing(db, { film: 'f1', trip: 't1' });
    await deleteGazetteThreadsOfThing(db, { post: 'p1' });
    await deleteGazetteThreadsOfThing(db, { whoIsIt: 'w1' });
    assert.deepEqual(await ids(), ['event:e2', 'film:t1:f2', 'post:p10']);
  });
});

describe('déjà commenté (récit 157): who commented, kept on the thread', () => {
  test('each author once, sorted, guests too; nothing else of the comment', () => {
    const doc = (authorId: unknown) => ({ get: () => authorId });
    assert.deepEqual(commentersOf([doc('jules'), doc('camille'), doc('jules'), doc(''), doc(3), doc('guest:u1')]), ['camille', 'guest:u1', 'jules']);
  });

  test('a card of the gazette: added with the count, gone with the last comment of its author', async () => {
    await thread().set({ reactions: { ines: '❤️' } });
    await add('c1', 'camille', 'Un', 1);
    await add('c2', 'jules', 'Deux', 2);
    await add('c3', 'camille', 'Trois', 3);
    await refreshGazetteThread(db, 'post:p1');
    assert.deepEqual((await thread().get()).get('commenterIds'), ['camille', 'jules']);
    await thread().collection('comments').doc('c1').delete();
    await refreshGazetteThread(db, 'post:p1');
    assert.deepEqual((await thread().get()).get('commenterIds'), ['camille', 'jules']);
    await thread().collection('comments').doc('c3').delete();
    await refreshGazetteThread(db, 'post:p1');
    const data = (await thread().get()).data()!;
    assert.deepEqual(data.commenterIds, ['jules']);
    assert.equal(data.commentCount, 1);
    assert.deepEqual(data.reactions, { ines: '❤️' });
  });

  test('an old thread without the list gets it at the next refresh, even with nothing new', async () => {
    await add('c1', 'camille', 'Un', 1);
    await refreshGazetteThread(db, 'post:p1');
    await thread().update({ commenterIds: FieldValue.delete() });
    await refreshGazetteThread(db, 'post:p1');
    assert.deepEqual((await thread().get()).get('commenterIds'), ['camille']);
  });

  test('an event: its own comments make the list on its thread, next to the J\'aime', async () => {
    const event = db.collection('events').doc('e1');
    await event.set({ title: 'Pique-nique' });
    await db.collection('gazetteThreads').doc('event:e1').set({ reactions: { ines: '🎉' } });
    await event.collection('comments').doc('c1').set({ text: 'Oui', authorId: 'jules', authorName: 'jules' });
    await event.collection('comments').doc('c2').set({ text: 'Moi aussi', authorId: 'camille', authorName: 'camille' });
    await refreshOwnCommenters(db, { event: 'e1' });
    const data = (await db.collection('gazetteThreads').doc('event:e1').get()).data()!;
    assert.deepEqual(data.commenterIds, ['camille', 'jules']);
    assert.deepEqual(data.reactions, { ines: '🎉' });
    assert.equal(data.commentCount, undefined);
    await event.collection('comments').doc('c2').delete();
    await refreshOwnCommenters(db, { event: 'e1' });
    assert.deepEqual((await db.collection('gazetteThreads').doc('event:e1').get()).get('commenterIds'), ['jules']);
  });

  test('a recipe without any J\'aime: its thread is made by the first comment, not before', async () => {
    const recipe = db.collection('recipes').doc('r1');
    await recipe.set({ title: 'Tarte' });
    await refreshOwnCommenters(db, { recipe: 'r1' });
    assert.equal((await db.collection('gazetteThreads').doc('recipe:r1').get()).exists, false);
    await recipe.collection('comments').doc('c1').set({ text: 'Miam', authorId: 'ines', authorName: 'ines' });
    await refreshOwnCommenters(db, { recipe: 'r1' });
    await refreshOwnCommenters(db, { recipe: 'r1' });
    assert.deepEqual((await db.collection('gazetteThreads').doc('recipe:r1').get()).data(), { commenterIds: ['ines'] });
  });

  test('an event already removed: its comments going one by one never bring its thread back', async () => {
    await db.collection('events').doc('e2').collection('comments').doc('c1').set({ text: 'Oui', authorId: 'jules', authorName: 'jules' });
    await refreshOwnCommenters(db, { event: 'e2' });
    assert.equal((await db.collection('gazetteThreads').doc('event:e2').get()).exists, false);
  });

  test('plusieurs familles (145 bis): the comments of another family stay in its own thread', async () => {
    const other = scopedFirestore(db, 'f2');
    await other.collection('events').doc('e1').set({ title: 'Goûter' });
    await other.collection('events').doc('e1').collection('comments').doc('c1').set({ text: 'Oui', authorId: 'noah', authorName: 'noah' });
    await db.collection('events').doc('e1').set({ title: 'Pique-nique' });
    await db.collection('events').doc('e1').collection('comments').doc('c1').set({ text: 'Oui', authorId: 'jules', authorName: 'jules' });
    await refreshOwnCommenters(other, { event: 'e1' });
    await refreshOwnCommenters(db, { event: 'e1' });
    assert.deepEqual((await db.doc('families/f2/gazetteThreads/event:e1').get()).get('commenterIds'), ['noah']);
    assert.deepEqual((await db.collection('gazetteThreads').doc('event:e1').get()).get('commenterIds'), ['jules']);
  });
});
