// Les défis du mois (récit 35 ter): the list, the launch on the 1st, who takes part, the tree that
// blooms from the first member, the reminder of the 15th. Runs against the Firestore emulator. Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import {
  countDefiPost, defiOf, defiReminderOnce, growMissedMonths, launchDefiOfMonth, onDefiPost, onDefiPostEdited, previousMonth, runDefis, seedDefiListOnce,
  STARTING_LIST, uncountDefiPost,
} from '../src/defis';
import type { Sender } from '../src/store';
import { asFamily, scopedFirestore } from '../src/familyScope';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

const app = initializeApp({ projectId: 'demo-familia' }, 'defis-test');
const db = getFirestore(app);
after(() => deleteApp(app));

// 1 December 2026, 9 h 30 in Paris (8 h 30 UTC).
const FIRST = new Date('2026-12-01T08:30:00Z');

beforeEach(async () => {
  for (const c of ['defiList', 'defis', 'config', 'familyTree', 'members', 'engagementDigests', 'goodNews']) await db.recursiveDelete(db.collection(c));
});

async function list(...titles: string[]) {
  for (const [rank, title] of titles.entries()) {
    await db.collection('defiList').doc(`d${rank}`).set({ ...STARTING_LIST[0], title, rank, proposedMonth: null });
  }
}

describe('the rules of the month', () => {
  test('the month before', () => {
    assert.equal(previousMonth('2027-01'), '2026-12');
    assert.equal(previousMonth('2026-12'), '2026-11');
  });

  test('the starting list begins with Christmas and has twelve défis', () => {
    assert.equal(STARTING_LIST.length, 12);
    assert.equal(STARTING_LIST[0].title, 'Le mois de Noël');
    assert.ok(STARTING_LIST.every((d) => d.title.length <= 60));
  });
});

describe('the list', () => {
  test('filled once with the starting list, never again', async () => {
    assert.equal(await seedDefiListOnce(db, FIRST), 12);
    await db.recursiveDelete(db.collection('defiList'));
    assert.equal(await seedDefiListOnce(db, FIRST), 0);
    assert.equal((await db.collection('defiList').get()).size, 0);
  });

  test('another family gets its own starting list and its défi, the family of today already seeded', async () => {
    // asFamily reads the name of the family with the default app.
    const main = initializeApp({ projectId: 'demo-familia' });
    try {
      await getFirestore(main).doc('families/f2').set({ name: 'Famille 2' });
      assert.equal(await seedDefiListOnce(db, FIRST), 12);
      // The admin changed the list of the family of today: the new family gets it as it is now.
      const first = await db.collection('defiList').orderBy('rank').get();
      await first.docs[0].ref.update({ title: 'Le mois des crêpes', proposedMonth: '2026-11' });
      await first.docs[11].ref.delete();
      const f2 = scopedFirestore(db, 'f2');
      assert.equal(await asFamily('f2', () => seedDefiListOnce(f2, FIRST)), 11);
      const copied = await db.collection('families/f2/defiList').orderBy('rank').get();
      assert.equal(copied.docs[0].get('title'), 'Le mois des crêpes');
      assert.equal(copied.docs[0].get('proposedMonth'), null);
      assert.equal(await asFamily('f2', () => seedDefiListOnce(f2, FIRST)), 0);
      // The month of the copy, f2 gets the défi of the family of today (not the first of its list).
      const launchTime = new Date('2026-12-01T09:30:00Z');
      assert.ok(await launchDefiOfMonth(db, launchTime));
      const rootTitle = (await db.doc('defis/2026-12').get()).get('title');
      assert.notEqual(rootTitle, 'Le mois des crêpes');
      assert.ok(await asFamily('f2', () => launchDefiOfMonth(f2, launchTime)));
      assert.equal((await db.doc('families/f2/defis/2026-12').get()).get('title'), rootTitle);
    } finally {
      await db.recursiveDelete(db.collection('families'));
      await deleteApp(main);
    }
  });

  test('a list the admin already started is kept as it is', async () => {
    await list('Le mois des crêpes');
    assert.equal(await seedDefiListOnce(db, FIRST), 0);
    assert.equal((await db.collection('defiList').get()).size, 1);
  });
});

describe('the launch', () => {
  test('not before 9 h on the 1st, then the first of the list, once', async () => {
    await list('Premier', 'Second');
    assert.equal(await launchDefiOfMonth(db, new Date('2026-12-01T07:00:00Z')), null);
    assert.equal(await launchDefiOfMonth(db, FIRST), '2026-12');
    assert.equal(await launchDefiOfMonth(db, FIRST), null);
    const defi = await db.doc('defis/2026-12').get();
    assert.equal(defi.get('title'), 'Premier');
    assert.deepEqual(defi.get('participantIds'), []);
    assert.equal((await db.doc('defiList/d0').get()).get('proposedMonth'), '2026-12');
    assert.equal((await db.doc('defiList/d1').get()).get('proposedMonth'), null);
  });

  test('the order is the rank, and a défi already proposed is skipped', async () => {
    await list('A', 'B', 'C');
    await db.doc('defiList/d0').update({ proposedMonth: '2026-11' });
    await db.doc('defiList/d2').update({ rank: -1 });
    assert.equal(await launchDefiOfMonth(db, FIRST), '2026-12');
    assert.equal((await db.doc('defis/2026-12').get()).get('title'), 'C');
  });

  test('launched late in the month if the 1st was missed', async () => {
    await list('Premier');
    assert.equal(await launchDefiOfMonth(db, new Date('2026-12-04T05:00:00Z')), '2026-12');
  });

  test('every défi proposed: the list starts over, the one proposed longest ago first (F16)', async () => {
    await list('A', 'B', 'C');
    await db.doc('defiList/d0').update({ proposedMonth: '2026-10' });
    await db.doc('defiList/d1').update({ proposedMonth: '2026-09' });
    await db.doc('defiList/d2').update({ proposedMonth: '2026-11' });
    assert.equal(await launchDefiOfMonth(db, FIRST), '2026-12');
    assert.equal((await db.doc('defis/2026-12').get()).get('title'), 'B');
    assert.equal((await db.doc('defiList/d1').get()).get('proposedMonth'), '2026-12');
    assert.equal(await launchDefiOfMonth(db, new Date('2027-01-01T08:30:00Z')), '2027-01');
    assert.equal((await db.doc('defis/2027-01').get()).get('title'), 'A');
  });

  test('an empty list launches nothing, and the month before still ends', async () => {
    await db.doc('defis/2026-11').set({ title: 'Novembre', participantIds: ['m1'], posts: 2, endedAt: null });
    assert.equal(await launchDefiOfMonth(db, FIRST), null);
    assert.equal((await db.doc('defis/2026-12').get()).exists, false);
    assert.ok((await db.doc('defis/2026-11').get()).get('endedAt'));
  });
});

describe('taking part', () => {
  const withApp = ['m1', 'm2', 'm3'];

  test('each member once, each post once, the tree blooms from the first member, once', async () => {
    await list('Premier');
    await launchDefiOfMonth(db, FIRST);
    // Someone who no longer has the app does not make it grow.
    assert.equal(await countDefiPost(db, '2026-12', 'p0', 'gone', withApp, FIRST), null);
    assert.equal((await countDefiPost(db, '2026-12', 'p1', 'm1', withApp, FIRST))?.month, '2026-12');
    assert.equal(await countDefiPost(db, '2026-12', 'p1', 'm1', withApp, FIRST), null);
    assert.equal(await countDefiPost(db, '2026-12', 'p2', 'm1', withApp, FIRST), null);
    let defi = await db.doc('defis/2026-12').get();
    assert.deepEqual(defi.get('participantIds'), ['gone', 'm1']);
    assert.equal(defi.get('posts'), 3);
    assert.equal(await countDefiPost(db, '2026-12', 'p3', 'm2', withApp, FIRST), null);
    defi = await db.doc('defis/2026-12').get();
    assert.ok(defi.get('bloomedAt'));
    assert.equal(defi.get('posts'), 4);
    assert.deepEqual((await db.doc('familyTree/current').get()).get('bloomedMonths'), ['2026-12']);
  });

  test('unticked on an edit, a post is taken back, its author stays while another of theirs counts', async () => {
    await list('Premier');
    await launchDefiOfMonth(db, FIRST);
    const send = (async () => undefined) as unknown as Sender;
    const NOW = new Date('2026-12-03T10:00:00Z');
    await onDefiPostEdited(db, send, 'p1', { authorId: 'm1' }, { authorId: 'm1', defi: '2026-12' }, NOW);
    await onDefiPostEdited(db, send, 'p2', { authorId: 'm1' }, { authorId: 'm1', defi: '2026-12' }, NOW);
    let defi = await db.doc('defis/2026-12').get();
    assert.equal(defi.get('posts'), 2);
    await onDefiPostEdited(db, send, 'p1', { authorId: 'm1', defi: '2026-12' }, { authorId: 'm1' }, NOW);
    defi = await db.doc('defis/2026-12').get();
    assert.equal(defi.get('posts'), 1);
    assert.deepEqual(defi.get('participantIds'), ['m1']);
    await uncountDefiPost(db, '2026-12', 'p2', NOW);
    defi = await db.doc('defis/2026-12').get();
    assert.equal(defi.get('posts'), 0);
    assert.deepEqual(defi.get('participantIds'), []);
    // Ticked again: counted again.
    await onDefiPostEdited(db, send, 'p1', { authorId: 'm1' }, { authorId: 'm1', defi: '2026-12' }, NOW);
    assert.equal((await db.doc('defis/2026-12').get()).get('posts'), 1);
  });

  test('a post for a past month or a month with no défi counts nothing', async () => {
    assert.equal(await countDefiPost(db, '2026-12', 'p1', 'm1', withApp, FIRST), null);
    await db.doc('defis/2026-11').set({ title: 'Novembre', participantIds: [], posts: 0, endedAt: null });
    assert.equal(await countDefiPost(db, '2026-11', 'p1', 'm1', withApp, FIRST), null);
    assert.equal((await db.doc('defis/2026-11').get()).get('posts'), 0);
  });
});

describe('the reminder of the 15th', () => {
  test('once, from the 15th, to those who have not taken part', async () => {
    await list('Premier');
    await launchDefiOfMonth(db, FIRST);
    await countDefiPost(db, '2026-12', 'p1', 'm1', ['m1', 'm2', 'm3'], new Date('2026-12-10T10:00:00Z'));
    assert.deepEqual(await defiReminderOnce(db, ['m1', 'm2', 'm3'], new Date('2026-12-14T10:00:00Z')), []);
    assert.deepEqual(await defiReminderOnce(db, ['m1', 'm2', 'm3'], new Date('2026-12-15T10:00:00Z')), ['m2', 'm3']);
    assert.deepEqual(await defiReminderOnce(db, ['m1', 'm2', 'm3'], new Date('2026-12-15T11:00:00Z')), []);
  });
});

describe('the run of every 30 minutes and the gazette', () => {
  const send: Sender = async () => 'ok';

  async function members(...ids: string[]) {
    for (const id of ids) await db.doc(`members/${id}`).set({ firstName: id, profile: 'adult' });
    await db.doc('members/c1').set({ firstName: 'c1', profile: 'childWithoutApp' });
  }

  test('only a month AAAA-MM is a défi', () => {
    assert.equal(defiOf({ defi: '2026-12' }), '2026-12');
    assert.equal(defiOf({ defi: '2026-13' }), null);
    assert.equal(defiOf({ defi: true }), null);
    assert.equal(defiOf(undefined), null);
  });

  test('the first run fills the list and launches December, Christmas first', async () => {
    assert.equal(await runDefis(db, FIRST), '2026-12');
    assert.equal((await db.doc('defis/2026-12').get()).get('title'), 'Le mois de Noël');
    assert.equal(await runDefis(db, FIRST), null);
  });

  test('the 15th, the résumé of those who have not taken part, once, except a muted one', async () => {
    await members('m1', 'm2', 'm3');
    await db.doc('members/m3/settings/notifications').set({ tree: false });
    await runDefis(db, FIRST);
    await onDefiPost(db, send, 'p1', { authorId: 'm1', defi: '2026-12' }, new Date('2026-12-03T10:00:00Z'));
    await runDefis(db, new Date('2026-12-15T10:00:00Z'));
    assert.equal((await db.doc('engagementDigests/m2').get()).get('defiReminder'), '2026-12');
    assert.equal((await db.doc('engagementDigests/m1').get()).get('defiReminder') ?? null, null);
    assert.equal((await db.doc('engagementDigests/m3').get()).exists, false);
  });

  test('a publication with the chip counts; from the first member the Bonne nouvelle says the tree grows', async () => {
    await members('m1', 'm2', 'm3');
    await runDefis(db, FIRST);
    const at = new Date('2026-12-05T10:00:00Z');
    assert.equal(await onDefiPost(db, send, 'p0', { authorId: 'm1' }, at), null);
    assert.equal((await onDefiPost(db, send, 'p1', { authorId: 'm1', defi: '2026-12' }, at))?.month, '2026-12');
    assert.equal(await onDefiPost(db, send, 'p2', { authorId: 'm2', defi: '2026-12' }, at), null);
    const news = await db.doc('goodNews/challenge-2026-12').get();
    assert.match(String(news.get('text')), /^🎄 L'arbre grandit grâce au défi\s: Le mois de Noël\. Chacun peut encore participer\s!$/);
    assert.deepEqual((await db.doc('defis/2026-12').get()).get('participantIds'), ['m1', 'm2']);
  });

  // The members who took part while two thirds were needed (rule of before 24/12).
  async function tookPart(month: string, ...ids: string[]) {
    await db.doc(`defis/${month}`).update({ participantIds: ids, posts: ids.length });
  }
  const bloomedMonths = async () => (await db.doc('familyTree/current').get()).get('bloomedMonths');

  test('the month in progress where someone took part before the new rule: the tree grows, told once', async () => {
    await members('m1', 'm2', 'm3');
    await runDefis(db, FIRST);
    await growMissedMonths(db, send, new Date('2026-12-24T10:00:00Z'));
    assert.equal(await bloomedMonths(), undefined);
    await tookPart('2026-12', 'm1');
    await growMissedMonths(db, send, new Date('2026-12-24T10:00:00Z'));
    assert.deepEqual(await bloomedMonths(), ['2026-12']);
    assert.ok((await db.doc('defis/2026-12').get()).get('bloomedAt'));
    const news = db.doc('goodNews/challenge-2026-12');
    assert.ok((await news.get()).exists);
    await news.delete();
    await growMissedMonths(db, send, new Date('2026-12-24T10:00:00Z'));
    assert.equal((await news.get()).exists, false);
  });

  test('the month just over grows too, without a word; not for someone without the app', async () => {
    await members('m1', 'm2', 'm3');
    await runDefis(db, FIRST);
    await tookPart('2026-12', 'c1');
    const january = new Date('2027-01-02T10:00:00Z');
    await runDefis(db, january);
    await growMissedMonths(db, send, january);
    assert.equal(await bloomedMonths(), undefined);
    await tookPart('2026-12', 'c1', 'm1');
    await growMissedMonths(db, send, january);
    assert.deepEqual(await bloomedMonths(), ['2026-12']);
    assert.equal((await db.doc('goodNews/challenge-2026-12').get()).exists, false);
  });
});
