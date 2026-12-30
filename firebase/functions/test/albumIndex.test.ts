// Albums v2 (récit 130, PR 1): the index of the photos and the documents of the albums. Runs
// against the Firestore emulator (npm run test:functions in firebase/). Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
import {
  addLine, albumAccess, gatherWhoIsIt, albumRecordLine, keyOfLine, momentsKey, onAlbumAccessChanged, onLineWritten, onTripChangedForAlbums,
  parseAlbumKey, postLines, refreshAlbum, isWhoIsItRevealed, removeGrimaceCopies, removeLinesOf, removePostPhoto, revealWhoIsItIfDue, sendBackMovedPhotos, whoIsItLine,
  wholeFamily,
} from '../src/albumIndex';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

const app = initializeApp({ projectId: 'demo-familia' }, 'album-index-test');
const db = getFirestore(app);

after(() => deleteApp(app));

/** 20/11/2026 at 10 h in Paris, and 30/11/2026 at 23 h 30 UTC (already 1/12 in Paris). */
const NOV = Timestamp.fromDate(new Date('2026-11-20T09:00:00Z'));
const LATE_NOV = Timestamp.fromDate(new Date('2026-11-30T23:30:00Z'));
const NOW = new Date('2026-12-01T12:00:00Z');

async function clear() {
  for (const c of ['albumPhotos', 'albums', 'events', 'trips', 'gazettePosts', 'whoIsIt', 'members', 'config']) {
    await db.recursiveDelete(db.collection(c));
  }
}

/** Runs the trigger of the index for every line, as Cloud Functions would, until nothing changes. */
async function settle() {
  for (let round = 0; round < 3; round++) {
    for (const d of (await db.collection('albumPhotos').get()).docs) await onLineWritten(db, d.id, undefined, d.data());
  }
}

describe('keys and lines', () => {
  test('album keys', () => {
    assert.deepEqual(parseAlbumKey('events:e1'), { kind: 'events', id: 'e1' });
    assert.deepEqual(parseAlbumKey('moments:2026-11'), { kind: 'moments', id: '2026-11' });
    assert.equal(parseAlbumKey('moments:2026-13'), null);
    assert.equal(parseAlbumKey('trips:a/b'), null);
    assert.equal(parseAlbumKey('other:x'), null);
    assert.deepEqual(parseAlbumKey('whoisit:all'), { kind: 'whoisit', id: 'all' });
    assert.equal(parseAlbumKey('whoisit:w1'), null);
    // Moments are by month in Paris: 23 h 30 UTC on 30/11 is December there, 22 h 30 UTC still November.
    assert.equal(momentsKey(LATE_NOV.toDate()), 'moments:2026-12');
    assert.equal(momentsKey(new Date('2026-11-30T22:30:00Z')), 'moments:2026-11');
  });

  test('a photo of an event, of a trip, of a publication, of a « Qui est-ce ? »', () => {
    const e = albumRecordLine('events', 'e1', 'lou_3', { authorId: 'lou', authorName: 'Lou', slot: 3, createdAt: NOV });
    assert.equal(e?.albumKey, 'events:e1');
    assert.equal(e?.path, 'events/e1/lou/3.jpg');
    assert.equal(e?.thumbPath, 'events/e1/lou/3-thumb.jpg');
    assert.equal(e?.threadId, 'photo:events:e1:lou_3');
    const taken = Timestamp.fromDate(new Date('2026-08-01T10:00:00Z'));
    assert.deepEqual(albumRecordLine('trips', 't1', 'lou_1', { authorId: 'lou', slot: 1, createdAt: NOV, takenAt: taken })?.shotAt, taken);
    // Places 31 and 32: a video, its MP4 and its length on the line; never without its length.
    const video = albumRecordLine('trips', 't1', 'lou_31', { authorId: 'lou', slot: 31, createdAt: NOV, videoMs: 42000 });
    assert.deepEqual([video?.path, video?.thumbPath, video?.videoMs], ['trips/t1/lou/31.mp4', 'trips/t1/lou/31-thumb.jpg', 42000]);
    assert.equal(e?.videoMs, undefined);
    assert.equal('videoMs' in (e ?? {}), false);
    assert.equal(albumRecordLine('events', 'e1', 'lou_31', { authorId: 'lou', slot: 31, createdAt: NOV }), null);
    assert.equal(albumRecordLine('events', 'e1', 'lou_33', { authorId: 'lou', slot: 33, createdAt: NOV, videoMs: 1000 }), null);
    assert.equal(albumRecordLine('events', 'e1', 'lou_1', { authorId: 'lou', slot: 1 }), null);
    const p = postLines('p1', { authorId: 'sam', authorName: 'Sam', photoIds: ['a1', 'b2'], createdAt: NOV });
    assert.deepEqual(p.map((l) => [l.albumKey, l.path, l.threadId]), [
      ['moments:2026-11', 'gazettePosts/sam/p1/a1.jpg', 'post:p1'],
      ['moments:2026-11', 'gazettePosts/sam/p1/b2.jpg', 'post:p1'],
    ]);
    assert.deepEqual(postLines('p1', { authorId: 'sam', photoIds: [], createdAt: NOV }), []);
    // Published « 📅 pour un événement » (Q1): into its album, its Moments kept as origin.
    const forEvent = postLines('p2', { authorId: 'sam', photoIds: ['a1'], createdAt: NOV, eventId: 'e1' })[0];
    assert.deepEqual([forEvent.albumKey, forEvent.originKey, forEvent.threadId], ['events:e1', 'moments:2026-11', 'post:p2']);
    assert.equal(postLines('p3', { authorId: 'sam', photoIds: ['a1'], createdAt: NOV, eventId: '../e1' })[0].albumKey, 'moments:2026-11');
    // Bug 20/12: the videos of a publication go into Albums too, after its photos, by their .mp4.
    const withVideos = postLines('p4', { authorId: 'sam', photoIds: ['a1'], videoIds: ['v1', 'v1', 'a1', '../x'], createdAt: NOV });
    assert.deepEqual(withVideos.map((l) => [l.path, l.thumbPath, keyOfLine(l)]), [
      ['gazettePosts/sam/p4/a1.jpg', 'gazettePosts/sam/p4/a1-thumb.jpg', 'post~p4~a1'],
      ['gazettePosts/sam/p4/v1.mp4', 'gazettePosts/sam/p4/v1-thumb.jpg', 'post~p4~v1'],
    ]);
    assert.deepEqual(postLines('p5', { authorId: 'sam', videoIds: ['v1'], createdAt: NOV }).map((l) => l.path), ['gazettePosts/sam/p5/v1.mp4']);
    // A copy with grimaces (gazetteOnly) stays in the gazette: no line in an album.
    const grimaced = postLines('p6', { authorId: 'sam', photoIds: ['a1', 'g2'], gazetteOnly: ['g2'], createdAt: NOV });
    assert.deepEqual(grimaced.map((l) => l.path), ['gazettePosts/sam/p6/a1.jpg']);
    assert.deepEqual(postLines('p7', { authorId: 'sam', photoIds: ['g2'], gazetteOnly: ['g2'], createdAt: NOV }), []);
    assert.equal(whoIsItLine('w1', { authorId: 'ines', createdAt: NOV })?.path, 'whoIsIt/ines/w1/photo.jpg');
  });

  test('a trip is a surprise when someone does not follow it; a « Qui est-ce ? » is revealed at its date, or without one', () => {
    assert.equal(wholeFamily(['a', 'b'], ['a', 'b']), true);
    assert.equal(wholeFamily(['a'], ['a', 'b']), false);
    assert.equal(isWhoIsItRevealed({ authorId: 'ines' }, NOW), true);
    assert.equal(isWhoIsItRevealed({ revealAt: Timestamp.fromDate(NOW) }, NOW), true);
    assert.equal(isWhoIsItRevealed({ revealAt: Timestamp.fromMillis(NOW.getTime() + 1) }, NOW), false);
  });
});

describe('the index and the albums', () => {
  beforeEach(clear);

  async function family(ids: string[]) {
    for (const id of ids) await db.doc(`members/${id}`).set({ firstName: id, uid: `uid-${id}` });
  }

  test('a photo goes in once; the album counts it and shows the newest as cover', async () => {
    await family(['lou', 'sam']);
    await db.doc('events/e1').set({ title: 'Repas', date: '2026-11-21' });
    const one = albumRecordLine('events', 'e1', 'lou_1', { authorId: 'lou', authorName: 'Lou', slot: 1, createdAt: NOV })!;
    const two = albumRecordLine('events', 'e1', 'sam_1', { authorId: 'sam', authorName: 'Sam', slot: 1, createdAt: LATE_NOV })!;
    assert.equal(await addLine(db, one), true);
    assert.equal(await addLine(db, one), false);
    await addLine(db, two);
    await settle();
    const album = (await db.doc('albums/events:e1').get()).data()!;
    assert.equal(album.photoCount, 2);
    assert.equal(album.title, 'Repas');
    assert.equal(album.month, '2026-11');
    assert.equal(album.visibility, 'family');
    assert.deepEqual(album.cover, { thumbPath: 'events/e1/sam/1-thumb.jpg', authorName: 'Sam' });

    await removeLinesOf(db, 'events/e1/photos/sam_1');
    await refreshAlbum(db, 'events:e1');
    assert.equal((await db.doc('albums/events:e1').get()).get('photoCount'), 1);
    await removeLinesOf(db, 'events/e1/photos/lou_1');
    await refreshAlbum(db, 'events:e1');
    assert.equal((await db.doc('albums/events:e1').get()).exists, false);
  });

  test('« Changer la couverture » (récit 136): the photo chosen while it is in the album, else back to the newest', async () => {
    await family(['lou', 'sam']);
    await db.doc('events/e1').set({ title: 'Repas', date: '2026-11-21' });
    const one = albumRecordLine('events', 'e1', 'lou_1', { authorId: 'lou', authorName: 'Lou', slot: 1, createdAt: NOV })!;
    const two = albumRecordLine('events', 'e1', 'sam_1', { authorId: 'sam', authorName: 'Sam', slot: 1, createdAt: LATE_NOV })!;
    await addLine(db, one);
    await addLine(db, two);
    await settle();
    const lou = (await db.collection('albumPhotos').where('authorId', '==', 'lou').get()).docs[0].id;
    await db.doc('albums/events:e1').update({ coverPhotoKey: lou });
    await refreshAlbum(db, 'events:e1');
    let album = (await db.doc('albums/events:e1').get()).data()!;
    assert.deepEqual(album.cover, { thumbPath: 'events/e1/lou/1-thumb.jpg', authorName: 'Lou' });
    assert.equal(album.coverPhotoKey, lou);

    // A choice that is not a photo of this album is forgotten.
    await db.doc('albums/events:e1').update({ coverPhotoKey: 'post~p9~x' });
    await refreshAlbum(db, 'events:e1');
    album = (await db.doc('albums/events:e1').get()).data()!;
    assert.equal(album.coverPhotoKey, undefined);
    assert.deepEqual(album.cover, { thumbPath: 'events/e1/sam/1-thumb.jpg', authorName: 'Sam' });

    // The chosen photo removed: back to automatic.
    await db.doc('albums/events:e1').update({ coverPhotoKey: lou });
    await removeLinesOf(db, 'events/e1/photos/lou_1');
    await refreshAlbum(db, 'events:e1');
    album = (await db.doc('albums/events:e1').get()).data()!;
    assert.equal(album.coverPhotoKey, undefined);
    assert.deepEqual(album.cover, { thumbPath: 'events/e1/sam/1-thumb.jpg', authorName: 'Sam' });
  });

  test('a moved photo keeps its album when its record is seen again, and gets who sees its new album', async () => {
    await family(['lou', 'sam']);
    await db.doc('trips/t1').set({ title: 'Corse', startDate: '2026-11-10', readerIds: ['lou', 'sam'] });
    await db.doc('trips/t2').set({ title: 'Surprise', startDate: '2026-11-10', readerIds: ['lou'] });
    const line = postLines('p1', { authorId: 'lou', authorName: 'Lou', photoIds: ['a'], createdAt: NOV })[0];
    await addLine(db, line);
    await settle();
    assert.equal((await db.doc('albums/moments:2026-11').get()).get('photoCount'), 1);

    // Moved into the trip, from the phone.
    const ref = db.doc('albumPhotos/post~p1~a');
    const before = (await ref.get()).data();
    await ref.update({ albumKey: 'trips:t1' });
    await onLineWritten(db, ref.id, before, (await ref.get()).data());
    await settle();
    const moved = (await ref.get()).data()!;
    assert.equal(moved.visibility, 'trip');
    assert.deepEqual(moved.readerIds, ['lou', 'sam']);
    assert.equal(moved.movable, true);
    assert.equal((await db.doc('albums/moments:2026-11').get()).exists, false);
    assert.equal((await db.doc('albums/trips:t1').get()).get('photoCount'), 1);
    assert.equal((await db.doc('albums/trips:t1').get()).get('movable'), true);

    // Seen again (the index built a second time): it stays in the trip.
    assert.equal(await addLine(db, line), false);
    assert.equal((await ref.get()).get('albumKey'), 'trips:t1');

    // A trip not the whole family follows takes nothing, and lets nothing out.
    assert.deepEqual(await albumAccess(db, 'trips:t2'), { visibility: 'trip', readerIds: ['lou'], movable: false });
  });

  test('who follows a trip changes: its photos and its album follow', async () => {
    await family(['lou', 'sam']);
    await db.doc('trips/t1').set({ title: 'Corse', startDate: '2026-11-10', readerIds: ['lou', 'sam'] });
    await addLine(db, albumRecordLine('trips', 't1', 'lou_1', { authorId: 'lou', slot: 1, createdAt: NOV })!);
    await settle();
    await db.doc('trips/t1').update({ readerIds: ['lou'], title: 'Corse du Sud' });
    await onTripChangedForAlbums(db, 't1');
    const row = (await db.doc('albumPhotos/trip~t1~lou_1').get()).data()!;
    assert.deepEqual(row.readerIds, ['lou']);
    assert.equal(row.movable, false);
    const album = (await db.doc('albums/trips:t1').get()).data()!;
    assert.equal(album.title, 'Corse du Sud');
    assert.deepEqual(album.readerIds, ['lou']);
  });

  test('the album of a coup de main: those named, the responsible adults of a child named, the admin principal', async () => {
    await family(['lou', 'sam', 'noe', 'max']);
    await db.doc('members/noe').set({ firstName: 'noe', uid: 'uid-noe', parentIds: ['sam'] });
    await db.doc('config/family').set({ ownerMemberId: 'max' });
    await db.doc('events/h1').set({ title: 'Déménagement', date: '2026-11-21', targetType: 'members', memberIds: ['lou', 'noe'] });
    await addLine(db, albumRecordLine('events', 'h1', 'lou_1', { authorId: 'lou', slot: 1, createdAt: NOV })!);
    await settle();
    const row = (await db.doc('albumPhotos/event~h1~lou_1').get()).data()!;
    assert.equal(row.visibility, 'trip');
    assert.deepEqual(row.readerIds, ['lou', 'max', 'noe', 'sam']);
    assert.equal(row.movable, false);
    const album = (await db.doc('albums/events:h1').get()).data()!;
    assert.equal(album.visibility, 'trip');
    assert.deepEqual(album.readerIds, ['lou', 'max', 'noe', 'sam']);

    // Someone named no longer comes (#763): the photos and the album follow.
    await db.doc('events/h1').update({ memberIds: ['lou'] });
    await onAlbumAccessChanged(db, 'events:h1');
    assert.deepEqual((await db.doc('albumPhotos/event~h1~lou_1').get()).get('readerIds'), ['lou', 'max']);
    assert.deepEqual((await db.doc('albums/events:h1').get()).get('readerIds'), ['lou', 'max']);
  });

  test('a trip become a surprise takes back its photos moved out, and gives back those moved in', async () => {
    await family(['lou', 'sam']);
    await db.doc('trips/t1').set({ title: 'Corse', startDate: '2026-11-10', readerIds: ['lou', 'sam'] });
    await addLine(db, { ...albumRecordLine('trips', 't1', 'lou_1', { authorId: 'lou', slot: 1, createdAt: NOV })!, albumKey: 'moments:2026-11' });
    await addLine(db, { ...postLines('p1', { authorId: 'lou', photoIds: ['a'], createdAt: NOV })[0], albumKey: 'trips:t1' });
    await settle();
    assert.equal((await db.doc('albumPhotos/trip~t1~lou_1').get()).get('visibility'), 'family');

    await db.doc('trips/t1').update({ readerIds: ['lou'] });
    await onTripChangedForAlbums(db, 't1');
    await settle();
    const own = (await db.doc('albumPhotos/trip~t1~lou_1').get()).data()!;
    assert.equal(own.albumKey, 'trips:t1');
    assert.equal(own.visibility, 'trip');
    assert.deepEqual(own.readerIds, ['lou']);
    const post = (await db.doc('albumPhotos/post~p1~a').get()).data()!;
    assert.equal(post.albumKey, 'moments:2026-11');
    assert.equal(post.visibility, 'family');
  });

  test('an album that goes sends the photos moved into it back where they came from', async () => {
    await family(['lou']);
    await db.doc('events/e1').set({ title: 'Repas', date: '2026-11-21' });
    await addLine(db, albumRecordLine('events', 'e1', 'lou_1', { authorId: 'lou', slot: 1, createdAt: NOV })!);
    await addLine(db, { ...postLines('p1', { authorId: 'lou', photoIds: ['a'], createdAt: NOV })[0], albumKey: 'events:e1' });
    assert.equal(await sendBackMovedPhotos(db, 'events:e1'), 1);
    assert.equal((await db.doc('albumPhotos/post~p1~a').get()).get('albumKey'), 'moments:2026-11');
    assert.equal((await db.doc('albumPhotos/event~e1~lou_1').get()).get('albumKey'), 'events:e1');
  });
});

describe('« Qui est-ce ? » in one album (récit 131, 30/12)', () => {
  beforeEach(clear);

  test('once revealed: at its date, whoever answered', async () => {
    const created = Timestamp.fromDate(new Date('2026-11-30T09:00:00Z'));
    await db.doc('whoIsIt/w1').set({ authorId: 'ines', authorName: 'Inès', hint: '', createdAt: created, revealAt: Timestamp.fromDate(new Date('2026-12-03T17:00:00Z')) });
    await db.doc('whoIsIt/w1/guesses/lou').set({ who: 'Papi' });
    assert.equal(await revealWhoIsItIfDue(db, 'w1', NOW), false);
    assert.equal(await revealWhoIsItIfDue(db, 'w1', new Date('2026-12-03T17:00:00Z')), true);
    assert.equal((await db.doc('albumPhotos/whoisit~w1~photo').get()).get('albumKey'), 'whoisit:all');
    await settle();
    const album = (await db.doc('albums/whoisit:all').get()).data()!;
    assert.equal(album.kind, 'whoisit');
    assert.equal(album.photoCount, 1);
    assert.equal(album.date, '2026-11-30');
    assert.equal(album.month, '2026-11');
    assert.equal(album.visibility, 'family');
    assert.equal(album.movable, true);
  });

  test('those of before leave Moments, one moved by hand stays where it is, a second run does nothing', async () => {
    const old = (id: string, albumKey: string) => ({ ...whoIsItLine(id, { authorId: 'ines', authorName: 'Inès', createdAt: NOV })!, albumKey, originKey: 'moments:2026-11' });
    await addLine(db, old('w1', 'moments:2026-11'));
    await addLine(db, old('w2', 'custom:a1'));
    await addLine(db, postLines('p1', { authorId: 'lou', photoIds: ['a'], createdAt: NOV })[0]);
    assert.equal(await gatherWhoIsIt(db), 1);
    const line = async (key: string) => (await db.doc(`albumPhotos/${key}`).get()).data()!;
    assert.equal((await line('whoisit~w1~photo')).albumKey, 'whoisit:all');
    assert.equal((await line('whoisit~w1~photo')).originKey, 'whoisit:all');
    assert.equal((await line('whoisit~w2~photo')).albumKey, 'custom:a1');
    assert.equal((await line('whoisit~w2~photo')).originKey, 'whoisit:all');
    assert.equal((await line('post~p1~a')).albumKey, 'moments:2026-11');
    assert.equal(await gatherWhoIsIt(db), 0);
  });

  test('a photo from before v2 (no date) at once', async () => {
    await db.doc('whoIsIt/old').set({ authorId: 'ines', authorName: 'Inès', hint: '', createdAt: NOV });
    assert.equal(await revealWhoIsItIfDue(db, 'old', NOW), true);
    assert.equal(await revealWhoIsItIfDue(db, 'old', NOW), false);
  });
});

describe('a photo of Moments removed from Albums (Q4)', () => {
  beforeEach(clear);

  const line = (photoId: string) => ({
    source: 'post', sourcePath: 'gazettePosts/p1',
    path: `gazettePosts/lou/p1/${photoId}.jpg`, thumbPath: `gazettePosts/lou/p1/${photoId}-thumb.jpg`,
  });

  test('leaves its publication with its files; the publication stays while it has a photo or a text', async () => {
    const removed: string[][] = [];
    const remove = async (paths: string[]) => { removed.push(paths); };
    await db.doc('gazettePosts/p1').set({ authorId: 'lou', text: '', photoIds: ['a', 'b'] });
    assert.equal(await removePostPhoto(db, remove, line('a')), 'photo');
    assert.deepEqual((await db.doc('gazettePosts/p1').get()).get('photoIds'), ['b']);
    assert.deepEqual(removed, [['gazettePosts/lou/p1/a.jpg', 'gazettePosts/lou/p1/a-thumb.jpg']]);

    // Its last photo, no text: the publication goes (its trigger takes its files and thread).
    assert.equal(await removePostPhoto(db, remove, line('b')), 'post');
    assert.equal((await db.doc('gazettePosts/p1').get()).exists, false);
    assert.equal(removed.length, 1);

    // Already gone, or another kind of line: nothing.
    assert.equal(await removePostPhoto(db, remove, line('b')), 'none');
    assert.equal(await removePostPhoto(db, remove, { ...line('a'), source: 'event' }), 'none');
  });

  test('a video leaves its publication the same way; the publication stays while it has a photo', async () => {
    const removed: string[][] = [];
    const remove = async (paths: string[]) => { removed.push(paths); };
    const video = (id: string) => ({ ...line(id), path: `gazettePosts/lou/p1/${id}.mp4` });
    await db.doc('gazettePosts/p1').set({ authorId: 'lou', text: '', photoIds: ['a'], videoIds: ['v'] });
    assert.equal(await removePostPhoto(db, remove, video('v')), 'photo');
    assert.deepEqual((await db.doc('gazettePosts/p1').get()).get('videoIds'), []);
    assert.deepEqual((await db.doc('gazettePosts/p1').get()).get('photoIds'), ['a']);
    assert.deepEqual(removed, [['gazettePosts/lou/p1/v.mp4', 'gazettePosts/lou/p1/v-thumb.jpg']]);
    await db.doc('gazettePosts/p2').set({ authorId: 'lou', text: '', photoIds: [], videoIds: ['v'] });
    assert.equal(await removePostPhoto(db, remove, { ...video('v'), sourcePath: 'gazettePosts/p2' }), 'post');
  });

  test('a publication with a text keeps it, without photo', async () => {
    await db.doc('gazettePosts/p1').set({ authorId: 'lou', text: 'Belle journée', photoIds: ['a'] });
    assert.equal(await removePostPhoto(db, async () => {}, line('a')), 'photo');
    assert.deepEqual((await db.doc('gazettePosts/p1').get()).data(), { authorId: 'lou', text: 'Belle journée', photoIds: [] });
  });

  test('DEV-1: an original leaves its album, its copies with grimaces leave the gazette', async () => {
    const removed: string[][] = [];
    const remove = async (paths: string[]) => { removed.push(paths); };
    const album = 'events/e1/sam/3.jpg';
    // The original and its copy in the same publication, and a copy of a photo of an album in another.
    await db.doc('gazettePosts/p1').set({
      authorId: 'lou', text: 'Au parc', photoIds: ['a', 'g', 'h'], gazetteOnly: ['g', 'h'],
      grimaceOf: { g: 'gazettePosts/lou/p1/a.jpg', h: album }, grimaceFrom: ['gazettePosts/lou/p1/a.jpg', album],
    });
    await db.doc('gazettePosts/p2').set({ authorId: 'ana', text: '', photoIds: ['k'], gazetteOnly: ['k'], grimaceOf: { k: album }, grimaceFrom: [album] });
    assert.equal(await removeGrimaceCopies(db, remove, 'gazettePosts/lou/p1/a.jpg'), 1);
    const p1 = (await db.doc('gazettePosts/p1').get()).data();
    assert.deepEqual([p1?.photoIds, p1?.gazetteOnly, p1?.grimaceOf, p1?.grimaceFrom], [['a', 'h'], ['h'], { h: album }, [album]]);
    assert.deepEqual(removed, [['gazettePosts/lou/p1/g.jpg', 'gazettePosts/lou/p1/g-thumb.jpg']]);
    // The photo of the album goes: its copies go everywhere; p2, left empty, goes (its trigger takes its files).
    assert.equal(await removeGrimaceCopies(db, remove, album), 2);
    const after = (await db.doc('gazettePosts/p1').get()).data();
    assert.deepEqual(after?.photoIds, ['a']);
    assert.equal('grimaceOf' in (after ?? {}), false);
    assert.equal('gazetteOnly' in (after ?? {}), false);
    assert.equal((await db.doc('gazettePosts/p2').get()).exists, false);
    assert.equal(removed.length, 2);
    // Nothing named, or nothing made of it: nothing.
    assert.equal(await removeGrimaceCopies(db, remove, ''), 0);
    assert.equal(await removeGrimaceCopies(db, remove, 'events/e1/sam/9.jpg'), 0);
  });
});
