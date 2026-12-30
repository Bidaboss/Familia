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
  announceDueWhoIsIt, announceWhoIsItIfRevealed, onWhoIsItGuess, onWhoIsItJudged, revealEarlyIfAllAnswered, revealNotice,
  saidKey, syncGuessers, toJudge,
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

  test('a photo from before v2 tells nobody', async () => {
    const { sent, send } = fakeSender();
    await db.doc('whoIsIt/old').set({ authorId: 'ines', authorName: 'Inès', hint: '', createdAt: Timestamp.fromDate(new Date('2026-11-29T09:00:00Z')) });
    await photo();
    assert.equal(await announceWhoIsItIfRevealed(db, send, 'old', NOW), null);
    assert.equal(await announceDueWhoIsIt(db, send, NOW), 0);
    assert.equal(sent.length, 0);
  });
});

describe('several faces (30/12): what is left to judge', () => {
  const said = (names: string[], people: string[] = names.map(() => '')) => ({ who: names.join(', '), names, people });

  // The same examples as WhoIsItReviewTest.kt: the app writes these keys.
  test('one key per person of the list, else per text, case, accents and spaces aside', () => {
    assert.equal(saidKey('Mamie Jeanne', 'kin1'), 'p:kin1');
    assert.equal(saidKey('  La maman  de Zoé ! ', ''), 't:la maman de zoe');
    assert.equal(saidKey('Sa sœur', ''), 't:sa s ur');
    assert.equal(saidKey('???', ''), 't:???');
    // « Je ne connais pas »: nothing to judge.
    assert.equal(saidKey('  ', ''), null);
  });

  test('every answer waits for the author, a name of the list too: the app only proposes', () => {
    const guesses = [said(['Mamie Jeanne', ''], ['kin1', '']), said(['', 'La maman de Paul'])];
    assert.equal(toJudge(guesses, {}), 2);
    assert.equal(toJudge(guesses, { 0: { 'p:kin1': true } }), 1);
    assert.equal(toJudge(guesses, { 0: { 'p:kin1': true }, 1: { 't:la maman de paul': false } }), 0);
  });

  test('the same words on the same face are judged once; other words are to judge again', () => {
    const verdicts = { 0: { 't:la maman de paul': false } };
    assert.equal(toJudge([said(['La maman de Paul', '']), said(['la maman de paul', ''])], {}), 1);
    assert.equal(toJudge([said(['La maman de Paul', ''])], verdicts), 0);
    assert.equal(toJudge([said(['', 'La maman de Paul'])], verdicts), 1);
    assert.equal(toJudge([said(['La soeur de Paul', ''])], verdicts), 1);
  });

  test('a guess from an older app names no face: nothing to judge', () => {
    assert.equal(toJudge([{ who: 'Jeanne' }], {}), 0);
  });
});

describe('several faces (30/12): the early reveal waits for the author', () => {
  beforeEach(async () => {
    await clear();
    await family();
    await photo({ faces: [{ x: 0.2, y: 0.3 }] });
    await db.doc('whoIsIt/w1/answer/main').set({ who: 'Mamie Jeanne', year: null, names: ['Mamie Jeanne'], people: ['kin1'] });
  });
  const named = (memberId: string, name: string, person = '') => db.doc(`whoIsIt/w1/guesses/${memberId}`)
    .set({ who: name, year: null, name: memberId, names: [name], people: [person], createdAt: Timestamp.fromDate(NOW) });

  test('everyone answered, one text is left to judge: the last verdict reveals and tells once', async () => {
    const { sent, send } = fakeSender();
    await named('lou', 'Mamie Jeanne', 'kin1');
    await named('sam', 'La maman de Paul');
    await onWhoIsItGuess(db, send, 'w1', NOW);
    await onWhoIsItJudged(db, send, 'w1', NOW);
    // Only its author hears that it waits for them.
    assert.deepEqual(sent.map((s) => s.token), ['token-ines']);
    sent.length = 0;
    await db.doc('whoIsIt/w1/answer/verdicts').set({ verdicts: { 0: { 'p:kin1': true, 't:la maman de paul': true } } });
    await onWhoIsItJudged(db, send, 'w1', NOW);
    assert.equal(sent.length, 3);
    await onWhoIsItJudged(db, send, 'w1', NOW);
    assert.equal(sent.length, 3);
  });

  test('everything judged but someone has not answered: not yet', async () => {
    const { sent, send } = fakeSender();
    await named('lou', 'Mamie Jeanne', 'kin1');
    await onWhoIsItGuess(db, send, 'w1', NOW);
    await onWhoIsItJudged(db, send, 'w1', NOW);
    assert.equal(sent.length, 0);
  });

  test('everyone answered: its author is told once that the reveal waits for them', async () => {
    const { sent, send } = fakeSender();
    await named('lou', 'Mamie Jeanne', 'kin1');
    await onWhoIsItGuess(db, send, 'w1', NOW);
    assert.equal(sent.length, 0);
    await named('sam', 'La maman de Paul');
    await onWhoIsItGuess(db, send, 'w1', NOW);
    assert.deepEqual(sent.map((s) => s.token), ['token-ines']);
    assert.equal(sent[0].notice.body, 'Tout le monde a répondu. À toi de valider les réponses.');
    assert.equal(sent[0].notice.gazetteThreadId, 'whoisit:w1');
    // Someone changes their answer: not told again.
    await named('sam', 'Rosie');
    await onWhoIsItGuess(db, send, 'w1', NOW);
    assert.equal(sent.length, 1);
  });

  test('a photo that waits for its date does not hurry its author', async () => {
    const { sent, send } = fakeSender();
    await db.doc('whoIsIt/w1').update({ revealEarly: false });
    await named('lou', 'Mamie Jeanne', 'kin1');
    await named('sam', 'La maman de Paul');
    await onWhoIsItGuess(db, send, 'w1', NOW);
    assert.equal(sent.length, 0);
  });

  test('nobody knows anyone: the last answer reveals, with nothing for the author to do', async () => {
    const { sent, send } = fakeSender();
    await named('lou', '');
    await named('sam', '');
    await onWhoIsItGuess(db, send, 'w1', NOW);
    assert.equal(sent.length, 3);
  });

  test('at the date everything shows, judged or not', async () => {
    const { sent, send } = fakeSender();
    await named('sam', 'La maman de Paul');
    assert.equal(await announceDueWhoIsIt(db, send, DATE), 1);
    assert.equal(sent.length, 3);
  });
});
