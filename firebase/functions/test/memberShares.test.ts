// Retirer un membre (récit 114, lot A2): everything they shared goes with them, nothing of the others.
import assert from 'node:assert/strict';
import { after, beforeEach, describe, test } from 'node:test';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { deleteSharedBy } from '../src/memberShares';

describe('what a removed member shared, against the emulator', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  const app = initializeApp({ projectId: 'demo-familia' }, 'member-shares-test');
  const db = getFirestore(app);
  after(() => deleteApp(app));
  const roots = ['recipes', 'goodNews', 'goodDeals', 'whoIsIt', 'events', 'trips', 'memberPhotos', 'capsules', 'gazetteThreads', 'gazettePosts'];

  beforeEach(async () => {
    for (const root of roots) await db.recursiveDelete(db.collection(root));
    const b = db.batch();
    // noe leaves; ines stays.
    b.set(db.doc('recipes/r1'), { title: 'Tarte', authorId: 'noe' });
    b.set(db.doc('recipes/r2'), { title: 'Soupe', authorId: 'ines' });
    b.set(db.doc('recipes/r2/comments/c1'), { text: 'Bon', authorId: 'noe' });
    b.set(db.doc('recipes/r2/comments/c2'), { text: 'Oui', authorId: 'ines' });
    b.set(db.doc('goodNews/g1'), { text: 'Bac', authorId: 'noe' });
    b.set(db.doc('goodNews/g2'), { text: 'Permis', authorId: 'ines' });
    b.set(db.doc('goodNews/g2/comments/c1'), { text: 'Bravo', authorId: 'noe' });
    b.set(db.doc('goodDeals/d1'), { kind: 'deal', authorId: 'noe' });
    b.set(db.doc('whoIsIt/w1'), { authorId: 'noe' });
    b.set(db.doc('whoIsIt/w2'), { authorId: 'ines' });
    b.set(db.doc('events/e1'), { title: 'Repas', createdBy: 'noe' });
    b.set(db.doc('events/e1/photos/noe_1'), { authorId: 'noe', slot: 1 });
    b.set(db.doc('events/e1/photos/ines_1'), { authorId: 'ines', slot: 1 });
    b.set(db.doc('events/e1/comments/c1'), { text: 'Je viens', authorId: 'noe' });
    b.set(db.doc('trips/t1'), { title: 'Corse', creatorId: 'noe' });
    b.set(db.doc('trips/t1/photos/p1'), { authorId: 'noe' });
    b.set(db.doc('trips/t1/photos/p2'), { authorId: 'ines' });
    b.set(db.doc('trips/t1/words/s1'), { text: 'Superbe', authorId: 'noe' });
    b.set(db.doc('trips/t1/words/s1/comments/c1'), { text: 'Oui !', authorId: 'ines' });
    b.set(db.doc('trips/t1/words/s2'), { text: 'Pluie', authorId: 'ines' });
    b.set(db.doc('trips/t1/words/s2/comments/c1'), { text: 'Dommage', authorId: 'noe' });
    b.set(db.doc('trips/t1/words/s2/comments/c2'), { text: 'Bof', authorId: 'ines' });
    b.set(db.doc('trips/t1/words/s2/commentMutes/noe'), { at: 1 });
    b.set(db.doc('trips/t1/films/f1'), { authorId: 'noe' });
    b.set(db.doc('trips/t1/tripFilm/voyage'), { authorId: 'noe', authorName: 'Noé', seconds: 60, storyCount: 2 });
    // La story du jour (récit 142): one they created, one of ines they added to.
    b.set(db.doc('trips/t1/stories/2027-07-12'), { authorId: 'noe', items: { noe: { name: 'Noé', photos: ['noe_1'], videos: [] } }, photoCount: 1, videoCount: 0 });
    b.set(db.doc('trips/t1/stories/2027-07-13'), {
      authorId: 'ines',
      items: { ines: { name: 'Inès', photos: ['ines_1'], videos: [] }, noe: { name: 'Noé', photos: ['noe_2'], videos: [{ id: 'v1', takenAt: null, seconds: 20 }] } },
      photoCount: 2,
      videoCount: 1,
    });
    b.set(db.doc('trips/t1/covers/_own'), { photo: 'trips/t1/cover/noe/p1', credit: 'Photo de noe', byId: 'noe' });
    b.set(db.doc('memberPhotos/noe'), { jpeg: 'x' });
    b.set(db.doc('memberPhotos/ines'), { jpeg: 'y' });
    b.set(db.doc('capsules/k1'), { authorId: 'noe' });
    // La gazette: a card of the others, with their J'aime and comments; the cards about noe.
    b.set(db.doc('gazetteThreads/help:h1'), { reactions: { noe: '💛', ines: '🎉' }, commentCount: 2 });
    b.set(db.doc('gazetteThreads/help:h1/comments/c1'), { text: 'Je peux', authorId: 'noe' });
    b.set(db.doc('gazetteThreads/help:h1/comments/c2'), { text: 'Moi aussi', authorId: 'ines' });
    b.set(db.doc('gazetteThreads/wishes:noe'), { reactions: { ines: '🔥' } });
    b.set(db.doc('gazetteThreads/wishes:noe:2026-11-25'), { reactions: { ines: '💛' } });
    b.set(db.doc('gazetteThreads/wishes:noe/comments/c1'), { text: 'Noté', authorId: 'ines' });
    b.set(db.doc('gazetteThreads/birthday:noe:2026-03-02'), { reactions: { ines: '🎉' } });
    b.set(db.doc('gazetteThreads/wishes:ines'), { reactions: { noe: '👏' } });
    b.set(db.doc('gazettePosts/p1'), { text: 'Coucou', authorId: 'noe' });
    b.set(db.doc('gazettePosts/p2'), { text: 'Bonjour', authorId: 'ines' });
    await b.commit();
  });

  const exists = async (path: string) => (await db.doc(path).get()).exists;

  test('their recipes, photos, comments, posts and profile photo go, with their folders', async () => {
    const folders: string[] = [];
    const result = await deleteSharedBy(db, 'noe', async (prefix) => { folders.push(prefix); });

    for (const gone of ['recipes/r1', 'recipes/r2/comments/c1', 'goodNews/g1', 'goodNews/g2/comments/c1', 'goodDeals/d1',
      'whoIsIt/w1', 'events/e1/photos/noe_1', 'events/e1/comments/c1', 'trips/t1/photos/p1', 'trips/t1/words/s1',
      'trips/t1/films/f1', 'trips/t1/tripFilm/voyage', 'trips/t1/stories/2027-07-12', 'trips/t1/covers/_own', 'memberPhotos/noe', 'trips/t1/words/s1/comments/c1', 'trips/t1/words/s2/comments/c1',
      'trips/t1/words/s2/commentMutes/noe', 'gazetteThreads/help:h1/comments/c1', 'gazetteThreads/wishes:noe',
      'gazetteThreads/wishes:noe/comments/c1', 'gazetteThreads/wishes:noe:2026-11-25', 'gazetteThreads/birthday:noe:2026-03-02', 'gazettePosts/p1']) {
      assert.equal(await exists(gone), false, gone);
    }
    assert.equal(result.documents, 22);
    const kept = (await db.doc('trips/t1/stories/2027-07-13').get()).data();
    assert.deepEqual(Object.keys(kept?.items ?? {}), ['ines']);
    assert.equal(kept?.photoCount, 1);
    assert.equal(kept?.videoCount, 0);
    assert.deepEqual((await db.doc('gazetteThreads/help:h1').get()).get('reactions'), { ines: '🎉' });
    assert.deepEqual((await db.doc('gazetteThreads/wishes:ines').get()).get('reactions'), {});
    assert.deepEqual(folders.sort(), ['events/e1/noe/', 'gazettePosts/noe/', 'goodNews/noe/', 'trips/t1/cover/noe/', 'trips/t1/noe/', 'trips/t1/stories/noe/', 'trips/t1/tripfilm/noe/', 'whoIsIt/noe/']);
  });

  test('what the others shared stays, and so do the events and trips they created, and their capsules', async () => {
    await deleteSharedBy(db, 'noe', async () => {});
    for (const kept of ['recipes/r2', 'recipes/r2/comments/c2', 'goodNews/g2', 'whoIsIt/w2', 'events/e1',
      'events/e1/photos/ines_1', 'trips/t1', 'trips/t1/photos/p2', 'trips/t1/words/s2', 'trips/t1/words/s2/comments/c2',
      'memberPhotos/ines', 'capsules/k1', 'gazetteThreads/help:h1', 'gazetteThreads/help:h1/comments/c2',
      'gazetteThreads/wishes:ines', 'gazettePosts/p2']) {
      assert.equal(await exists(kept), true, kept);
    }
  });

  test('a folder that fails does not stop the rest, and the failure is raised at the end', async () => {
    await assert.rejects(deleteSharedBy(db, 'noe', async (prefix) => {
      if (prefix.startsWith('goodNews/')) throw new Error('storage down');
    }), /storage down/);
    assert.equal(await exists('trips/t1/photos/p1'), false);
    assert.equal(await exists('memberPhotos/noe'), false);
  });
});
