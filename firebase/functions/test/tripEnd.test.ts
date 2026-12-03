// La fin du voyage (récit 142): the film of the trip and the reminder of the evening. Runs against
// the Firestore emulator (npm run test:functions in firebase/). Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
import { Notice } from '../src/logic';
import { Sender } from '../src/store';
import { endFilmFile, endFilmNotice, notifyEndFilm, sendStoryReminders, storyReminderNotice, storyReminderTargets, TripData } from '../src/trips';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

const app = initializeApp({ projectId: 'demo-familia' }, 'trip-end-test');
const db = getFirestore(app);

after(() => deleteApp(app));

function fakeSender() {
  const sent: { token: string; notice: Notice }[] = [];
  const send: Sender = async (token, notice) => {
    sent.push({ token, notice });
    return 'ok';
  };
  return { sent, send };
}

function member(firstName: string, profile = 'adult') {
  return { firstName, email: null, birthDate: null, householdId: 'h1', profile, isAdmin: false, parentIds: [], uid: null };
}

const corse: TripData = { title: 'Corse', participantIds: ['lou', 'sam', 'noe'], readerIds: ['lou', 'sam', 'noe', 'ines'] };

async function family() {
  await db.doc('members/lou').set(member('Lou'));
  await db.doc('members/sam').set(member('Sam'));
  await db.doc('members/noe').set(member('Noé', 'childWithoutApp'));
  await db.doc('members/ines').set(member('Inès'));
  for (const id of ['lou', 'sam', 'ines']) await db.doc(`members/${id}/devices/token-${id}`).set({ updatedAt: new Date() });
}

beforeEach(async () => {
  for (const c of ['trips', 'members', 'storyReminders', 'quietQueue', 'notifyLog', 'burstQueue']) await db.recursiveDelete(db.collection(c));
});

describe('le film du voyage', () => {
  test('its file, at its own place only', () => {
    assert.equal(endFilmFile('t1', 'voyage', { authorId: 'lou' }), 'trips/t1/tripfilm/lou/voyage.mp4');
    assert.equal(endFilmFile('t1', 'autre', { authorId: 'lou' }), null);
    assert.equal(endFilmFile('t1', 'voyage', { authorId: '../x' }), null);
    assert.equal(endFilmFile('t1', 'voyage', undefined), null);
  });

  test('the notice says the trip, the stories and who published it', () => {
    const notice = endFilmNotice('t1', corse, 5, 'Lou');
    assert.equal(notice.title, 'Corse : le film du voyage');
    assert.equal(notice.body, 'Fait avec 5 stories, par Lou. Touche pour le voir.');
    assert.equal(notice.tripId, 't1');
    assert.equal(endFilmNotice('t1', corse, 1, null).body, 'Fait avec 1 story, par le créateur du voyage. Touche pour le voir.');
    assert.equal(endFilmNotice('t1', corse, null, 'Lou').body, 'Par Lou. Touche pour le voir.');
  });

  test('the followers with the app are told once, its author left out', async () => {
    await family();
    await db.doc('trips/t1').set(corse);
    const { sent, send } = fakeSender();
    assert.equal(await notifyEndFilm(db, send, 't1', { authorId: 'lou', authorName: 'Lou', storyCount: 4 }), 2);
    assert.deepEqual(sent.map((s) => s.token).sort(), ['token-ines', 'token-sam']);
    assert.equal(await notifyEndFilm(db, send, 'gone', { authorId: 'lou' }), 0);
    assert.equal(await notifyEndFilm(db, send, 't1', undefined), 0);
  });
});

describe('le rappel du soir', () => {
  test('who added photos and put nothing in the story', () => {
    const story = { items: { lou: { photos: ['lou_1'], videos: [] }, sam: { photos: [], videos: [] } } };
    const targets = storyReminderTargets(['lou', 'sam', 'noe'], ['lou', 'sam', 'sam', 'ines'], story);
    assert.deepEqual([...targets.entries()], [['sam', 2]]);
    assert.deepEqual([...storyReminderTargets(['lou'], ['lou'], undefined).entries()], [['lou', 1]]);
  });

  test('the words, with or without a story begun', () => {
    assert.equal(storyReminderNotice('t1', corse, 3, false).title, 'Corse : ta story du jour ?');
    assert.equal(storyReminderNotice('t1', corse, 3, false).body, "Tu as ajouté 3 photos aujourd'hui. Touche pour partager ta story.");
    assert.equal(storyReminderNotice('t1', corse, 1, false).body, "Tu as ajouté 1 photo aujourd'hui. Touche pour partager ta story.");
    assert.equal(storyReminderNotice('t1', corse, 1, true).body, 'Ajoute tes photos à la story de Corse. Touche pour les choisir.');
    assert.equal(storyReminderNotice('t1', corse, 1, true).channel, 'storyReminder');
  });

  test('at 20 h only, once an evening, to the participants concerned', async () => {
    await family();
    // 12 July 2027 at 20 h 05 in Paris (18 h 05 UTC, summer time).
    const evening = new Date('2027-07-12T18:05:00Z');
    await db.doc('trips/t1').set({ ...corse, startDate: '2027-07-10', endDate: '2027-07-20' });
    await db.doc('trips/old').set({ ...corse, title: 'Bretagne', startDate: '2027-06-01', endDate: '2027-06-05' });
    const at = Timestamp.fromDate(new Date('2027-07-12T10:00:00Z'));
    await db.doc('trips/t1/photos/lou_1').set({ authorId: 'lou', createdAt: at });
    await db.doc('trips/t1/photos/sam_1').set({ authorId: 'sam', createdAt: at });
    await db.doc('trips/t1/photos/ines_1').set({ authorId: 'ines', createdAt: at });
    await db.doc('trips/t1/photos/lou_2').set({ authorId: 'lou', createdAt: Timestamp.fromDate(new Date('2027-07-11T10:00:00Z')) });
    await db.doc('trips/t1/stories/2027-07-12').set({ authorId: 'lou', items: { lou: { photos: ['lou_1'], videos: [] } } });
    const { sent, send } = fakeSender();
    assert.equal(await sendStoryReminders(db, send, new Date('2027-07-12T17:05:00Z')), 0);
    assert.equal(await sendStoryReminders(db, send, evening), 1);
    assert.deepEqual(sent.map((s) => s.token), ['token-sam']);
    assert.equal(sent[0].notice.body, 'Ajoute tes photos à la story de Corse. Touche pour les choisir.');
    assert.equal(await sendStoryReminders(db, send, new Date('2027-07-12T18:35:00Z')), 0);
  });
});
