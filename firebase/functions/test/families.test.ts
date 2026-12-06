// Plusieurs familles (récit 145): the family of today keeps its data at the root, another family
// the same collections under families/{fid}. Until the functions serve the other families, every
// collectionGroup query must leave families/… alone: no reminder, no notification, no clean-up
// reaches into another family (non-fuite). One test per function that reads a collectionGroup.
import assert from 'node:assert/strict';
import { after, beforeEach, describe, test } from 'node:test';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
import { inRootFamily } from '../src/families';
import { sendDepartureReminders } from '../src/departures';
import { deleteVotesOf } from '../src/polls';
import { deleteEventReminders, sendMyReminders } from '../src/reminders';
import { releaseBringOf } from '../src/store';
import { catchUpTravelPlaceCopies } from '../src/travelPlaces';
import { sendArrivalReminders } from '../src/trips';

const OTHER = 'families/f2';

describe('inRootFamily, without the emulator', () => {
  test('the root is the family of today, families/… another family', () => {
    const app = initializeApp({ projectId: 'demo-familia' }, 'families-pure');
    const db = getFirestore(app);
    assert.equal(inRootFamily(db.doc('trips/t1/steps/s1')), true);
    assert.equal(inRootFamily(db.doc(`${OTHER}/trips/t1/steps/s1`)), false);
    // A root collection whose name only starts like « families » stays in the root family.
    assert.equal(inRootFamily(db.doc('familiesX/a/steps/s1')), true);
    return deleteApp(app);
  });
});

describe('another family is never touched, against the emulator', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  const app = initializeApp({ projectId: 'demo-familia' }, 'families-test');
  const db = getFirestore(app);
  after(() => deleteApp(app));
  const bodies: string[] = [];
  const send = async (_token: string, n: { title: string; body: string }) => { bodies.push(`${n.title} | ${n.body}`); return 'ok' as const; };

  const member = (firstName: string, profile = 'adult') => ({ firstName, email: null, birthDate: null, householdId: 'h1', profile, isAdmin: false, parentIds: [], uid: `uid-${firstName}` });

  beforeEach(async () => {
    bodies.length = 0;
    for (const c of ['trips', 'members', 'events', 'polls', 'remindersSent', 'config', 'families']) await db.recursiveDelete(db.collection(c));
    // The same ids in both families: a member of the root family must never get the other's things.
    for (const prefix of ['', `${OTHER}/`]) {
      for (const id of ['camille', 'ines']) {
        await db.doc(`${prefix}members/${id}`).set(member(id));
        await db.doc(`${prefix}members/${id}/devices/tok-${id}`).set({ updatedAt: new Date() });
      }
    }
  });

  test('departures: only the trips of the family of today', async () => {
    await db.doc(`${OTHER}/trips/t9`).set({ title: 'Ailleurs', participantIds: ['camille'], readerIds: ['camille'] });
    await db.doc(`${OTHER}/trips/t9/steps/s1`).set({ type: 'flight', place: 'Oslo', departDate: '2027-07-10', departTime: '10:15' });
    await sendDepartureReminders(db, send, new Date('2027-07-09T16:00:00Z')); // 18 h the day before
    assert.deepEqual(bodies, []);
    // The same trip at the root is reminded: the filter only keeps the other family out.
    await db.doc('trips/t1').set({ title: 'Corse', participantIds: ['camille'], readerIds: ['camille'] });
    await db.doc('trips/t1/steps/s1').set({ type: 'flight', place: 'Ajaccio', departDate: '2027-07-10', departTime: '10:15' });
    await sendDepartureReminders(db, send, new Date('2027-07-09T16:30:00Z'));
    assert.equal(bodies.length, 1);
    assert.match(bodies[0], /Ajaccio/);
  });

  test('arrivals: the other family\'s step keeps its reminder and nobody is told', async () => {
    const due = Timestamp.fromDate(new Date('2027-07-10T08:00:00Z'));
    await db.doc(`${OTHER}/trips/t9`).set({ title: 'Ailleurs', participantIds: ['camille'], readerIds: ['camille'] });
    await db.doc(`${OTHER}/trips/t9/steps/s1`).set({ type: 'flight', place: 'Oslo', remindAt: due, arrivedAt: null });
    assert.equal(await sendArrivalReminders(db, send, new Date('2027-07-10T09:00:00Z')), 0);
    assert.deepEqual(bodies, []);
    assert.equal((await db.doc(`${OTHER}/trips/t9/steps/s1`).get()).get('remindAt')?.toMillis(), due.toMillis());
  });

  test('my reminders: a reminder asked in the other family never sends for the root event', async () => {
    await db.doc('events/e1').set({ title: 'Piscine', date: '2026-11-21', time: '15:00', place: null, note: null, targetType: 'family', targetMemberId: null, householdId: null });
    await db.doc(`${OTHER}/members/camille/reminders/e1`).set({ eventId: 'e1', offsets: ['h1', 'h3'] });
    assert.equal(await sendMyReminders(db, send, new Date('2026-11-21T13:00:00Z')), 0);
    assert.deepEqual(bodies, []);
  });

  test('a deleted event takes the reminders of its own family only', async () => {
    await db.doc('members/camille/reminders/e1').set({ eventId: 'e1', offsets: ['h1'] });
    await db.doc(`${OTHER}/members/camille/reminders/e1`).set({ eventId: 'e1', offsets: ['h1'] });
    await deleteEventReminders(db, 'e1');
    assert.equal((await db.doc('members/camille/reminders/e1').get()).exists, false);
    assert.equal((await db.doc(`${OTHER}/members/camille/reminders/e1`).get()).exists, true);
  });

  test('a member removed: their votes in the other family stay', async () => {
    const vote = { memberId: 'ines', choices: [0], updatedAt: new Date() };
    await db.doc('polls/p1/votes/ines').set(vote);
    await db.doc(`${OTHER}/polls/p1/votes/ines`).set(vote);
    await deleteVotesOf(db, 'ines');
    assert.equal((await db.doc('polls/p1/votes/ines').get()).exists, false);
    assert.equal((await db.doc(`${OTHER}/polls/p1/votes/ines`).get()).exists, true);
  });

  test('a member removed: what they bring in the other family stays theirs', async () => {
    const bring = { label: 'Le pain', takerId: 'ines', takerName: 'ines', updatedAt: new Date() };
    await db.doc('events/meal/bring/b1').set(bring);
    await db.doc(`${OTHER}/events/meal/bring/b1`).set(bring);
    await releaseBringOf(db, 'ines');
    assert.equal((await db.doc('events/meal/bring/b1').get()).get('takerId'), null);
    assert.equal((await db.doc(`${OTHER}/events/meal/bring/b1`).get()).get('takerId'), 'ines');
  });

  test('a new carnet: no copy from a trip of the other family', async () => {
    const place = { name: 'Oslo', country: 'Norvège', countryCode: 'NO', lat: 59.9, lng: 10.7, date: '2024-05-02', days: 4, createdAt: new Date(), tripId: 'p1', tripName: 'Norvège', companionIds: ['ines'] };
    await db.doc(`${OTHER}/members/camille/travelPlaces/p1`).set(place);
    const before = { ...member('ines', 'childWithoutApp'), uid: null };
    const now = member('ines', 'adult');
    assert.equal(await catchUpTravelPlaceCopies(db, 'ines', before, now), 0);
    assert.equal((await db.collection('members/ines/travelPlaces').get()).size, 0);
  });
});
