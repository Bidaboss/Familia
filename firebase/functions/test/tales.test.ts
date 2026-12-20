// « L'histoire sans fin » (récits 158, 158 bis, 158 ter): the rules of the game kept by the server,
// the two notices, the reveal, « Pas cette fois », the souvenir, the hidden sentence, and each family
// apart. Against the Firestore emulator (npm run test:functions in firebase/). Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore as adminFirestore } from 'firebase-admin/firestore';
import { asFamily, getFirestore } from '../src/familyScope';
import type { Notice } from '../src/logic';
import type { Sender } from '../src/store';
import {
  bringBackTale, cleanTaleText, deleteTaleStateOf, hideTaleLine, revealDueTales, revealTaleNow, skipTale, startTale,
  TALE_LINES, TALE_LOCK, TALES, taleRevealAt, taleWait, writeTale, type TaleCaller,
} from '../src/tales';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

// asFamily and getFirestore() use the default app, as the deployed functions do.
const app = initializeApp({ projectId: 'demo-familia' });
const db = adminFirestore(app);
after(() => deleteApp(app));

/** Sunday 20/12/2026 at 12 h in Paris. */
const NOW = new Date('2026-12-20T11:00:00Z');
const LATER = new Date('2026-12-20T11:05:00Z');

const as = (memberId: string, isOwner = false): TaleCaller => ({ memberId, isOwner });
const ADMIN = { memberId: 'camille', isOwner: true };

function fakeSender() {
  const sent: [string, Notice][] = [];
  const send: Sender = async (token, notice) => {
    sent.push([token, notice]);
    return 'ok';
  };
  return { sent, send };
}
const tokens = (sent: [string, Notice][]) => sent.map(([token]) => token).sort();

beforeEach(async () => {
  for (const c of ['members', TALES, TALE_LINES, TALE_LOCK, 'families', 'gazetteTileNotices', 'quietQueue', 'notifyLog', 'burstQueue']) {
    await db.recursiveDelete(db.collection(c));
  }
  for (const id of ['camille', 'ines', 'noe', 'lou']) {
    await db.doc(`members/${id}`).set({ firstName: id === 'ines' ? 'Inès' : id[0].toUpperCase() + id.slice(1), profile: 'adult', householdId: 'h1', parentIds: [], isAdmin: false });
    await db.doc(`members/${id}/devices/phone-${id}`).set({});
  }
  await db.doc('members/jules').set({ firstName: 'Jules', profile: 'childWithoutApp', householdId: 'h1', parentIds: ['ines'] });
  await db.doc('members/jules/devices/phone-jules').set({});
});

async function begin(by = 'camille', send: Sender = fakeSender().send): Promise<string> {
  const answer = await startTale(db, send, as(by), 'Un matin, le chat avait disparu.', NOW);
  assert.equal(answer.ok, true);
  return (answer as { taleId: string }).taleId;
}

async function write(taleId: string, by: string, text: string, forId?: string, send: Sender = fakeSender().send) {
  const count = (await db.doc(`${TALES}/${taleId}`).get()).get('count');
  return writeTale(db, send, as(by), taleId, text, count, forId, LATER);
}

describe('the sentence and the wait', () => {
  test('a sentence is 1 to 200 characters, line breaks turned into spaces', () => {
    assert.equal(cleanTaleText('  Il était\n  une fois  '), 'Il était une fois');
    assert.equal(cleanTaleText('   \n '), null);
    assert.equal(cleanTaleText('a'.repeat(200))?.length, 200);
    assert.equal(cleanTaleText('a'.repeat(201)), null);
    assert.equal(cleanTaleText(12), null);
  });

  test('only the two last authors wait: 2 sentences for the last, 1 for the one before', () => {
    const lines = [{ authorId: 'a' }, { authorId: 'b' }, { authorId: 'c' }];
    assert.equal(taleWait(lines, 'c'), 2);
    assert.equal(taleWait(lines, 'b'), 1);
    assert.equal(taleWait(lines, 'a'), 0);
    assert.equal(taleWait([], 'a'), 0);
  });

  test('it shows at 9 h in Paris, 7 days after the day it began, winter and summer', () => {
    assert.equal(taleRevealAt(NOW).toISOString(), '2026-12-27T08:00:00.000Z');
    assert.equal(taleRevealAt(new Date('2027-07-01T21:30:00Z')).toISOString(), '2027-07-08T07:00:00.000Z');
  });
});

describe('beginning a story', () => {
  test('one notice to the family, never to who began it; the phone gets no author', async () => {
    const { sent, send } = fakeSender();
    const taleId = await begin('camille', send);
    assert.deepEqual(tokens(sent), ['phone-ines', 'phone-lou', 'phone-noe']);
    assert.equal(sent[0][1].title, 'L\'histoire sans fin commence');
    assert.equal(sent[0][1].body, 'À toi d\'écrire la suite ?');
    assert.equal(sent[0][1].gazetteThreadId, `tale:${taleId}`);
    assert.ok(!JSON.stringify(sent[0][1]).includes('amille'));
    const tale = (await db.doc(`${TALES}/${taleId}`).get()).data();
    assert.equal(tale?.status, 'open');
    assert.equal(tale?.count, 1);
    assert.equal(tale?.last, 'Un matin, le chat avait disparu.');
    assert.deepEqual(tale?.recent, ['Un matin, le chat avait disparu.']);
    assert.equal(tale?.lines, undefined);
    assert.equal(tale?.starterId, undefined);
    assert.ok(!JSON.stringify(tale).includes('camille'));
    assert.deepEqual((await db.doc(`${TALES}/${taleId}/mine/camille`).get()).data(), { started: true, lastAt: 1, skipped: false });
  });

  test('one story at a time in a family', async () => {
    await begin();
    assert.deepEqual(await startTale(db, fakeSender().send, as('noe'), 'Autre début.', NOW), { ok: false, reason: 'open' });
  });

  test('two beginnings at the same moment open one story only (lead test, 20/12)', async () => {
    const send = fakeSender().send;
    const answers = await Promise.all([
      startTale(db, send, as('noe'), 'Premier début.', NOW),
      startTale(db, send, as('lou'), 'Second début.', NOW),
      startTale(db, send, as('ines'), 'Troisième début.', NOW),
    ]);
    assert.equal(answers.filter((a) => a.ok).length, 1);
    assert.equal(answers.filter((a) => !a.ok && a.reason === 'open').length, 2);
    assert.equal((await db.collection(TALES).where('status', '==', 'open').get()).size, 1);
    assert.equal((await db.collection(TALE_LINES).get()).size, 1);
  });

  test('once the story is revealed, the lock lets the next one begin', async () => {
    const taleId = await begin();
    assert.equal((await db.doc(`${TALE_LOCK}/open`).get()).get('taleId'), taleId);
    await db.doc(`${TALES}/${taleId}`).update({ status: 'revealed' });
    assert.equal((await startTale(db, fakeSender().send, as('noe'), 'Nouveau.', LATER)).ok, true);
  });

  test('a child without the app, a stranger or an empty sentence cannot begin', async () => {
    const send = fakeSender().send;
    assert.deepEqual(await startTale(db, send, as('jules'), 'Bonjour.', NOW), { ok: false, reason: 'notAllowed' });
    assert.deepEqual(await startTale(db, send, { memberId: null, isOwner: true }, 'Bonjour.', NOW), { ok: false, reason: 'notAllowed' });
    assert.deepEqual(await startTale(db, send, as('noe'), '  ', NOW), { ok: false, reason: 'text' });
    assert.equal((await db.collection(TALES).get()).size, 0);
  });
});

describe('writing the next sentence', () => {
  test('one writes again only after 2 sentences of others (158 ter), no notice per sentence', async () => {
    const { sent, send } = fakeSender();
    const taleId = await begin();
    assert.deepEqual(await write(taleId, 'camille', 'Encore moi.'), { ok: false, reason: 'wait', missing: 2 });
    assert.deepEqual(await write(taleId, 'ines', 'Il était sur le toit.', undefined, send), { ok: true, taleId });
    assert.deepEqual(await write(taleId, 'camille', 'Encore moi.'), { ok: false, reason: 'wait', missing: 1 });
    assert.deepEqual(await write(taleId, 'ines', 'Et encore.'), { ok: false, reason: 'wait', missing: 2 });
    assert.deepEqual(await write(taleId, 'noe', 'Avec une échelle.', undefined, send), { ok: true, taleId });
    assert.deepEqual(await write(taleId, 'camille', 'Enfin moi.', undefined, send), { ok: true, taleId });
    assert.equal(sent.length, 0);
    const tale = (await db.doc(`${TALES}/${taleId}`).get()).data();
    assert.equal(tale?.count, 4);
    assert.equal(tale?.last, 'Enfin moi.');
    // The three last sentences, the oldest first, without their authors (l'admin, 20/12).
    assert.deepEqual(tale?.recent, ['Il était sur le toit.', 'Avec une échelle.', 'Enfin moi.']);
    assert.ok(!JSON.stringify(tale).includes('Un matin'));
    assert.equal((await db.doc(`${TALES}/${taleId}/mine/camille`).get()).get('lastAt'), 4);
    assert.equal((await db.doc(`${TALES}/${taleId}/mine/camille`).get()).get('started'), true);
    assert.equal((await db.doc(`${TALES}/${taleId}/mine/noe`).get()).get('lastAt'), 3);
  });

  test('written at the same time: the first passes, the other learns the new last sentence', async () => {
    const taleId = await begin();
    const a = await writeTale(db, fakeSender().send, as('ines'), taleId, 'Première arrivée.', 1, undefined, LATER);
    const b = await writeTale(db, fakeSender().send, as('noe'), taleId, 'Seconde.', 1, undefined, LATER);
    assert.equal(a.ok, true);
    assert.deepEqual(b, { ok: false, reason: 'moved', count: 2, last: 'Première arrivée.' });
    assert.equal((await db.doc(`${TALES}/${taleId}`).get()).get('count'), 2);
  });

  test('a parent writes for their child without the app: it counts for the child', async () => {
    const taleId = await begin();
    assert.deepEqual(await write(taleId, 'ines', 'Le chat miaulait.', 'jules'), { ok: true, taleId });
    // The child waits, its parent may still write for themselves.
    assert.deepEqual(await write(taleId, 'ines', 'Encore Jules.', 'jules'), { ok: false, reason: 'wait', missing: 2 });
    assert.deepEqual(await write(taleId, 'ines', 'Inès écrit.'), { ok: true, taleId });
    const secret = (await db.doc(`${TALE_LINES}/${taleId}`).get()).get('lines');
    assert.deepEqual(secret[1], { text: 'Le chat miaulait.', authorId: 'jules', byId: 'ines' });
    assert.equal((await db.doc(`${TALES}/${taleId}/mine/jules`).get()).get('lastAt'), 2);
  });

  test('nobody writes for a child who is not theirs, nor for an adult', async () => {
    const taleId = await begin();
    assert.deepEqual(await write(taleId, 'noe', 'Pour Jules.', 'jules'), { ok: false, reason: 'notAllowed' });
    assert.deepEqual(await write(taleId, 'ines', 'Pour Lou.', 'lou'), { ok: false, reason: 'notAllowed' });
    assert.equal((await db.doc(`${TALES}/${taleId}`).get()).get('count'), 1);
  });

  test('two equal sentences of the same author both stay', async () => {
    const taleId = await begin();
    for (const by of ['ines', 'noe', 'lou', 'ines']) assert.equal((await write(taleId, by, 'Miaou.')).ok, true);
    assert.equal((await db.doc(`${TALE_LINES}/${taleId}`).get()).get('lines').length, 5);
  });

  test('at 30 sentences the story shows at once', async () => {
    const { sent, send } = fakeSender();
    const taleId = await begin();
    const order = ['ines', 'noe', 'lou', 'camille'];
    for (let i = 1; i < 30; i++) assert.equal((await write(taleId, order[(i - 1) % 4], `Phrase ${i + 1}.`, undefined, send)).ok, true);
    const tale = (await db.doc(`${TALES}/${taleId}`).get()).data();
    assert.equal(tale?.status, 'revealed');
    assert.equal(tale?.lines.length, 30);
    assert.equal(sent.length, 4);
    assert.equal(sent[0][1].body, '30 phrases, 4 auteurs. Qui a écrit quoi ?');
    assert.deepEqual(await write(taleId, 'ines', 'Trop tard.'), { ok: false, reason: 'closed' });
  });
});

describe('the reveal', () => {
  test('by who began it, from 2 sentences: every sentence with its author, one notice to all', async () => {
    const taleId = await begin();
    assert.deepEqual(await revealTaleNow(db, fakeSender().send, as('camille'), taleId, LATER), { ok: false, reason: 'tooShort' });
    await write(taleId, 'ines', 'Il était sur le toit.', 'jules');
    assert.deepEqual(await revealTaleNow(db, fakeSender().send, as('noe'), taleId, LATER), { ok: false, reason: 'notAllowed' });
    const { sent, send } = fakeSender();
    assert.deepEqual(await revealTaleNow(db, send, as('camille'), taleId, LATER), { ok: true, taleId });
    assert.deepEqual(tokens(sent), ['phone-camille', 'phone-ines', 'phone-lou', 'phone-noe']);
    assert.equal(sent[0][1].title, 'L\'histoire sans fin est prête');
    assert.equal(sent[0][1].body, '2 phrases, 2 auteurs. Qui a écrit quoi ?');
    const tale = (await db.doc(`${TALES}/${taleId}`).get()).data();
    assert.equal(tale?.status, 'revealed');
    assert.equal(tale?.starterId, 'camille');
    assert.equal(tale?.starterName, 'Camille');
    assert.equal(tale?.authorCount, 2);
    assert.deepEqual(tale?.lines, [
      { text: 'Un matin, le chat avait disparu.', authorId: 'camille', authorName: 'Camille' },
      { text: 'Il était sur le toit.', authorId: 'jules', authorName: 'Jules', byId: 'ines', byName: 'Inès' },
    ]);
    // Once only.
    assert.deepEqual(await revealTaleNow(db, send, ADMIN, taleId, LATER), { ok: false, reason: 'closed' });
    assert.equal(sent.length, 4);
    // A new story may begin.
    assert.equal((await startTale(db, fakeSender().send, as('noe'), 'Nouveau.', LATER)).ok, true);
  });

  test('the admin principal reveals too', async () => {
    const taleId = await begin('ines');
    await write(taleId, 'noe', 'Suite.');
    assert.deepEqual(await revealTaleNow(db, fakeSender().send, ADMIN, taleId, LATER), { ok: true, taleId });
  });

  test('at its date, the run of every 30 minutes reveals it; a single sentence goes away in silence', async () => {
    const { sent, send } = fakeSender();
    const taleId = await begin();
    await write(taleId, 'ines', 'Suite.');
    assert.equal(await revealDueTales(db, send, new Date('2026-12-27T07:30:00Z')), 0);
    assert.equal(await revealDueTales(db, send, new Date('2026-12-27T08:00:00Z')), 1);
    assert.equal((await db.doc(`${TALES}/${taleId}`).get()).get('status'), 'revealed');
    assert.equal(sent.length, 4);
    sent.length = 0;
    const alone = await begin('noe');
    assert.equal(await revealDueTales(db, send, new Date('2027-01-01T08:00:00Z')), 0);
    assert.equal((await db.doc(`${TALES}/${alone}`).get()).exists, false);
    assert.equal((await db.doc(`${TALE_LINES}/${alone}`).get()).exists, false);
    assert.equal((await db.doc(`${TALES}/${alone}/mine/noe`).get()).exists, false);
    assert.equal(sent.length, 0);
  });
});

describe('Ma journée, the souvenir and the hidden sentence', () => {
  test('« Pas cette fois » is kept for that member and that story only', async () => {
    const taleId = await begin();
    assert.deepEqual(await skipTale(db, as('noe'), taleId), { ok: true, taleId });
    assert.equal((await db.doc(`${TALES}/${taleId}/mine/noe`).get()).get('skipped'), true);
    assert.equal((await db.doc(`${TALES}/${taleId}/mine/ines`).get()).exists, false);
    // Writing later keeps the choice.
    await write(taleId, 'noe', 'Je passe quand même.');
    assert.equal((await db.doc(`${TALES}/${taleId}/mine/noe`).get()).get('skipped'), true);
  });

  test('brought back to the gazette once, by who began it or the admin principal, without a notice', async () => {
    const { sent, send } = fakeSender();
    const taleId = await begin();
    assert.deepEqual(await bringBackTale(db, as('camille'), taleId, LATER), { ok: false, reason: 'closed' });
    await write(taleId, 'ines', 'Suite.');
    await revealTaleNow(db, send, as('camille'), taleId, LATER);
    sent.length = 0;
    assert.deepEqual(await bringBackTale(db, as('ines'), taleId, LATER), { ok: false, reason: 'notAllowed' });
    assert.deepEqual(await bringBackTale(db, as('camille'), taleId, LATER), { ok: true, taleId });
    assert.deepEqual(await bringBackTale(db, ADMIN, taleId, LATER), { ok: false, reason: 'already' });
    const tale = (await db.doc(`${TALES}/${taleId}`).get()).data();
    assert.equal(tale?.souvenirById, 'camille');
    assert.equal(tale?.souvenirByName, 'Camille');
    assert.equal(tale?.lines.length, 2);
    assert.equal(sent.length, 0);
  });

  test('the admin principal hides a sentence: no text, no author', async () => {
    const taleId = await begin('ines');
    await write(taleId, 'noe', 'Une bêtise.');
    await revealTaleNow(db, fakeSender().send, as('ines'), taleId, LATER);
    assert.deepEqual(await hideTaleLine(db, as('ines'), taleId, 1), { ok: false, reason: 'notAllowed' });
    assert.deepEqual(await hideTaleLine(db, ADMIN, taleId, 5), { ok: false, reason: 'closed' });
    assert.deepEqual(await hideTaleLine(db, ADMIN, taleId, 1), { ok: true, taleId });
    const lines = (await db.doc(`${TALES}/${taleId}`).get()).get('lines');
    assert.deepEqual(lines[1], { text: '', authorId: '', authorName: '', hidden: true });
    assert.equal(lines[0].text, 'Un matin, le chat avait disparu.');
  });

  test('a member removed: their « mine » goes', async () => {
    const taleId = await begin();
    await deleteTaleStateOf(db, 'camille');
    assert.equal((await db.doc(`${TALES}/${taleId}/mine/camille`).get()).exists, false);
  });
});

describe('each family apart (145 bis)', () => {
  test('a story of another family lives and rings there only', async () => {
    await db.doc('families/f2').set({ name: 'Famille 2' });
    await db.doc('families/f2/members/zoe').set({ firstName: 'Zoé', profile: 'adult', householdId: 'h9', parentIds: [] });
    await db.doc('families/f2/members/max').set({ firstName: 'Max', profile: 'adult', householdId: 'h9', parentIds: [] });
    await db.doc('families/f2/members/max/devices/phone-max').set({});
    await begin();
    const { sent, send } = fakeSender();
    const answer = await asFamily('f2', () => startTale(getFirestore(), send, as('zoe'), 'Ailleurs.', NOW));
    assert.equal(answer.ok, true);
    assert.deepEqual(tokens(sent), ['phone-max']);
    assert.ok(sent[0][1].title.startsWith('L\'histoire sans fin'));
    assert.equal((await db.collection(`families/f2/${TALES}`).get()).size, 1);
    assert.equal((await db.collection(TALES).get()).size, 1);
    // A member of the root family is not one of f2.
    const f2Tale = (answer as { taleId: string }).taleId;
    assert.deepEqual(await asFamily('f2', () => writeTale(getFirestore(), send, as('ines'), f2Tale, 'Intrus.', 1, undefined, LATER)), { ok: false, reason: 'notAllowed' });
    assert.deepEqual(await writeTale(db, send, as('ines'), f2Tale, 'Intrus.', 1, undefined, LATER), { ok: false, reason: 'closed' });
  });
});
