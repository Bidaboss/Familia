// « Qui est-ce ? » v2 (récit 131): who answered, the early reveal, the reveal at the date and its
// single notice. Runs against the Firestore emulator (npm run test:functions in firebase/).
// Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
import { Notice } from '../src/logic';
import { Sender } from '../src/store';
import {
  announceDueWhoIsIt, announceWhoIsItIfRevealed, onWhoIsItGuess, revealEarlyIfAllAnswered, revealNotice, revealOldWhoIsItOnce,
  syncGuessers, WHO_IS_IT_V2_MARKER,
} from '../src/whoIsItReveal';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

const app = initializeApp({ projectId: 'demo-familia' }, 'who-is-it-reveal-test');
const db = getFirestore(app);
after(() => deleteApp(app));

/** Tuesday 1/12/2026 at 13 h in Paris; the date is Friday 4/12 at 18 h (17 h UTC). */
const NOW = new Date('2026-12-01T12:00:00Z');
const DATE = new Date('2026-12-04T17:00:00Z');
const NIGHT = new Date('2026-12-01T23:00:00Z');

function fakeSender() {
  const sent: { token: string; notice: Notice }[] = [];
  const send: Sender = async (token, notice) => {
    sent.push({ token, notice });
    return 'ok';
  };
  return { sent, send };
}

async function clear() {
  for (const c of ['whoIsIt', 'members', 'albumPhotos', 'albums', 'config', 'quietQueue', 'notifyLog', 'burstQueue']) {
    await db.recursiveDelete(db.collection(c));
  }
}

/** ines (the author), lou and sam with the app and a phone, bebe without the app. */
async function family() {
  for (const id of ['ines', 'lou', 'sam']) {
    await db.doc(`members/${id}`).set({ firstName: id, uid: `uid-${id}` });
    await db.doc(`members/${id}/devices/token-${id}`).set({ updatedAt: new Date() });
  }
  await db.doc('members/bebe').set({ firstName: 'Bébé', uid: null });
}

async function photo(extra: Record<string, unknown> = {}) {
  await db.doc('whoIsIt/w1').set({
    authorId: 'ines', authorName: 'Inès', hint: '', createdAt: Timestamp.fromDate(new Date('2026-11-30T09:00:00Z')),
    revealAt: Timestamp.fromDate(DATE), revealEarly: true, ...extra,
  });
}

async function guess(memberId: string) {
  await db.doc(`whoIsIt/w1/guesses/${memberId}`).set({ who: 'Papi', year: null, name: memberId, createdAt: Timestamp.fromDate(NOW) });
}

describe('the notice', () => {
  test('one line, on the souvenirs channel, opening the card', () => {
    const n = revealNotice('w1', 'Inès');
    assert.equal(n.body, 'Les réponses de la photo d\'Inès sont là.');
    assert.equal(revealNotice('w1', 'Lou').body, 'Les réponses de la photo de Lou sont là.');
    assert.equal(revealNotice('w1', ' ').body, 'Les réponses de la photo sont là.');
    assert.equal(n.channel, 'souvenirs');
    assert.equal(n.gazetteThreadId, 'whoisit:w1');
  });
});

describe('who answered and the early reveal', () => {
  beforeEach(async () => {
    await clear();
    await family();
  });

  test('who answered is kept on the photo, sorted, never what', async () => {
    await photo();
    await guess('sam');
    await guess('lou');
    assert.deepEqual(await syncGuessers(db, 'w1'), ['lou', 'sam']);
    assert.deepEqual((await db.doc('whoIsIt/w1').get()).get('guessers'), ['lou', 'sam']);
    assert.equal(await syncGuessers(db, 'gone'), null);
  });

  test('revealed early once every member with the app answered, the author and those without the app left out', async () => {
    await photo();
    await guess('lou');
    await syncGuessers(db, 'w1');
    assert.equal(await revealEarlyIfAllAnswered(db, 'w1', NOW), false);
    await guess('sam');
    await syncGuessers(db, 'w1');
    assert.equal(await revealEarlyIfAllAnswered(db, 'w1', NOW), true);
    assert.equal((await db.doc('whoIsIt/w1').get()).get('revealAt').toMillis(), NOW.getTime());
    assert.equal(await revealEarlyIfAllAnswered(db, 'w1', NOW), false);
  });

  test('never early when its author unticked it', async () => {
    await photo({ revealEarly: false });
    await guess('lou');
    await guess('sam');
    await syncGuessers(db, 'w1');
    assert.equal(await revealEarlyIfAllAnswered(db, 'w1', NOW), false);
  });

  test('the last answer reveals and tells the whole family once, author included', async () => {
    const { sent, send } = fakeSender();
    await photo();
    await guess('lou');
    await onWhoIsItGuess(db, send, 'w1', NOW);
    assert.equal(sent.length, 0);
    await guess('sam');
    await onWhoIsItGuess(db, send, 'w1', NOW);
    assert.deepEqual(sent.map((s) => s.token).sort(), ['token-ines', 'token-lou', 'token-sam']);
    // A guess written again later tells nobody twice.
    await onWhoIsItGuess(db, send, 'w1', NOW);
    assert.equal(sent.length, 3);
    assert.equal((await db.doc('albumPhotos/whoisit~w1~photo').get()).exists, true);
  });
});

describe('the reveal at the date', () => {
  beforeEach(async () => {
    await clear();
    await family();
  });

  test('nothing before the date; at 18 h the run of every 30 minutes tells the family once', async () => {
    const { sent, send } = fakeSender();
    await photo();
    assert.equal(await announceDueWhoIsIt(db, send, NOW), 0);
    assert.equal(sent.length, 0);
    assert.equal(await announceDueWhoIsIt(db, send, DATE), 1);
    assert.equal(sent.length, 3);
    assert.equal(await announceDueWhoIsIt(db, send, new Date(DATE.getTime() + 30 * 60 * 1000)), 0);
    assert.equal(sent.length, 3);
    assert.ok((await db.doc('whoIsIt/w1').get()).get('revealedAt'));
  });

  test('« Dévoiler maintenant »: told once, not again at the next run', async () => {
    const { sent, send } = fakeSender();
    await photo({ revealAt: Timestamp.fromDate(NOW) });
    assert.equal(await announceWhoIsItIfRevealed(db, send, 'w1', NOW), 3);
    assert.equal(await announceWhoIsItIfRevealed(db, send, 'w1', NOW), null);
    assert.equal(await announceDueWhoIsIt(db, send, NOW), 0);
    assert.equal(sent.length, 3);
  });

  test('revealed at night: the notice waits for 8 h (quiet hours)', async () => {
    const { sent, send } = fakeSender();
    await photo({ revealAt: Timestamp.fromDate(NIGHT) });
    await announceWhoIsItIfRevealed(db, send, 'w1', NIGHT);
    assert.equal(sent.length, 0);
    assert.equal((await db.doc('quietQueue/lou').get()).get('items').length, 1);
  });

  test('a photo from before v2 tells nobody, and goes into Moments once', async () => {
    const { sent, send } = fakeSender();
    await db.doc('whoIsIt/old').set({ authorId: 'ines', authorName: 'Inès', hint: '', createdAt: Timestamp.fromDate(new Date('2026-11-29T09:00:00Z')) });
    await photo();
    assert.equal(await announceWhoIsItIfRevealed(db, send, 'old', NOW), null);
    assert.equal(await announceDueWhoIsIt(db, send, NOW), 0);
    assert.equal(await revealOldWhoIsItOnce(db, NOW), 1);
    assert.equal(await revealOldWhoIsItOnce(db, NOW), null);
    assert.ok((await db.doc(WHO_IS_IT_V2_MARKER).get()).exists);
    assert.equal((await db.doc('albumPhotos/whoisit~old~photo').get()).exists, true);
    assert.equal((await db.doc('albumPhotos/whoisit~w1~photo').get()).exists, false);
    assert.equal(sent.length, 0);
  });
});
