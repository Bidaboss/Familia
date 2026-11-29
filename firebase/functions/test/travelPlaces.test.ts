// Runs against the Firestore emulator (npm run test:functions in firebase/). Fictional data only.
import { after, beforeEach, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore, type DocumentData } from 'firebase-admin/firestore';
import { catchUpTravelPlaceCopies, deleteTravelPlaceCopiesOf, hasCarnet, syncTravelPlaceCopies } from '../src/travelPlaces';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

const app = initializeApp({ projectId: 'demo-familia' }, 'travel-places-test');
const db = getFirestore(app);

after(() => deleteApp(app));

function member(firstName: string, profile = 'adult', parentIds: string[] = [], uid: string | null = `uid-${firstName}`) {
  return { firstName, email: null, birthDate: null, householdId: 'h1', profile, isAdmin: false, parentIds, uid };
}

function place(companionIds: string[], extra: DocumentData = {}): DocumentData {
  return { name: 'Lisbonne', country: 'Portugal', countryCode: 'PT', lat: 38.7, lng: -9.1, date: '2024-05-02', days: 4, createdAt: new Date('2024-06-01T10:00:00Z'), tripId: 'p1', tripName: 'Portugal', companionIds, ...extra };
}

const copyPath = (companionId: string, authorId: string, placeId: string) => `members/${companionId}/travelPlaces/${authorId}_${placeId}`;

beforeEach(async () => {
  await db.recursiveDelete(db.collection('members'));
  await db.doc('members/camille').set(member('Camille'));
  await db.doc('members/jules').set(member('Jules'));
  await db.doc('members/nina').set(member('Nina', 'child', ['camille']));
  await db.doc('members/lou').set(member('Lou', 'child', ['jules']));
  await db.doc('members/noe').set(member('Noé', 'child', ['camille'], null));
});

test('each companion with the app gets the trip in their carnet, with who shared it', async () => {
  const data = place(['jules', 'nina', 'noe', 'camille', 'jules']);
  const done = await syncTravelPlaceCopies(db, 'camille', 'p1', null, data);
  assert.equal(done.written, 2);
  const copy = (await db.doc(copyPath('jules', 'camille', 'p1')).get()).data()!;
  assert.equal(copy.name, 'Lisbonne');
  assert.equal(copy.sharedById, 'camille');
  assert.equal(copy.sharedByName, 'Camille');
  assert.equal(copy.tripId, 'camille_p1');
  assert.equal(copy.tripName, 'Portugal');
  assert.equal('companionIds' in copy, false);
  assert.equal((await db.doc(copyPath('nina', 'camille', 'p1')).get()).exists, true);
  // A child without the app, and the author: no copy.
  assert.equal((await db.doc(copyPath('noe', 'camille', 'p1')).get()).exists, false);
  assert.equal((await db.doc(copyPath('camille', 'camille', 'p1')).get()).exists, false);
});

test("a child's trip goes to its parents and to other children, never to another adult", async () => {
  await syncTravelPlaceCopies(db, 'nina', 'p1', null, place(['camille', 'jules', 'lou']));
  assert.equal((await db.doc(copyPath('camille', 'nina', 'p1')).get()).exists, true);
  assert.equal((await db.doc(copyPath('lou', 'nina', 'p1')).get()).exists, true);
  assert.equal((await db.doc(copyPath('jules', 'nina', 'p1')).get()).exists, false);
});

test('the copies follow the place: changed, a companion taken out, then the place removed', async () => {
  const first = place(['jules', 'nina']);
  await syncTravelPlaceCopies(db, 'camille', 'p1', null, first);
  const changed = place(['jules'], { days: 6 });
  const done = await syncTravelPlaceCopies(db, 'camille', 'p1', first, changed);
  assert.equal(done.deleted, 1);
  assert.equal((await db.doc(copyPath('jules', 'camille', 'p1')).get()).get('days'), 6);
  assert.equal((await db.doc(copyPath('nina', 'camille', 'p1')).get()).exists, false);
  await syncTravelPlaceCopies(db, 'camille', 'p1', changed, null);
  assert.equal((await db.doc(copyPath('jules', 'camille', 'p1')).get()).exists, false);
});

test('a companion who took the trip out of their carnet does not get it back when it changes', async () => {
  const first = place(['jules']);
  await syncTravelPlaceCopies(db, 'camille', 'p1', null, first);
  await db.doc(copyPath('jules', 'camille', 'p1')).delete();
  await db.doc('members/jules/travelPlaceLeft/camille_p1').set({ createdAt: new Date() });
  // « Modifier le voyage » replaces the places but keeps the trip: a new place p2 of trip p1.
  await syncTravelPlaceCopies(db, 'camille', 'p2', null, place(['jules'], { name: 'Porto' }));
  assert.equal((await db.doc(copyPath('jules', 'camille', 'p2')).get()).exists, false);
});

test('a copy starts nothing, and a place without companions writes nothing', async () => {
  const copy = { ...place([]), companionIds: ['nina'], sharedById: 'camille', sharedByName: 'Camille' };
  assert.deepEqual(await syncTravelPlaceCopies(db, 'jules', 'camille_p1', null, copy), { written: 0, deleted: 0 });
  assert.deepEqual(await syncTravelPlaceCopies(db, 'camille', 'p1', null, place([])), { written: 0, deleted: 0 });
  assert.equal((await db.collection('members/nina/travelPlaces').get()).size, 0);
});

test('running twice gives the same copies (idempotent)', async () => {
  const data = place(['jules']);
  await syncTravelPlaceCopies(db, 'camille', 'p1', null, data);
  await syncTravelPlaceCopies(db, 'camille', 'p1', null, data);
  assert.equal((await db.collection('members/jules/travelPlaces').get()).size, 1);
});

test('when the author goes, the copies of their trips leave the carnets of the others', async () => {
  await db.doc('members/camille/travelPlaces/p1').set(place(['jules', 'nina']));
  await syncTravelPlaceCopies(db, 'camille', 'p1', null, place(['jules', 'nina']));
  await db.doc('members/jules/travelPlaces/own').set(place([], { tripId: 'own' }));
  assert.equal(await deleteTravelPlaceCopiesOf(db, 'camille'), 2);
  assert.equal((await db.doc(copyPath('jules', 'camille', 'p1')).get()).exists, false);
  assert.equal((await db.doc(copyPath('nina', 'camille', 'p1')).get()).exists, false);
  assert.equal((await db.doc('members/jules/travelPlaces/own').get()).exists, true);
});

test('a member listed before they had the app gets the trip once they have it', async () => {
  // Noé (child without an account) and Lou (child of another household) came; Jules left an older trip.
  await db.doc('members/camille/travelPlaces/p1').set(place(['noe', 'jules']));
  await db.doc('members/camille/travelPlaces/p2').set(place(['noe'], { tripId: 'p2' }));
  await db.doc('members/lou/travelPlaces/l1').set(place(['noe', 'camille'], { tripId: 'l1' }));
  await db.doc('members/noe/travelPlaceLeft/camille_p2').set({ createdAt: new Date() });
  const before = member('Noé', 'child', ['camille'], null);
  // Nothing while Noé has no carnet.
  assert.equal(await catchUpTravelPlaceCopies(db, 'noe', null, before), 0);
  assert.equal(hasCarnet(before), false);
  assert.equal(hasCarnet(member('Noé', 'childWithoutApp', ['camille'])), false);
  const now = member('Noé', 'child', ['camille']);
  await db.doc('members/noe').set(now);
  const written = await catchUpTravelPlaceCopies(db, 'noe', before, now);
  // p1 to Noé (and again to Jules, the same copy); p2 was left; Lou's trip to Noé, a child (and to Camille, an adult who is not Lou's parent: no).
  assert.equal((await db.doc(copyPath('noe', 'camille', 'p1')).get()).exists, true);
  assert.equal((await db.doc(copyPath('noe', 'camille', 'p2')).get()).exists, false);
  assert.equal((await db.doc(copyPath('noe', 'lou', 'l1')).get()).exists, true);
  assert.equal((await db.doc(copyPath('camille', 'lou', 'l1')).get()).exists, false);
  assert.equal(written, 3);
  // Written again (another field), nothing more: they already had a carnet.
  assert.equal(await catchUpTravelPlaceCopies(db, 'noe', now, { ...now, firstName: 'Noé B' }), 0);
});
