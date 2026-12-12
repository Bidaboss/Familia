// Voyage partagé (DEV-9 suite): the links of the files of a trip for its guests from another family.
// Only the album, the covers and the films, never the stories, documents or voice notes; only for an
// account the trip names in guestUids; the file of the right family.
import assert from 'node:assert/strict';
import { after, beforeEach, describe, test } from 'node:test';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore as adminFirestore } from 'firebase-admin/firestore';
import { bucketPath, GuestMediaRefused, guestTripLinks, guestTripPeople, isGuestMedia, MAX_GUEST_PATHS } from '../src/guestMedia';

describe('guestMedia, without the emulator', () => {
  test('the files of a trip a guest may see', () => {
    for (const p of [
      'trips/t1/m1/3.jpg', 'trips/t1/m1/30-thumb.jpg', 'trips/t1/m1/31.mp4', 'trips/t1/m1/32-thumb.jpg',
      'trips/t1/cover/m1/abc.jpg', 'trips/t1/cover/m1/abc-thumb.jpg',
      'trips/t1/stepcover/s1/m1/abc-thumb.jpg',
      'trips/t1/films/m1/s1_20270711.mp4', 'trips/t1/tripfilm/m1/voyage.mp4',
    ]) assert.ok(isGuestMedia('t1', p), p);
  });

  test('never the stories, documents, voice notes, another trip or a path that climbs', () => {
    for (const p of [
      'trips/t1/stories/m1/v1.mp4', 'trips/t1/stories/m1/v1-thumb.jpg',
      'trips/t1/documents/m1/d1.pdf', 'trips/t1/documents/m1/d1.jpg', 'trips/t1/voice/m1/n1.m4a',
      'trips/t2/m1/3.jpg', 'trips/t1/m1/33.mp4', 'trips/t1/m1/31.jpg', 'trips/t1/m1/0.jpg',
      'trips/t1/../t2/m1/3.jpg', 'trips/t1/m1/../3.jpg', 'families/f2/trips/t1/m1/3.jpg',
      'trips/t1/stories/3.jpg', 'gazettePosts/m1/p1/a.jpg', 'trips/t1/tripfilm/m1/autre.mp4',
    ]) assert.ok(!isGuestMedia('t1', p), p);
    assert.ok(!isGuestMedia('t.*', 'trips/t.*/m1/3.jpg'));
  });

  test('the file of the family of the trip', () => {
    assert.equal(bucketPath('racine', 'trips/t1/m1/3.jpg'), 'trips/t1/m1/3.jpg');
    assert.equal(bucketPath('f2', 'trips/t1/m1/3.jpg'), 'families/f2/trips/t1/m1/3.jpg');
  });
});

describe('guestMedia against the emulator', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  const app = initializeApp({ projectId: 'demo-familia' }, 'guestMedia');
  const db = adminFirestore(app);
  after(() => deleteApp(app));
  const asked: string[] = [];
  const link = async (path: string) => {
    asked.push(path);
    return path.endsWith('3.jpg') || path.endsWith('.mp4') ? `https://link/${path}` : null;
  };

  beforeEach(async () => {
    asked.length = 0;
    for (const c of ['trips', 'families']) await db.recursiveDelete(db.collection(c));
    await db.doc('trips/t1').set({ title: 'Norvège', readerIds: ['m1'], guestUids: ['uid-guest'] });
    await db.doc('families/f2/trips/t9').set({ title: 'Oslo', readerIds: ['x1'], guestUids: ['uid-root'] });
  });

  test('a guest of a trip of today gets the links of its album and films, not of its stories', async () => {
    const links = await guestTripLinks({
      familyId: 'racine', tripId: 't1',
      paths: ['trips/t1/m1/3.jpg', 'trips/t1/m1/4.jpg', 'trips/t1/films/m1/s1_20270711.mp4', 'trips/t1/stories/m1/v1.mp4'],
    }, 'uid-guest', db, link);
    assert.deepEqual(links, {
      'trips/t1/m1/3.jpg': 'https://link/trips/t1/m1/3.jpg',
      'trips/t1/films/m1/s1_20270711.mp4': 'https://link/trips/t1/films/m1/s1_20270711.mp4',
    });
    assert.ok(!asked.some((p) => p.includes('stories')));
  });

  test('a guest gets the first name, surnom and color of the participants, nothing else', async () => {
    await db.doc('families/f2/trips/t9').set({ title: 'Oslo', readerIds: ['x1'], participantIds: ['x1'], creatorId: 'x2', guestUids: ['uid-root'] });
    await db.doc('families/f2/members/x1').set({ firstName: 'Ali', nickname: 'Papi', colorIndex: 3, profile: 'adult', householdId: 'h1', email: 'ali@example.com', phone: '0600000000', birthDate: '1960-01-01' });
    await db.doc('families/f2/members/x2').set({ firstName: 'Noé', profile: 'adult', householdId: 'h2', email: 'noe@example.com' });
    const people = await guestTripPeople({ familyId: 'f2', tripId: 't9' }, 'uid-root', db);
    assert.deepEqual(people.map((p) => p.firstName).sort(), ['Ali', 'Noé']);
    const ali = people.find((p) => p.id === 'x1');
    assert.deepEqual(ali, { id: 'x1', firstName: 'Ali', nickname: 'Papi', colorIndex: 3, profile: 'adult', householdId: 'h1' });
    await assert.rejects(guestTripPeople({ familyId: 'f2', tripId: 't9' }, 'uid-other', db), GuestMediaRefused);
    await db.recursiveDelete(db.collection('families'));
  });

  test('a guest of a trip of another family gets the files of THAT family', async () => {
    const links = await guestTripLinks({ familyId: 'f2', tripId: 't9', paths: ['trips/t9/x1/3.jpg'] }, 'uid-root', db, link);
    assert.deepEqual(links, { 'trips/t9/x1/3.jpg': 'https://link/families/f2/trips/t9/x1/3.jpg' });
  });

  test('refused: not a guest, a member of the family, the wrong family, no account, too many paths', async () => {
    const refused = (input: object, uid: string | null) =>
      assert.rejects(guestTripLinks(input, uid, db, link), GuestMediaRefused);
    await refused({ familyId: 'racine', tripId: 't1', paths: ['trips/t1/m1/3.jpg'] }, 'uid-someone');
    await refused({ familyId: 'f2', tripId: 't1', paths: ['trips/t1/m1/3.jpg'] }, 'uid-guest');
    await refused({ familyId: 'racine', tripId: 't9', paths: ['trips/t9/x1/3.jpg'] }, 'uid-root');
    await refused({ familyId: 'racine', tripId: 't1', paths: ['trips/t1/m1/3.jpg'] }, null);
    await refused({ familyId: 'racine', tripId: 't1', paths: Array(MAX_GUEST_PATHS + 1).fill('trips/t1/m1/3.jpg') }, 'uid-guest');
    await refused({ familyId: '../x', tripId: 't1', paths: [] }, 'uid-guest');
    assert.deepEqual(asked, []);
  });

  test('a guest taken off the trip gets nothing more', async () => {
    await db.doc('trips/t1').update({ guestUids: [] });
    await assert.rejects(guestTripLinks({ familyId: 'racine', tripId: 't1', paths: ['trips/t1/m1/3.jpg'] }, 'uid-guest', db, link), GuestMediaRefused);
  });
});
