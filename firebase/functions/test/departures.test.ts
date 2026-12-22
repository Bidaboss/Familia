import assert from 'node:assert/strict';
import { after, beforeEach, describe, test } from 'node:test';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { departureDue, departureNotice, departureNumber, departureWindow, departureZone, isReturn, sendDepartureReminders, zoneAt, type DepartureStep } from '../src/departures';
import { allows, cappable } from '../src/prefs';

const step = (type: string, departTime: string | null, place = 'Ajaccio'): DepartureStep => ({ type, place, departDate: '2027-07-10', departTime });

describe('departures, without the emulator', () => {
  test('a flight, a train, a bus or a boat; never a car, a destination or an activity', () => {
    for (const type of ['flight', 'train', 'bus', 'boat']) assert.equal(departureDue(step(type, '10:00'), 'eve', '18:00'), true);
    for (const type of ['car', 'lodging', 'activity']) assert.equal(departureDue(step(type, '10:00'), 'eve', '18:00'), false);
  });

  test('the morning one 3 h before, never before 6 h, only from a departure at 9 h, not once gone', () => {
    const due = (departTime: string | null, hhmm: string) => departureDue(step('flight', departTime), 'morning', hhmm);
    assert.equal(due('08:59', '06:00'), false);
    assert.equal(due('09:00', '05:30'), false);
    assert.equal(due('09:00', '06:00'), true);
    assert.equal(due('15:00', '11:30'), false);
    assert.equal(due('15:00', '12:00'), true);
    assert.equal(due('15:00', '15:00'), false);
    // Sent at :00 and :30: 3 h before 10 h 15 is 7 h 15, said at 7 h rather than at 7 h 30.
    assert.equal(due('10:15', '06:30'), false);
    assert.equal(due('10:15', '07:00'), true);
    // No time of departure: 7 h, as before.
    assert.equal(due(null, '06:30'), false);
    assert.equal(due(null, '07:00'), true);
  });

  test('« Demain : vol AF 1234 à 7 h 10 », « Nantes → Lisbonne · Portugal », and a tap opens the step', () => {
    const flight = { ...step('flight', '07:10', 'Nantes → Lisbonne'), note: 'Vol AF1234, siège 12A' };
    const eve = departureNotice('t1', { title: 'Portugal' }, 's1', flight, 'eve', false);
    assert.equal(eve.title, 'Demain\u00a0: vol AF 1234 à 7\u00a0h\u00a010');
    assert.equal(eve.body, 'Nantes → Lisbonne · Portugal');
    assert.equal(eve.tripId, 't1');
    assert.equal(eve.stepId, 's1');
    assert.equal(eve.channel, 'trips');
    const morning = departureNotice('t1', { title: 'Corse' }, 's1', step('bus', null, 'Calvi'), 'morning', false);
    assert.equal(morning.title, 'Aujourd’hui\u00a0: bus');
    assert.equal(morning.body, 'Calvi · Corse');
    assert.equal(departureNotice('t1', { title: 'Portugal' }, 's1', flight, 'eve', true).title, 'Demain, retour\u00a0: vol AF 1234 à 7\u00a0h\u00a010');
  });

  test('neither the night nor the cap of 3 an hour holds it, the settings still apply', () => {
    const notice = departureNotice('t1', { title: 'Corse' }, 's1', step('flight', '10:00'), 'eve', false);
    assert.equal(notice.awake, true);
    assert.equal(cappable(notice), false);
    assert.equal(allows({ off: new Set(['trips']), quietHours: true, dailyPosts: false }, notice), false);
  });

  test('the number read in the note, never a seat, a price, a date or a plane', () => {
    const cases: [string, string | null, string | null][] = [
      ['flight', 'AF 1234', 'AF 1234'],
      ['flight', 'Siège 12A\nU24567 terminal 2', 'U2 4567'],
      ['flight', 'Airbus A320, place 14C', null],
      ['flight', 'Boeing B737, porte F22', null],
      ['flight', 'RDV LE 10 juillet, CB 1234', null],
      ['flight', 'Réservation XK7P2Q', null],
      ['flight', 'Réservation AB1234, vol AF 1234', 'AF 1234'],
      ['flight', 'résa du groupe : AB 1234', null],
      ['flight', 'Dossier QX 4821', null],
      ['flight', 'Terminal 2E 1230 AF 1234', null],
      ['flight', 'Terminal 2E 1230, AF 1234', 'AF 1234'],
      ['flight', 'Vol n° AF1234 terminal 2E', 'AF 1234'],
      ['train', 'TGV à 1030', null],
      ['train', 'dossier train ABCDEF 4821', null],
      ['train', 'Dossier train 4821', null],
      ['train', 'dossier ABCDEF, train 6201', '6201'],
      ['flight', null, null],
      ['train', 'TGV INOUI n° 6201, voiture 8', '6201'],
      ['train', 'Train 250 € par personne', null],
      ['train', 'voiture 8, quai 12', null],
      ['bus', 'FlixBus 712', '712'],
      ['boat', 'Cabine 7012', null],
    ];
    for (const [type, note, number] of cases) assert.equal(departureNumber({ type, note }), number, `${type} ${note}`);
  });

  test('the return: back to the first town with nothing after, or on the last day of the trip', () => {
    const at = (type: string, place: string, departDate: string, departTime: string | null = '10:00') => ({ type, place, departDate, departTime });
    const trip = { startDate: '2027-07-01', endDate: '2027-07-10' };
    const out = at('flight', 'Nantes → Lisbonne', '2027-07-01');
    const stay = at('lodging', 'Lisbonne', '2027-07-01', null);
    const middle = at('train', 'Lisbonne → Porto', '2027-07-05');
    const back = at('flight', 'Porto → nantes', '2027-07-10');
    const all = [back, middle, stay, out];
    assert.deepEqual([out, middle, back].map((s) => isReturn(trip, all, s)), [false, false, true]);
    // Home the day before the end; a last day with two legs; the only transport typed, on the last day.
    const early = at('flight', 'Porto → Nantes', '2027-07-09');
    assert.equal(isReturn(trip, [out, early], early), true);
    const leg = at('flight', 'Porto → Madrid', '2027-07-10', '08:00');
    assert.equal(isReturn(trip, [out, leg, back], leg), true);
    assert.equal(isReturn(trip, [back], back), true);
    // On the last day, to a destination that follows: not home yet.
    const next = at('lodging', 'Madrid', '2027-07-10', null);
    assert.equal(isReturn(trip, [out, leg, next], leg), false);
    // Through the first town, then on; a trip of one day, whose first transport goes.
    const again = at('train', 'Nantes → Nice', '2027-07-07');
    const through = at('flight', 'Lisbonne → Nantes', '2027-07-06');
    assert.equal(isReturn(trip, [out, through, again], through), false);
    const day = { startDate: '2027-07-01', endDate: '2027-07-01' };
    const home = at('train', 'Lisbonne → Nantes', '2027-07-01', '19:00');
    assert.deepEqual([out, home].map((s) => isReturn(day, [out, home], s)), [false, true]);
  });

  test('the morning from 6 h, the day before from 19 h, in Paris', () => {
    assert.deepEqual(departureWindow(new Date('2027-07-10T03:30:00Z')), []); // 5 h 30
    assert.deepEqual(departureWindow(new Date('2027-07-10T04:00:00Z')), [{ kind: 'morning', day: '2027-07-10', hhmm: '06:00' }]);
    assert.deepEqual(departureWindow(new Date('2027-07-09T16:30:00Z')).map((w) => w.kind), ['morning']); // 18 h 30
    assert.deepEqual(departureWindow(new Date('2027-07-09T17:00:00Z')).map((w) => [w.kind, w.day]), [['morning', '2027-07-09'], ['eve', '2027-07-10']]);
  });

  test('the hours where the step leaves: the place of the step before, or Paris (F12)', () => {
    assert.equal(zoneAt(45.5, -73.57), 'America/Toronto');
    assert.equal(zoneAt(null, undefined), 'Europe/Paris');
    const out = { ...step('flight', '07:00', 'Montréal'), departDate: '2027-07-01', lat: 45.5, lng: -73.57 };
    const back = { ...step('flight', '10:00', 'Paris'), departDate: '2027-07-10' };
    assert.equal(departureZone([back, out], back), 'America/Toronto');
    assert.equal(departureZone([back, out], out), 'Europe/Paris');
    // 7 h in Paris is 1 h in Montréal: nothing yet; 6 h in Montréal is 12 h in Paris.
    assert.deepEqual(departureWindow(new Date('2027-07-10T05:00:00Z'), 'America/Toronto'), []);
    assert.deepEqual(departureWindow(new Date('2027-07-10T10:00:00Z'), 'America/Toronto'), [{ kind: 'morning', day: '2027-07-10', hhmm: '06:00' }]);
  });
});

describe('departures against the emulator', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  const app = initializeApp({ projectId: 'demo-familia' }, 'departures-test');
  const db = getFirestore(app);
  after(() => deleteApp(app));
  const bodies: string[] = [];
  const sender = async (_token: string, n: { title: string; body: string }) => { bodies.push(`${n.title} | ${n.body}`.replace(/\u00a0/g, ' ')); return 'ok' as const; };

  beforeEach(async () => {
    bodies.length = 0;
    for (const c of ['trips', 'members', 'remindersSent', 'config', 'quietQueue']) await db.recursiveDelete(db.collection(c));
    await db.doc('members/camille').set({ firstName: 'Camille', profile: 'adult', parentIds: [], householdId: 'h1' });
    await db.doc('members/noe').set({ firstName: 'Noé', profile: 'childWithoutApp', parentIds: ['camille'], householdId: 'h1' });
    await db.doc('members/sam').set({ firstName: 'Sam', profile: 'adult', parentIds: [], householdId: 'h2' });
    for (const id of ['camille', 'sam']) await db.doc(`members/${id}/devices/tok`).set({ updatedAt: new Date() });
    await db.doc('trips/t1').set({ title: 'Corse', participantIds: ['camille', 'noe'], readerIds: ['camille', 'noe', 'sam'] });
    await db.doc('trips/t1/steps/s1').set({ type: 'flight', place: 'Ajaccio', departDate: '2027-07-10', departTime: '10:15' });
    await db.doc('trips/t1/steps/s2').set({ type: 'car', place: 'Bonifacio', departDate: '2027-07-10', departTime: '14:00' });
  });

  test('once the day before and once the morning, to the participants with the app only', async () => {
    await sendDepartureReminders(db, sender, new Date('2027-07-09T16:30:00Z')); // 18 h 30: nothing yet
    assert.deepEqual(bodies, []);
    await sendDepartureReminders(db, sender, new Date('2027-07-09T17:00:00Z')); // 19 h
    await sendDepartureReminders(db, sender, new Date('2027-07-09T17:30:00Z')); // 19 h 30: already sent
    assert.deepEqual(bodies, ['Demain : vol à 10 h 15 | Ajaccio · Corse']);
    bodies.length = 0;
    await sendDepartureReminders(db, sender, new Date('2027-07-10T04:30:00Z')); // 6 h 30: more than 3 h before
    assert.deepEqual(bodies, []);
    await sendDepartureReminders(db, sender, new Date('2027-07-10T05:00:00Z')); // 7 h
    await sendDepartureReminders(db, sender, new Date('2027-07-10T05:30:00Z'));
    assert.deepEqual(bodies, ['Aujourd’hui : vol à 10 h 15 | Ajaccio · Corse']);
  });

  test('a flight added at 23 h for the next day is told at once, « demain » still true (VOA-105)', async () => {
    await sendDepartureReminders(db, sender, new Date('2027-07-09T21:00:00Z')); // 23 h
    assert.deepEqual(bodies, ['Demain : vol à 10 h 15 | Ajaccio · Corse']);
    assert.equal((await db.collection('quietQueue').get()).size, 0);
  });

  test('« retour » and the number of the note, from the trip as it is written', async () => {
    await db.doc('trips/t1').update({ startDate: '2027-07-01', endDate: '2027-07-10' });
    await db.doc('trips/t1/steps/s2').delete();
    await db.doc('trips/t1/steps/s1').update({ place: 'Ajaccio → Nantes', note: 'AF 4321' });
    await sendDepartureReminders(db, sender, new Date('2027-07-09T17:00:00Z'));
    assert.deepEqual(bodies, ['Demain, retour : vol AF 4321 à 10 h 15 | Ajaccio → Nantes · Corse']);
  });

  test('a return flight from Montréal rings at 19 h and 7 h in Montréal, not in Paris (F12)', async () => {
    await db.doc('trips/t1/steps/s2').delete();
    await db.doc('trips/t1/steps/s0').set({ type: 'flight', place: 'Montréal', departDate: '2027-07-01', departTime: '10:00', lat: 45.5, lng: -73.57 });
    await db.doc('trips/t1/steps/s1').set({ type: 'flight', place: 'Paris', departDate: '2027-07-10', departTime: '10:00' });
    await sendDepartureReminders(db, sender, new Date('2027-07-09T17:00:00Z')); // 19 h Paris, 13 h Montréal
    await sendDepartureReminders(db, sender, new Date('2027-07-10T05:00:00Z')); // 7 h Paris, 1 h Montréal
    assert.deepEqual(bodies, []);
    await sendDepartureReminders(db, sender, new Date('2027-07-09T23:00:00Z')); // 19 h Montréal
    assert.deepEqual(bodies, ['Demain : vol à 10 h 00 | Paris · Corse']);
    bodies.length = 0;
    await sendDepartureReminders(db, sender, new Date('2027-07-10T11:00:00Z')); // 7 h Montréal
    assert.deepEqual(bodies, ['Aujourd’hui : vol à 10 h 00 | Paris · Corse']);
  });
});
