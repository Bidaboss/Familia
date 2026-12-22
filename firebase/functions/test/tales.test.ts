// « L'histoire sans fin » (récits 158, 158 bis, 158 ter): the rules of the game kept by the server,
// the two notices, the reveal, « Pas cette fois », the souvenir, the hidden sentence, and each family
// apart. Against the Firestore emulator (npm run test:functions in firebase/). Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore as adminFirestore } from 'firebase-admin/firestore';
import { asFamily, getFirestore } from '../src/familyScope';
import type { Notice } from '../src/logic';
import type { Sender } from '../src/store';
import {
  advanceTales, bringBackTale, chosenEnd, cleanTaleText, deleteTaleStateOf, hideTaleLine, revealTale, skipTale, skipToEnd, stageCloseAt, startTale,
  TALE_ENDS, TALE_LINES, TALE_LOCK, TALES, taleRevealAt, taleWait, voteTaleEnd, writeTale, writeTaleEnd, type TaleCaller,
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
  for (const c of ['members', TALES, TALE_LINES, TALE_ENDS, TALE_LOCK, 'families', 'gazetteTileNotices', 'quietQueue', 'notifyLog', 'burstQueue']) {
    await db.recursiveDelete(db.collection(c));
  }
  for (const id of ['camille', 'ines', 'noe', 'lou']) {
    await db.doc(`members/${id}`).set({ firstName: id === 'ines' ? 'Inès' : id[0].toUpperCase() + id.slice(1), profile: 'adult', householdId: 'h1', parentIds: [], isAdmin: false, uid: `uid-${id}` });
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
    // The two last sentences, the oldest first, without their authors (l'admin, 20/12).
    assert.deepEqual(tale?.recent, ['Avec une échelle.', 'Enfin moi.']);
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

  test('at the 27th sentence the end is near, once; at the 30th the ends are written, no more sentences', async () => {
    const { sent, send } = fakeSender();
    const taleId = await begin('camille', send);
    sent.length = 0;
    const order = ['ines', 'noe', 'lou', 'camille'];
    for (let i = 1; i < 26; i++) assert.equal((await write(taleId, order[(i - 1) % 4], `Phrase ${i + 1}.`, undefined, send)).ok, true);
    assert.equal(sent.length, 0);
    assert.equal((await write(taleId, order[25 % 4], 'Phrase 27.', undefined, send)).ok, true);
    assert.deepEqual(tokens(sent), ['phone-camille', 'phone-ines', 'phone-lou', 'phone-noe']);
    assert.equal(sent[0][1].title, 'L\'histoire sans fin touche à sa fin');
    assert.equal(sent[0][1].body, 'Plus que 3 phrases. Puis chacun écrira sa fin.');
    assert.equal((await db.doc(`${TALES}/${taleId}`).get()).get('warned'), true);
    sent.length = 0;
    for (let i = 27; i < 29; i++) assert.equal((await write(taleId, order[(i - 1) % 4], `Phrase ${i + 1}.`, undefined, send)).ok, true);
    assert.equal(sent.length, 0);
    // The day before the 7th day rings no more.
    await advanceTales(db, send, new Date('2026-12-26T08:00:00Z'));
    assert.equal(sent.length, 0);
    assert.equal((await write(taleId, order[28 % 4], 'Phrase 30.', undefined, send)).ok, true);
    const tale = (await db.doc(`${TALES}/${taleId}`).get()).data();
    assert.equal(tale?.status, 'ending');
    assert.equal(tale?.count, 30);
    assert.equal(tale?.lines, undefined);
    assert.equal(tale?.endsCount, 0);
    assert.equal(tale?.endingAt.toDate().toISOString(), LATER.toISOString());
    assert.equal(tale?.votingAt.toDate().toISOString(), '2026-12-21T08:00:00.000Z');
    assert.equal(tale?.revealAt.toDate().toISOString(), '2026-12-22T08:00:00.000Z');
    assert.equal(sent.length, 4);
    assert.equal(sent[0][1].title, 'À toi d\'écrire la fin');
    assert.equal(sent[0][1].body, 'L\'histoire sans fin a besoin de ta fin, jusqu\'à demain 9 h.');
    assert.deepEqual(await write(taleId, 'ines', 'Trop tard.'), { ok: false, reason: 'closed' });
  });
});

/** Two sentences, then « Passer à la fin » by the admin principal: the ends are written. */
async function toEnding(send: Sender = fakeSender().send): Promise<string> {
  const taleId = await begin();
  await write(taleId, 'ines', 'Il était sur le toit.', 'jules');
  assert.deepEqual(await skipToEnd(db, send, ADMIN, taleId, LATER), { ok: true, taleId });
  return taleId;
}

const end = (taleId: string, by: string, text: string, forId?: string, send: Sender = fakeSender().send) =>
  writeTaleEnd(db, send, as(by), taleId, text, forId, LATER);
const vote = (taleId: string, by: string, key: unknown, forId?: string, send: Sender = fakeSender().send) =>
  voteTaleEnd(db, send, as(by), taleId, key, forId, LATER);
const taleOf = async (taleId: string) => (await db.doc(`${TALES}/${taleId}`).get()).data();
const mineOf = async (taleId: string, memberId: string) => (await db.doc(`${TALES}/${taleId}/mine/${memberId}`).get()).data();

/** Ends by camille, noe and lou, then the vote opens at its time (9 h the next day). */
async function toVoting(send: Sender = fakeSender().send): Promise<string> {
  const taleId = await toEnding();
  await end(taleId, 'camille', 'Fin de Camille.');
  await end(taleId, 'noe', 'Fin de Noé.');
  await end(taleId, 'lou', 'Fin de Lou.');
  assert.equal(await advanceTales(db, send, new Date('2026-12-21T08:00:00Z')), 1);
  return taleId;
}

describe('« Passer à la fin » (FIN-5)', () => {
  test('the admin principal only, from 2 sentences; who began it no longer ends it', async () => {
    const taleId = await begin();
    assert.deepEqual(await skipToEnd(db, fakeSender().send, ADMIN, taleId, LATER), { ok: false, reason: 'tooShort' });
    await write(taleId, 'ines', 'Suite.');
    assert.deepEqual(await skipToEnd(db, fakeSender().send, as('camille'), taleId, LATER), { ok: false, reason: 'notAllowed' });
    const { sent, send } = fakeSender();
    assert.deepEqual(await skipToEnd(db, send, ADMIN, taleId, LATER), { ok: true, taleId });
    // No notice of the day before: straight to the ends.
    assert.deepEqual(sent.map(([, n]) => n.title), Array(4).fill('À toi d\'écrire la fin'));
    assert.equal((await taleOf(taleId))?.status, 'ending');
    assert.deepEqual(await skipToEnd(db, send, ADMIN, taleId, LATER), { ok: false, reason: 'closed' });
  });

  test('no new story while the ends are written or voted', async () => {
    await toEnding();
    assert.deepEqual(await startTale(db, fakeSender().send, as('noe'), 'Autre début.', LATER), { ok: false, reason: 'open' });
  });
});

describe('the days of a story (every 30 minutes)', () => {
  test('the end is near the day before, the ends the 7th day, the vote, then the reveal; 5 notices at most', async () => {
    const { sent, send } = fakeSender();
    const taleId = await begin('camille', send);
    await write(taleId, 'ines', 'Suite.');
    assert.equal(await advanceTales(db, send, new Date('2026-12-26T07:30:00Z')), 0);
    assert.equal(await advanceTales(db, send, new Date('2026-12-26T08:00:00Z')), 1);
    assert.equal(sent.at(-1)?.[1].title, 'L\'histoire sans fin touche à sa fin');
    assert.equal(sent.at(-1)?.[1].body, 'Demain, on écrit la fin.');
    assert.equal(await advanceTales(db, send, new Date('2026-12-26T08:30:00Z')), 0);
    assert.equal(await advanceTales(db, send, new Date('2026-12-27T08:00:00Z')), 1);
    let tale = await taleOf(taleId);
    assert.equal(tale?.status, 'ending');
    assert.equal(tale?.votingAt.toDate().toISOString(), '2026-12-28T08:00:00.000Z');
    await end(taleId, 'noe', 'Et le chat dort encore.');
    await end(taleId, 'lou', 'Et tout le monde rit.');
    assert.equal(await advanceTales(db, send, new Date('2026-12-28T07:30:00Z')), 0);
    assert.equal(await advanceTales(db, send, new Date('2026-12-28T08:00:00Z')), 1);
    tale = await taleOf(taleId);
    assert.equal(tale?.status, 'voting');
    assert.equal(tale?.revealAt.toDate().toISOString(), '2026-12-29T08:00:00.000Z');
    assert.equal(sent.at(-1)?.[1].title, 'Choisis la meilleure fin');
    assert.equal(sent.at(-1)?.[1].body, '2 fins attendent ta voix, jusqu\'à demain 9 h.');
    assert.equal(await advanceTales(db, send, new Date('2026-12-29T08:00:00Z')), 1);
    tale = await taleOf(taleId);
    assert.equal(tale?.status, 'revealed');
    assert.ok(['Et le chat dort encore.', 'Et tout le monde rit.'].includes(tale?.end.text));
    assert.equal(tale?.otherEnds.length, 1);
    assert.equal(sent.at(-1)?.[1].title, 'L\'histoire sans fin est prête');
    assert.equal(sent.at(-1)?.[1].body, '2 phrases, 4 auteurs, et la fin choisie par la famille.');
    const perPhone = (t: string) => sent.filter(([token]) => token === t).length;
    assert.equal(perPhone('phone-ines'), 5);
    assert.equal(perPhone('phone-camille'), 4);
    assert.equal(perPhone('phone-jules'), 0);
  });

  test('a story of a single sentence goes away in silence at its 7th day', async () => {
    const { sent, send } = fakeSender();
    const alone = await begin('noe', send);
    sent.length = 0;
    await advanceTales(db, send, new Date('2026-12-27T08:00:00Z'));
    assert.equal((await db.doc(`${TALES}/${alone}`).get()).exists, false);
    assert.equal((await db.doc(`${TALE_LINES}/${alone}`).get()).exists, false);
    assert.equal((await db.doc(`${TALE_ENDS}/${alone}`).get()).exists, false);
    assert.equal((await db.doc(`${TALES}/${alone}/mine/noe`).get()).exists, false);
    // A single sentence: no notice the day before either (audit 21/12, F6), nothing after.
    assert.equal(sent.length, 0);
  });

  test('a single sentence the day before: no notice; a 2nd sentence later still brings it (F6)', async () => {
    const { sent, send } = fakeSender();
    const taleId = await begin('noe', send);
    sent.length = 0;
    assert.equal(await advanceTales(db, send, new Date('2026-12-26T08:00:00Z')), 0);
    assert.equal(sent.length, 0);
    assert.notEqual((await db.doc(`${TALES}/${taleId}`).get()).get('warned'), true);
    await write(taleId, 'ines', 'Suite.');
    assert.equal(await advanceTales(db, send, new Date('2026-12-26T10:00:00Z')), 1);
    assert.equal(sent.at(-1)?.[1].body, 'Demain, on écrit la fin.');
  });

  test('a story begun before the contest (revealAt only) has its ends at its old date', async () => {
    const taleId = await begin();
    await write(taleId, 'ines', 'Suite.');
    await db.doc(`${TALES}/${taleId}`).update({ endingAt: FieldValue.delete(), votingAt: FieldValue.delete(), revealAt: taleRevealAt(NOW) });
    assert.equal(await advanceTales(db, fakeSender().send, new Date('2026-12-27T08:00:00Z')), 1);
    assert.equal((await taleOf(taleId))?.status, 'ending');
  });
});

describe('writing the end', () => {
  test('each member writes one, changed until the vote; nobody else reads it', async () => {
    const taleId = await begin();
    assert.deepEqual(await end(taleId, 'noe', 'Trop tôt.'), { ok: false, reason: 'closed' });
    await write(taleId, 'ines', 'Suite.');
    await skipToEnd(db, fakeSender().send, ADMIN, taleId, LATER);
    assert.deepEqual(await end(taleId, 'noe', 'a'.repeat(201)), { ok: false, reason: 'text' });
    assert.deepEqual(await end(taleId, 'noe', 'Et le chat\nrevint.'), { ok: true, taleId });
    const first = await mineOf(taleId, 'noe');
    assert.equal(first?.end, 'Et le chat revint.');
    assert.match(first?.endKey, /^[0-9a-f]{12}$/);
    assert.deepEqual(await end(taleId, 'noe', 'Et le chat resta.'), { ok: true, taleId });
    const again = await mineOf(taleId, 'noe');
    assert.equal(again?.end, 'Et le chat resta.');
    assert.equal(again?.endKey, first?.endKey);
    const tale = await taleOf(taleId);
    assert.equal(tale?.endsCount, 1);
    assert.equal(tale?.ends, undefined);
    assert.ok(!JSON.stringify(tale).includes('resta'));
    assert.equal((await mineOf(taleId, 'lou'))?.end, undefined);
  });

  test('a parent writes the end of their child without the app; it shows on each parent\'s phone', async () => {
    const taleId = await toEnding();
    assert.deepEqual(await end(taleId, 'noe', 'Pas mon enfant.', 'jules'), { ok: false, reason: 'notAllowed' });
    assert.deepEqual(await end(taleId, 'jules', 'Seul.'), { ok: false, reason: 'notAllowed' });
    assert.deepEqual(await end(taleId, 'ines', 'La fin de Jules.', 'jules'), { ok: true, taleId });
    const mine = await mineOf(taleId, 'ines');
    assert.equal(mine?.kids.jules.end, 'La fin de Jules.');
    assert.equal(mine?.end, undefined);
    await end(taleId, 'ines', 'Ma fin à moi.');
    const both = await mineOf(taleId, 'ines');
    assert.equal(both?.end, 'Ma fin à moi.');
    assert.equal(both?.kids.jules.end, 'La fin de Jules.');
    assert.notEqual(both?.endKey, both?.kids.jules.endKey);
  });

  test('once everyone wrote one (the child by their parent), the vote opens at once', async () => {
    const { sent, send } = fakeSender();
    const taleId = await toEnding();
    for (const [by, forId] of [['camille'], ['noe'], ['lou'], ['ines']] as [string, string?][]) await end(taleId, by, `Une fin numéro ${by.length}${by[1]}.`, forId, send);
    assert.equal((await taleOf(taleId))?.status, 'ending');
    assert.equal(sent.length, 0);
    await end(taleId, 'ines', 'La fin du petit.', 'jules', send);
    const tale = await taleOf(taleId);
    assert.equal(tale?.status, 'voting');
    assert.equal(tale?.votingAt.toDate().toISOString(), LATER.toISOString());
    assert.equal(tale?.revealAt.toDate().toISOString(), '2026-12-21T08:00:00.000Z');
    assert.equal(tale?.ends.length, 5);
    for (const e of tale?.ends ?? []) assert.deepEqual(Object.keys(e).sort(), ['key', 'text']);
    assert.ok(!JSON.stringify(tale?.ends).match(/camille|ines|noe|lou|jules/));
    assert.equal(sent[0][1].title, 'Choisis la meilleure fin');
    assert.equal(sent[0][1].body, '5 fins attendent ta voix, jusqu\'à demain 9 h.');
    // No more ends.
    assert.deepEqual(await end(taleId, 'noe', 'Trop tard.'), { ok: false, reason: 'closed' });
  });

  test('no end: the story shows without one; a single end: chosen without a vote, shown at once', async () => {
    const { sent, send } = fakeSender();
    const none = await toEnding();
    await advanceTales(db, send, new Date('2026-12-21T08:00:00Z'));
    let tale = await taleOf(none);
    assert.equal(tale?.status, 'revealed');
    assert.equal(tale?.end, undefined);
    assert.equal(tale?.otherEnds, undefined);
    assert.equal(sent.at(-1)?.[1].body, '2 phrases, 2 auteurs. Qui a écrit quoi ?');
    sent.length = 0;
    const one = await toEnding();
    await end(one, 'lou', 'La seule fin.');
    await advanceTales(db, send, new Date('2026-12-21T08:00:00Z'));
    tale = await taleOf(one);
    assert.equal(tale?.status, 'revealed');
    assert.deepEqual(tale?.end, { text: 'La seule fin.', authorId: 'lou', authorName: 'Lou' });
    assert.equal(tale?.otherEnds, undefined);
    assert.deepEqual(sent.map(([, n]) => n.title), Array(4).fill('L\'histoire sans fin est prête'));
  });
});

describe('who is waited for (audit 21/12, F7)', () => {
  test('an adult never signed in is not waited for, nor a child whose only parent never signed in', async () => {
    await db.doc('members/lou').update({ uid: FieldValue.delete() });
    await db.doc('members/zia').set({ firstName: 'Zia', profile: 'childWithoutApp', householdId: 'h2', parentIds: ['lou'] });
    const taleId = await toEnding();
    for (const by of ['camille', 'noe']) await end(taleId, by, `Une fin de ${by}.`);
    await end(taleId, 'ines', 'Une fin d\'Inès.');
    assert.equal((await taleOf(taleId))?.status, 'ending');
    await end(taleId, 'ines', 'La fin du petit.', 'jules');
    assert.equal((await taleOf(taleId))?.status, 'voting');
  });
});

describe('a stage lasts at least 12 hours (audit 21/12, F8)', () => {
  test('9 h the next day, or the day after when less than 12 h are left', () => {
    assert.deepEqual(stageCloseAt(new Date('2026-12-20T08:00:00Z')), { at: new Date('2026-12-21T08:00:00Z'), later: false });
    assert.deepEqual(stageCloseAt(new Date('2026-12-20T19:59:00Z')), { at: new Date('2026-12-21T08:00:00Z'), later: false });
    assert.deepEqual(stageCloseAt(new Date('2026-12-20T22:00:00Z')), { at: new Date('2026-12-22T08:00:00Z'), later: true });
    assert.deepEqual(stageCloseAt(new Date('2026-12-20T23:30:00Z')), { at: new Date('2026-12-22T08:00:00Z'), later: false });
  });

  test('« Passer à la fin » at 21 h 30: the ends until the day after tomorrow, and the notice says so', async () => {
    const taleId = await begin();
    await write(taleId, 'ines', 'Suite.');
    const { sent, send } = fakeSender();
    await skipToEnd(db, send, ADMIN, taleId, new Date('2026-12-20T20:30:00Z')); // 21 h 30, before « Calme la nuit »
    assert.equal((await taleOf(taleId))?.votingAt.toDate().toISOString(), '2026-12-22T08:00:00.000Z');
    assert.equal(sent[0][1].body, 'L\'histoire sans fin a besoin de ta fin, jusqu\'à après-demain 9 h.');
  });
});

describe('the vote', () => {
  test('never for one\'s own end, changed until it closes, secret', async () => {
    const taleId = await toVoting();
    const keyOf = async (by: string) => (await mineOf(taleId, by))?.endKey as string;
    const [camille, noe, lou] = [await keyOf('camille'), await keyOf('noe'), await keyOf('lou')];
    assert.deepEqual(await vote(taleId, 'noe', noe), { ok: false, reason: 'own' });
    assert.deepEqual(await vote(taleId, 'noe', 'nope'), { ok: false, reason: 'closed' });
    assert.deepEqual(await vote(taleId, 'noe', lou), { ok: true, taleId });
    assert.deepEqual(await vote(taleId, 'noe', camille), { ok: true, taleId });
    assert.equal((await mineOf(taleId, 'noe'))?.vote, camille);
    const tale = await taleOf(taleId);
    assert.ok(!JSON.stringify(tale).includes('votes'));
    assert.equal((await mineOf(taleId, 'lou'))?.vote, undefined);
  });

  test('a parent votes for their child too; the child never for their own end', async () => {
    const taleId = await toEnding();
    await end(taleId, 'ines', 'Fin de Jules.', 'jules');
    await end(taleId, 'lou', 'Fin de Lou.');
    await advanceTales(db, fakeSender().send, new Date('2026-12-21T08:00:00Z'));
    const mine = await mineOf(taleId, 'ines');
    const jules = mine?.kids.jules.endKey as string;
    const lou = (await mineOf(taleId, 'lou'))?.endKey as string;
    assert.deepEqual(await vote(taleId, 'ines', jules, 'jules'), { ok: false, reason: 'own' });
    assert.deepEqual(await vote(taleId, 'noe', lou, 'jules'), { ok: false, reason: 'notAllowed' });
    assert.deepEqual(await vote(taleId, 'ines', lou, 'jules'), { ok: true, taleId });
    // The parent's own voice may go to the child's end.
    assert.deepEqual(await vote(taleId, 'ines', jules), { ok: true, taleId });
    const after = await mineOf(taleId, 'ines');
    assert.equal(after?.vote, jules);
    assert.equal(after?.kids.jules.vote, lou);
    assert.equal(after?.kids.jules.end, 'Fin de Jules.');
  });

  test('once everyone voted, the story shows: the end with the most votes, the others mixed, no number', async () => {
    const { sent, send } = fakeSender();
    const taleId = await toVoting();
    const keyOf = async (by: string) => (await mineOf(taleId, by))?.endKey as string;
    const [noe, lou] = [await keyOf('noe'), await keyOf('lou')];
    await vote(taleId, 'camille', lou, undefined, send);
    await vote(taleId, 'noe', lou, undefined, send);
    await vote(taleId, 'lou', noe, undefined, send);
    await vote(taleId, 'ines', noe, undefined, send);
    assert.equal((await taleOf(taleId))?.status, 'voting');
    await vote(taleId, 'ines', lou, 'jules', send);
    const tale = await taleOf(taleId);
    assert.equal(tale?.status, 'revealed');
    assert.deepEqual(tale?.end, { text: 'Fin de Lou.', authorId: 'lou', authorName: 'Lou' });
    assert.deepEqual(tale?.otherEnds.map((e: { authorId: string }) => e.authorId).sort(), ['camille', 'noe']);
    assert.equal(tale?.ends, undefined);
    assert.ok(!JSON.stringify(tale).match(/vote/i));
    assert.equal((await db.doc(`${TALE_ENDS}/${taleId}`).get()).exists, false);
    assert.equal(sent.length, 4);
    // The authors of the ends not chosen count too: camille and jules wrote, noe and lou ended.
    assert.equal(tale?.authorCount, 4);
    assert.equal(sent[0][1].body, '2 phrases, 4 auteurs, et la fin choisie par la famille.');
    assert.deepEqual(await vote(taleId, 'noe', lou), { ok: false, reason: 'closed' });
  });

  test('once revealed, no « mine » keeps an end, a key or a vote, a child\'s included (audit sécurité F1)', async () => {
    const taleId = await toEnding();
    await end(taleId, 'ines', 'Fin de Jules.', 'jules');
    await end(taleId, 'lou', 'Fin de Lou.');
    await advanceTales(db, fakeSender().send, new Date('2026-12-21T08:00:00Z'));
    const lou = (await mineOf(taleId, 'lou'))?.endKey as string;
    const jules = (await mineOf(taleId, 'ines'))?.kids.jules.endKey as string;
    await vote(taleId, 'ines', lou, 'jules');
    await vote(taleId, 'noe', jules);
    await advanceTales(db, fakeSender().send, new Date('2026-12-22T08:30:00Z'));
    assert.equal((await taleOf(taleId))?.status, 'revealed');
    const mines = await db.collection(`${TALES}/${taleId}/mine`).get();
    assert.ok(mines.size > 0);
    for (const m of mines.docs) {
      for (const field of ['end', 'endKey', 'vote', 'kids']) assert.equal(m.get(field), undefined, `${m.id} keeps ${field}`);
    }
  });

  test('a child\'s end keeps who wrote it for them once revealed', async () => {
    const taleId = await toEnding();
    await end(taleId, 'ines', 'Fin de Jules.', 'jules');
    await advanceTales(db, fakeSender().send, new Date('2026-12-21T08:00:00Z'));
    assert.deepEqual((await taleOf(taleId))?.end, { text: 'Fin de Jules.', authorId: 'jules', authorName: 'Jules', byId: 'ines', byName: 'Inès' });
  });

  test('a tie, or no vote at all, is drawn by lot among those', () => {
    const ends = new Map([['a', { key: 'ka' }], ['b', { key: 'kb' }], ['c', { key: 'kc' }]]);
    const tie = new Map([['x', 'ka'], ['y', 'kb'], ['z', 'gone']]);
    const seenTie = new Set<string | null>();
    const seenNone = new Set<string | null>();
    for (let i = 0; i < 200; i++) {
      seenTie.add(chosenEnd(ends, tie));
      seenNone.add(chosenEnd(ends, new Map()));
    }
    assert.deepEqual([...seenTie].sort(), ['a', 'b']);
    assert.deepEqual([...seenNone].sort(), ['a', 'b', 'c']);
    assert.equal(chosenEnd(ends, new Map([['x', 'kc'], ['y', 'kc'], ['z', 'ka']])), 'c');
    assert.equal(chosenEnd(new Map(), tie), null);
  });
});

describe('the reveal', () => {
  test('every sentence with its author, one notice to all, once', async () => {
    const taleId = await begin();
    await write(taleId, 'ines', 'Il était sur le toit.', 'jules');
    const { sent, send } = fakeSender();
    assert.equal(await revealTale(db, send, taleId, LATER), true);
    assert.deepEqual(tokens(sent), ['phone-camille', 'phone-ines', 'phone-lou', 'phone-noe']);
    assert.equal(sent[0][1].title, 'L\'histoire sans fin est prête');
    assert.equal(sent[0][1].body, '2 phrases, 2 auteurs. Qui a écrit quoi ?');
    const tale = await taleOf(taleId);
    assert.equal(tale?.status, 'revealed');
    assert.equal(tale?.starterId, 'camille');
    assert.equal(tale?.starterName, 'Camille');
    assert.equal(tale?.authorCount, 2);
    assert.deepEqual(tale?.lines, [
      { text: 'Un matin, le chat avait disparu.', authorId: 'camille', authorName: 'Camille' },
      { text: 'Il était sur le toit.', authorId: 'jules', authorName: 'Jules', byId: 'ines', byName: 'Inès' },
    ]);
    assert.equal(await revealTale(db, send, taleId, LATER), false);
    assert.equal(sent.length, 4);
    assert.equal((await startTale(db, fakeSender().send, as('noe'), 'Nouveau.', LATER)).ok, true);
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

  test('« Pas cette fois » of the end and of the vote are kept apart', async () => {
    const taleId = await toEnding();
    await skipTale(db, as('noe'), taleId);
    const mine = await mineOf(taleId, 'noe');
    assert.equal(mine?.skippedEnd, true);
    assert.equal(mine?.skipped, undefined);
    assert.equal(mine?.skippedVote, undefined);
  });

  test('brought back to the gazette once, by who began it or the admin principal, without a notice', async () => {
    const { sent, send } = fakeSender();
    const taleId = await begin();
    assert.deepEqual(await bringBackTale(db, as('camille'), taleId, LATER), { ok: false, reason: 'closed' });
    await write(taleId, 'ines', 'Suite.');
    await revealTale(db, send, taleId, LATER);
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
    await revealTale(db, fakeSender().send, taleId, LATER);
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
    await db.doc('families/f2/members/zoe').set({ firstName: 'Zoé', profile: 'adult', householdId: 'h9', parentIds: [], uid: 'uid-zoe' });
    await db.doc('families/f2/members/max').set({ firstName: 'Max', profile: 'adult', householdId: 'h9', parentIds: [], uid: 'uid-max' });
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
    // Its ends and votes stay there too.
    assert.deepEqual(await asFamily('f2', () => writeTale(getFirestore(), send, as('max'), f2Tale, 'Suite.', 1, undefined, LATER)), { ok: true, taleId: f2Tale });
    assert.deepEqual(await asFamily('f2', () => skipToEnd(getFirestore(), send, ADMIN, f2Tale, LATER)), { ok: true, taleId: f2Tale });
    assert.deepEqual(await asFamily('f2', () => writeTaleEnd(getFirestore(), send, as('ines'), f2Tale, 'Intruse.', undefined, LATER)), { ok: false, reason: 'notAllowed' });
    assert.deepEqual(await writeTaleEnd(db, send, as('ines'), f2Tale, 'Intruse.', undefined, LATER), { ok: false, reason: 'closed' });
    assert.deepEqual(await asFamily('f2', () => writeTaleEnd(getFirestore(), send, as('zoe'), f2Tale, 'Fin de Zoé.', undefined, LATER)), { ok: true, taleId: f2Tale });
    assert.equal((await db.doc(`families/f2/${TALE_ENDS}/${f2Tale}`).get()).exists, true);
    assert.equal((await db.doc(`${TALE_ENDS}/${f2Tale}`).get()).exists, false);
  });
});
