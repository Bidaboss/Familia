// « À apporter » dans la gazette (récit 155): bringLists/{eventId} follows the lines of an event.
// Runs against the Firestore emulator. Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore as adminFirestore, Timestamp } from 'firebase-admin/firestore';
import { asFamily, getFirestore } from '../src/familyScope';
import { BRING_LISTS, bringChanges, moveBringList, sendBringNotices, summaryNotice, syncBringList } from '../src/bringLists';
import type { Notice } from '../src/logic';
import type { Sender } from '../src/store';
import { deleteEventAnswers, releaseBringOf } from '../src/store';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

// asFamily and getFirestore() use the default app, as the deployed functions do.
const app = initializeApp({ projectId: 'demo-familia' });
const db = adminFirestore(app);
after(() => deleteApp(app));

const event = { title: 'Raclette', date: '2026-12-26', authorId: 'camille', authorName: 'Camille' };

function line(label: string, createdAt: number, extra: Record<string, unknown> = {}) {
  return { label, authorId: 'camille', takerId: null, takerName: null, createdAt: Timestamp.fromMillis(createdAt), updatedAt: Timestamp.fromMillis(createdAt), ...extra };
}

beforeEach(async () => {
  await db.recursiveDelete(db.collection('members'));
  await db.recursiveDelete(db.collection('events'));
  await db.recursiveDelete(db.collection(BRING_LISTS));
  await db.recursiveDelete(db.collection('families'));
  await db.doc('events/e1').set(event);
});

describe('the list of an event', () => {
  test('is born with the first line and counts what is taken', async () => {
    await db.doc('events/e1/bring/b1').set(line('Le pain', 2000));
    await db.doc('events/e1/bring/b2').set(line('Le fromage', 1000, { takerId: 'ines', takerName: 'Inès' }));
    await db.doc('events/e1/bring/b3').set(line('Les boissons', 3000, { many: true, takerIds: [] }));
    await syncBringList(db, 'e1');
    const list = await db.doc(`${BRING_LISTS}/e1`).get();
    assert.equal(list.get('date'), '2026-12-26');
    assert.equal(list.get('lines'), 3);
    assert.equal(list.get('taken'), 1);
    assert.equal((list.get('firstAt') as Timestamp).toMillis(), 1000);
  });

  test('a line « plusieurs possibles » counts as taken from its first taker', async () => {
    await db.doc('events/e1/bring/b1').set(line('Les boissons', 1000, { many: true, takerIds: ['ines'] }));
    await syncBringList(db, 'e1');
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).get('taken'), 1);
  });

  test('keeps its first time while it lives, and goes with its last line', async () => {
    await db.doc('events/e1/bring/b1').set(line('Le pain', 5000));
    await syncBringList(db, 'e1');
    await db.doc('events/e1/bring/b0').set(line('Le vin', 9000));
    await db.doc('events/e1/bring/b1').delete();
    await syncBringList(db, 'e1');
    assert.equal(((await db.doc(`${BRING_LISTS}/e1`).get()).get('firstAt') as Timestamp).toMillis(), 5000);
    await db.doc('events/e1/bring/b0').delete();
    await syncBringList(db, 'e1');
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).exists, false);
  });

  test('follows the event to its new day, and leaves with it', async () => {
    await db.doc('events/e1/bring/b1').set(line('Le pain', 1000));
    await syncBringList(db, 'e1');
    await moveBringList(db, 'e1', '2026-12-26', '2026-12-27');
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).get('date'), '2026-12-27');
    await deleteEventAnswers(db, 'e1');
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).exists, false);
  });

  test('an event without a list gets none when it moves', async () => {
    await moveBringList(db, 'e1', '2026-12-26', '2026-12-27');
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).exists, false);
  });
});

describe('another family', () => {
  test('keeps its list in its own folder, never in today\'s family', async () => {
    await db.doc('families/f2').set({ name: 'Famille 2' });
    await db.doc('families/f2/events/e1').set(event);
    await db.doc('families/f2/events/e1/bring/b1').set(line('Le pain', 1000));
    await asFamily('f2', () => syncBringList(getFirestore(), 'e1'));
    assert.equal((await db.doc(`families/f2/${BRING_LISTS}/e1`).get()).get('lines'), 1);
    assert.equal((await db.doc(`${BRING_LISTS}/e1`).get()).exists, false);
  });
});

describe('a member who leaves', () => {
  test('leaves the takers of « plusieurs possibles », in their family only', async () => {
    await db.doc('events/e1/bring/b1').set(line('Les boissons', 1000, { many: true, takerIds: ['ines', 'camille'] }));
    await db.doc('families/f2').set({ name: 'Famille 2' });
    await db.doc('families/f2/events/e1/bring/b1').set(line('Les boissons', 1000, { many: true, takerIds: ['ines'] }));
    await releaseBringOf(db, 'ines');
    assert.deepEqual((await db.doc('events/e1/bring/b1').get()).get('takerIds'), ['camille']);
    assert.deepEqual((await db.doc('families/f2/events/e1/bring/b1').get()).get('takerIds'), ['ines']);
  });
});

// --- Notifications (PR 3) -------------------------------------------------------------------------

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

async function family() {
  for (const [id, name, profile] of [['camille', 'Camille', 'adult'], ['ines', 'Inès', 'adult'], ['noe', 'Noé', 'adult'], ['lou', 'Lou', 'childWithApp'], ['jules', 'Jules', 'childWithoutApp']]) {
    await db.doc(`members/${id}`).set(member(name, profile));
    await db.doc(`members/${id}/devices/token-${id}`).set({ createdAt: new Date() });
  }
  for (const [id, status] of [['ines', 'yes'], ['noe', 'maybe'], ['lou', 'yes'], ['jules', 'yes'], ['camille', 'yes']]) {
    await db.doc(`events/e1/rsvps/${id}`).set({ status, answeredBy: id, updatedAt: new Date() });
  }
}

// 2026-12-17 at 18 h 42 in Paris.
const NOW = new Date('2026-12-17T17:42:00Z');

describe('the notice of a new list', () => {
  test('leaves 10 minutes after the first line, once, to those who come or may come, never to its author', async () => {
    await family();
    await db.doc('events/e1/bring/b1').set(line('Le pain', NOW.getTime() - 12 * 60_000));
    await db.doc('events/e1/bring/b2').set(line('Le dessert', NOW.getTime() - 5 * 60_000));
    await syncBringList(db, 'e1');
    const early = fakeSender();
    await sendBringNotices(db, early.send, new Date(NOW.getTime() - 5 * 60_000));
    assert.equal(early.sent.length, 0);
    const { sent, send } = fakeSender();
    await sendBringNotices(db, send, NOW);
    assert.deepEqual(sent.map((s) => s.token).sort(), ['token-ines', 'token-lou', 'token-noe']);
    assert.equal(sent[0].notice.title, 'Raclette du 26 déc. : qui apporte quoi ?');
    assert.equal(sent[0].notice.body, 'Camille a fait la liste : 2 choses à apporter. Dis ce que tu prends.');
    assert.equal(sent[0].notice.eventId, 'e1');
    const again = fakeSender();
    await sendBringNotices(db, again.send, new Date(NOW.getTime() + 15 * 60_000));
    assert.equal(again.sent.length, 0);
  });
});

describe('the résumé of the organizer', () => {
  test('says what the guests did, one an hour at most, never what the organizer did', async () => {
    await family();
    await db.doc('events/e1/bring/b1').set(line('Le pain', 1000));
    await syncBringList(db, 'e1', bringChanges(undefined, line('Le pain', 1000)));
    const before = line('Le fromage', 2000);
    await db.doc('events/e1/bring/b2').set({ ...before, takerId: 'ines', takerName: 'Inès' });
    await syncBringList(db, 'e1', bringChanges(before, { ...before, takerId: 'ines', takerName: 'Inès' }));
    const added = { ...line('Une bouteille de crémant', 3000), authorId: 'noe', takerId: 'noe', takerName: 'Noé' };
    await db.doc('events/e1/bring/b3').set(added);
    await syncBringList(db, 'e1', bringChanges(undefined, added));
    await db.doc(`${BRING_LISTS}/e1`).update({ announced: true });
    const { sent, send } = fakeSender();
    await sendBringNotices(db, send, NOW);
    assert.deepEqual(sent.map((s) => s.token), ['token-camille']);
    assert.equal(sent[0].notice.title, 'Raclette du 26 déc. : 2 sur 3 pris');
    assert.equal(sent[0].notice.body, 'Inès apporte le fromage, Noé une bouteille de crémant. Noé a rajouté « une bouteille de crémant ».');
    const taken = { ...line('Le pain', 1000), takerId: 'noe', takerName: 'Noé' };
    await syncBringList(db, 'e1', bringChanges(line('Le pain', 1000), taken));
    const soon = fakeSender();
    await sendBringNotices(db, soon.send, new Date(NOW.getTime() + 30 * 60_000));
    assert.equal(soon.sent.length, 0);
    const later = fakeSender();
    await sendBringNotices(db, later.send, new Date(NOW.getTime() + 61 * 60_000));
    assert.equal(later.sent.length, 1);
  });

  test('a line taken then let go by the same guest says nothing', () => {
    const names = new Map([['ines', 'Inès']]);
    const changes = [{ kind: 'took' as const, label: 'Le pain', memberId: 'ines' }, { kind: 'left' as const, label: 'Le pain', memberId: 'ines' }];
    assert.equal(summaryNotice('e1', 'Raclette', '2026-12-26', 0, 1, changes, names), null);
    const left = summaryNotice('e1', 'Raclette', '2026-12-26', 0, 1, [{ kind: 'left', label: 'Le vin', memberId: 'ines' }], names);
    assert.equal(left?.body, "Inès n'apporte plus le vin.");
  });

  test('« plusieurs possibles »: each one who joins or leaves', () => {
    const before = { label: 'Les boissons', authorId: 'camille', many: true, takerIds: ['ines'] };
    assert.deepEqual(bringChanges(before, { ...before, takerIds: ['ines', 'noe'] }), [{ kind: 'took', label: 'Les boissons', memberId: 'noe' }]);
    assert.deepEqual(bringChanges(before, { ...before, takerIds: [] }), [{ kind: 'left', label: 'Les boissons', memberId: 'ines' }]);
    assert.deepEqual(bringChanges(before, undefined), []);
  });
});

describe('J-2', () => {
  // 24/12 at 10 h in Paris: the event of the 26th is in 2 days.
  const J2 = new Date('2026-12-24T09:00:00Z');

  test('brings the card back up once and tells those who come and took nothing', async () => {
    await family();
    await db.doc('events/e1/bring/b1').set(line('Le pain', 1000));
    await db.doc('events/e1/bring/b2').set(line('Le fromage', 2000, { takerId: 'ines', takerName: 'Inès' }));
    await syncBringList(db, 'e1');
    await db.doc(`${BRING_LISTS}/e1`).update({ announced: true });
    const early = fakeSender();
    await sendBringNotices(db, early.send, new Date('2026-12-24T06:00:00Z'));
    assert.equal(early.sent.length, 0);
    const { sent, send } = fakeSender();
    await sendBringNotices(db, send, J2);
    assert.deepEqual(sent.map((s) => s.token), ['token-lou']);
    assert.equal(sent[0].notice.title, 'Raclette du 26 déc. : il reste une chose à apporter');
    assert.equal(sent[0].notice.body, 'Le pain. Dis ce que tu prends.');
    const list = await db.doc(`${BRING_LISTS}/e1`).get();
    assert.equal((list.get('resurfacedAt') as Timestamp).toMillis(), J2.getTime());
    const again = fakeSender();
    await sendBringNotices(db, again.send, new Date(J2.getTime() + 15 * 60_000));
    assert.equal(again.sent.length, 0);
  });

  test('« Non concerné » is never reminded (19/12)', async () => {
    await family();
    await db.doc('events/e1/bring/b1').set(line('Le pain', 1000));
    await db.doc('events/e1/bringOut/lou').set({ saidBy: 'lou', updatedAt: Timestamp.fromMillis(0) });
    await syncBringList(db, 'e1');
    await db.doc(`${BRING_LISTS}/e1`).update({ announced: true });
    const { sent, send } = fakeSender();
    await sendBringNotices(db, send, J2);
    // Lou said it, Inès did not: only Inès is reminded.
    assert.deepEqual(sent.map((s) => s.token), ['token-ines']);
    assert.ok((await db.doc(`${BRING_LISTS}/e1`).get()).get('resurfacedAt'));
  });

  test('a list all taken does not come back up', async () => {
    await family();
    await db.doc('events/e1/bring/b1').set(line('Le pain', 1000, { takerId: 'ines', takerName: 'Inès' }));
    await syncBringList(db, 'e1');
    await db.doc(`${BRING_LISTS}/e1`).update({ announced: true });
    const { sent, send } = fakeSender();
    await sendBringNotices(db, send, J2);
    assert.equal(sent.length, 0);
    const list = await db.doc(`${BRING_LISTS}/e1`).get();
    assert.equal(list.get('j2Done'), true);
    assert.equal(list.get('resurfacedAt'), undefined);
  });
});
