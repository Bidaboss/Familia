// Sondages (récits 2 bis et 2 ter): the texts and the result (pure logic), then the closing, the
// sign-up of those who said yes and the cleanup against the Firestore emulator. Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
import { formatTime, Notice } from '../src/logic';
import {
  chosenGuests, chosenNotice, closeDuePolls, closeEventPolls, deletePollVotes, deleteVotesOf, formatOption, newPollNotice, onPollClosed,
  onPollCreated, PollData, pollOfEvent, remapVote, remapVotes, resultNotice, VoteData, winners,
} from '../src/polls';
import { Sender } from '../src/store';

function poll(overrides: Partial<PollData> = {}): PollData {
  return {
    kind: 'choice', question: 'Barbecue ou raclette ?', options: ['Barbecue', 'Raclette'], multiple: false,
    askedIds: ['camille', 'ines', 'noe'], viewerIds: ['camille', 'ines', 'noe'], closed: false, chosen: null,
    createdEventId: null, authorId: 'camille', authorName: 'Camille', ...overrides,
  };
}

const vote = (memberId: string, choices: number[]): VoteData => ({ memberId, choices, votedBy: memberId });

describe('texts and result', () => {
  test('a new poll says who asks what', () => {
    assert.equal(newPollNotice('p1', poll()).body, 'Camille te demande ton avis : « Barbecue ou raclette ? »');
    assert.match(newPollNotice('p1', poll({ kind: 'date', question: 'Repas de Noël' })).body, /propose des dates pour « Repas de Noël »/);
    assert.equal(newPollNotice('p1', poll()).pollId, 'p1');
  });

  test('a date option reads the French way', () => {
    assert.equal(formatOption('2026-12-20 12:30'), `dimanche 20 décembre à ${formatTime('12:30')}`);
    assert.equal(formatOption('2026-12-19'), 'samedi 19 décembre');
  });

  test('the result names the winner, or the tie, or nobody', () => {
    const p = poll({ options: ['Barbecue', 'Raclette', 'Crêpes'], multiple: true });
    assert.deepEqual(winners(p, [vote('a', [1]), vote('b', [1, 2]), vote('c', [0])]), [1]);
    assert.equal(resultNotice('p1', p, [vote('a', [1]), vote('b', [1, 2])]).body, '« Barbecue ou raclette ? » : Raclette l\'emporte (2 voix).');
    assert.match(resultNotice('p1', p, [vote('a', [0]), vote('b', [2])]).body, /égalité entre Barbecue et Crêpes \(1 voix chacun\)/);
    assert.match(resultNotice('p1', p, []).body, /^Personne n'a voté/);
  });
});

describe('a poll modified (récit 127)', () => {
  const dates = (memberId: string, answers: VoteData['answers']): VoteData => ({ memberId, answers, votedBy: memberId });

  test('an answer follows its date; a date changed or new has none', () => {
    const before = ['2026-12-19', '2026-12-20 12:30', '2026-12-24'];
    const after = ['2026-12-19', '2026-12-24', '2026-12-26'];
    assert.deepEqual(remapVote('date', before, after, dates('ines', ['yes', 'maybe', 'no']))?.answers, ['yes', 'no', null]);
  });

  test('a vote with nothing left is deleted', () => {
    assert.equal(remapVote('date', ['2026-12-19', '2026-12-20'], ['2026-12-26', '2026-12-27'], dates('ines', ['yes', 'no'])), null);
    assert.equal(remapVote('choice', ['Barbecue', 'Raclette'], ['Crêpes', 'Raclette'], vote('ines', [0])), null);
  });

  test('a choice follows its text', () => {
    assert.deepEqual(remapVote('choice', ['Barbecue', 'Raclette', 'Crêpes'], ['Crêpes', 'Barbecue'], vote('ines', [0, 2]))?.choices, [1, 0]);
  });
});

describe('against the emulator', () => {
  const app = initializeApp({ projectId: 'demo-familia' }, 'polls-test');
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

  beforeEach(async () => {
    await db.recursiveDelete(db.collection('polls'));
    await db.recursiveDelete(db.collection('members'));
    await db.recursiveDelete(db.collection('events'));
    for (const id of ['camille', 'ines', 'noe']) await db.doc(`members/${id}/devices/token-${id}`).set({ updatedAt: new Date() });
    await db.doc('config/app').set({ features: { polls: true } });
    await db.doc('config/family').set({ ownerMemberId: 'ines' });
  });

  test('module off: a new poll and its result reach the admin principal only', async () => {
    await db.doc('config/app').set({ features: { polls: false } });
    const created = fakeSender();
    await onPollCreated(db, created.send, 'p1', poll());
    assert.deepEqual(created.sent.map((s) => s.token), ['token-ines']);
    const closed = fakeSender();
    await onPollClosed(db, closed.send, 'p1', poll(), poll({ closed: true }), 'ines');
    assert.equal(closed.sent.length, 0);
  });

  test('module off: nothing reaches the family when the admin principal is not asked', async () => {
    await db.doc('config/app').delete();
    const { sent, send } = fakeSender();
    await onPollCreated(db, send, 'p1', poll({ askedIds: ['camille', 'noe'], viewerIds: ['camille', 'noe'] }));
    const p = poll({ kind: 'date', options: ['2026-12-19', '2026-12-20'] });
    await onPollClosed(db, send, 'p1', p, { ...p, closed: true }, null);
    assert.equal(sent.length, 0);
  });

  test('a new poll reaches the members asked, not its author', async () => {
    const { sent, send } = fakeSender();
    await onPollCreated(db, send, 'p1', poll());
    assert.deepEqual(sent.map((s) => s.token).sort(), ['token-ines', 'token-noe']);
  });

  test('the end date closes the poll once', async () => {
    await db.doc('polls/due').set({ ...poll(), closesAt: Timestamp.fromDate(new Date('2026-11-20T10:00:00Z')) });
    await db.doc('polls/later').set({ ...poll(), closesAt: Timestamp.fromDate(new Date('2026-11-30T10:00:00Z')) });
    await db.doc('polls/old').set({ ...poll(), closed: true, closesAt: Timestamp.fromDate(new Date('2026-11-01T10:00:00Z')) });
    assert.equal(await closeDuePolls(db, new Date('2026-11-21T08:00:00Z')), 1);
    assert.equal((await db.doc('polls/due').get()).get('closed'), true);
    assert.equal((await db.doc('polls/later').get()).get('closed'), false);
    assert.equal(await closeDuePolls(db, new Date('2026-11-21T08:30:00Z')), 0);
  });

  test('an event deleted closes its open polls, and keeps them', async () => {
    await db.doc('polls/ofEvent').set({ ...poll(), eventId: 'e1' });
    await db.doc('polls/ofEventClosed').set({ ...poll(), eventId: 'e1', closed: true, chosen: 1 });
    await db.doc('polls/other').set({ ...poll(), eventId: 'e2' });
    await db.doc('polls/free').set({ ...poll(), eventId: null });
    assert.equal(await closeEventPolls(db, 'e1'), 1);
    assert.equal((await db.doc('polls/ofEvent').get()).get('closed'), true);
    assert.equal((await db.doc('polls/ofEventClosed').get()).get('chosen'), 1);
    assert.equal((await db.doc('polls/other').get()).get('closed'), false);
    assert.equal((await db.doc('polls/free').get()).get('closed'), false);
    assert.equal(await closeEventPolls(db, 'e1'), 0);
  });

  test('a poll closed with its event tells nobody', async () => {
    await db.doc('polls/p1/votes/ines').set(vote('ines', [1]));
    const { sent, send } = fakeSender();
    const p = poll({ eventId: 'gone' });
    await onPollClosed(db, send, 'p1', p, { ...p, closed: true }, null);
    const d = poll({ kind: 'date', options: ['2026-12-19', '2026-12-20'], eventId: 'gone' });
    await onPollClosed(db, send, 'p1', d, { ...d, closed: true }, null);
    assert.equal(sent.length, 0);
  });

  test('a poll of an event still there gives its result as before', async () => {
    await db.doc('events/e1').set({ title: 'Repas' });
    await db.doc('polls/p1/votes/ines').set(vote('ines', [1]));
    const { sent, send } = fakeSender();
    const p = poll({ eventId: 'e1' });
    await onPollClosed(db, send, 'p1', p, { ...p, closed: true }, 'camille');
    assert.deepEqual(sent.map((s) => s.token).sort(), ['token-ines', 'token-noe']);
  });

  test('a free poll closed by its author: the others get the result', async () => {
    await db.doc('polls/p1/votes/ines').set(vote('ines', [1]));
    const { sent, send } = fakeSender();
    await onPollClosed(db, send, 'p1', poll(), poll({ closed: true }), 'camille');
    assert.deepEqual(sent.map((s) => s.token).sort(), ['token-ines', 'token-noe']);
    assert.match(sent[0].notice.body, /Raclette l'emporte/);
  });

  test('a date poll closed by its end date asks its author to choose', async () => {
    const { sent, send } = fakeSender();
    const p = poll({ kind: 'date', options: ['2026-12-19', '2026-12-20'] });
    await onPollClosed(db, send, 'p1', p, { ...p, closed: true }, null);
    assert.deepEqual(sent.map((s) => s.token), ['token-camille']);
    assert.match(sent[0].notice.body, /choisis la date/);
  });

  test('the date chosen signs up those who said yes or maybe to it (récit 127)', async () => {
    const p = poll({ kind: 'date', options: ['2026-12-19', '2026-12-20'] });
    await db.doc('polls/p1/votes/ines').set({ memberId: 'ines', answers: ['no', 'yes'], votedBy: 'ines' });
    await db.doc('polls/p1/votes/noe').set({ memberId: 'noe', answers: ['yes', 'maybe'], votedBy: 'camille' });
    await db.doc('polls/p1/votes/lou').set({ memberId: 'lou', answers: ['yes', 'no'], votedBy: 'lou' });
    const { send } = fakeSender();
    await onPollClosed(db, send, 'p1', p, { ...p, closed: true, chosen: 1, createdEventId: 'e1' }, 'camille');
    const rsvps = await db.collection('events/e1/rsvps').get();
    assert.deepEqual(rsvps.docs.map((d) => [d.id, d.get('status'), d.get('answeredBy')]), [['ines', 'yes', 'ines'], ['noe', 'maybe', 'camille']]);
  });

  test('deleting a poll or removing a member deletes the votes', async () => {
    await db.doc('polls/p1/votes/ines').set(vote('ines', [0]));
    await db.doc('polls/p2/votes/ines').set(vote('ines', [1]));
    await db.doc('polls/p2/votes/noe').set(vote('noe', [1]));
    await deletePollVotes(db, 'p1');
    assert.equal((await db.collection('polls/p1/votes').get()).size, 0);
    await deleteVotesOf(db, 'ines');
    assert.deepEqual((await db.collection('polls/p2/votes').get()).docs.map((d) => d.id), ['noe']);
  });
});

describe('a poll modified, against the emulator (récit 127)', () => {
  const app = initializeApp({ projectId: 'demo-familia' }, 'polls-remap-test');
  const db = getFirestore(app);
  after(() => deleteApp(app));

  test('the votes move to the options kept, once', async () => {
    await db.recursiveDelete(db.collection('polls'));
    const before = poll({ kind: 'date', options: ['2026-12-19', '2026-12-20'] });
    const changed = { ...before, options: ['2026-12-20', '2026-12-26'] };
    await db.doc('polls/p1/votes/ines').set({ memberId: 'ines', answers: ['yes', 'maybe'], votedBy: 'ines' });
    await db.doc('polls/p1/votes/noe').set({ memberId: 'noe', answers: ['yes', 'no'], votedBy: 'camille' });
    await db.doc('polls/p1/votes/lou').set({ memberId: 'lou', answers: ['no', null], votedBy: 'lou' });
    assert.equal(await remapVotes(db, 'p1', before, changed), 3);
    assert.deepEqual((await db.doc('polls/p1/votes/ines').get()).get('answers'), ['maybe', null]);
    assert.deepEqual((await db.doc('polls/p1/votes/noe').get()).get('answers'), ['no', null]);
    assert.equal((await db.doc('polls/p1/votes/noe').get()).get('votedBy'), 'camille');
    assert.equal((await db.doc('polls/p1/votes/lou').get()).exists, false);
    assert.equal(await remapVotes(db, 'p1', changed, { ...changed, question: 'Autre' }), 0);
    // A vote given after the change already has the new options.
    const editedAt = Timestamp.fromDate(new Date('2026-11-29T10:00:00Z'));
    await db.doc('polls/p1/votes/jules').set({ memberId: 'jules', answers: ['yes', 'yes'], votedBy: 'jules', updatedAt: Timestamp.fromDate(new Date('2026-11-29T10:00:05Z')) });
    await remapVotes(db, 'p1', before, { ...changed, updatedAt: editedAt } as PollData);
    assert.deepEqual((await db.doc('polls/p1/votes/jules').get()).get('answers'), ['yes', 'yes']);
    // Run twice for the same change (a trigger may be run again): moved once only (relecture de la #751, C1).
    await db.doc('polls/p1/votes/camille').set({ memberId: 'camille', answers: ['yes', 'no'], votedBy: 'camille' });
    const edited2 = Timestamp.fromDate(new Date('2026-11-29T11:00:00Z'));
    const next = { ...before, options: ['2026-12-20', '2026-12-26'], updatedAt: edited2 } as PollData;
    await remapVotes(db, 'p1', before, next);
    assert.deepEqual((await db.doc('polls/p1/votes/camille').get()).get('answers'), ['no', null]);
    await remapVotes(db, 'p1', before, next);
    assert.deepEqual((await db.doc('polls/p1/votes/camille').get()).get('answers'), ['no', null]);
    assert.equal(await remapVotes(db, 'p1', changed, { ...changed, options: ['2026-12-27', '2026-12-28'], closed: true }), 0);
  });
});

describe('the date chosen (récit 127)', () => {
  test('the event of a poll is known by its id', () => {
    assert.equal(pollOfEvent('poll-p1'), 'p1');
    assert.equal(pollOfEvent('poll-'), null);
    assert.equal(pollOfEvent('abc'), null);
  });

  test('yes and maybe are signed up with their answer, no and nothing are not', () => {
    const votes: VoteData[] = [
      { memberId: 'ines', answers: ['yes', 'no'], votedBy: 'ines' },
      { memberId: 'noe', answers: ['maybe', 'yes'], votedBy: 'camille' },
      { memberId: 'lou', answers: ['no', 'yes'], votedBy: 'lou' },
      { memberId: 'jules', answers: [null, 'yes'], votedBy: 'jules' },
    ];
    assert.deepEqual(chosenGuests(0, votes), [
      { memberId: 'ines', status: 'yes', votedBy: 'ines' },
      { memberId: 'noe', status: 'maybe', votedBy: 'camille' },
    ]);
  });

  test('the notice says the poll, the date and that it is in the Planning', () => {
    const p = poll({ kind: 'date', question: 'Repas de Noël', options: ['2026-12-19', '2026-12-20 12:30'], chosen: 1 });
    const n = chosenNotice('p1', p, 'poll-p1');
    assert.equal(n.title, 'Date retenue');
    assert.equal(n.body, `« Repas de Noël » : dimanche 20 décembre à ${formatTime('12:30')}. C'est dans le Planning, avec ta réponse.`);
    assert.equal(n.eventId, 'poll-p1');
  });
});

describe('the date chosen, against the emulator (récit 127)', () => {
  const app = initializeApp({ projectId: 'demo-familia' }, 'polls-chosen-test');
  const db = getFirestore(app);
  after(() => deleteApp(app));

  test('yes and maybe are signed up, and the notice is given once', async () => {
    await db.recursiveDelete(db.collection('polls'));
    await db.recursiveDelete(db.collection('events'));
    await db.recursiveDelete(db.collection('remindersSent'));
    await db.recursiveDelete(db.collection('members'));
    await db.doc('config/app').set({ features: { polls: true } });
    await db.doc('members/ines').set({ firstName: 'Inès', profile: 'adult', parentIds: [] });
    await db.doc('members/noe').set({ firstName: 'Noé', profile: 'childWithoutApp', parentIds: ['camille'] });
    await db.doc('members/camille').set({ firstName: 'Camille', profile: 'adult', parentIds: [] });
    await db.doc('members/ines/devices/token-ines').set({ updatedAt: new Date() });
    await db.doc('polls/p1/votes/ines').set({ memberId: 'ines', answers: ['yes', 'no'], votedBy: 'ines' });
    await db.doc('polls/p1/votes/noe').set({ memberId: 'noe', answers: ['maybe', 'no'], votedBy: 'camille' });
    await db.doc('polls/p1/votes/lou').set({ memberId: 'lou', answers: ['no', 'yes'], votedBy: 'lou' });
    const before = poll({ kind: 'date', options: ['2026-12-19', '2026-12-20'] });
    const chosen = { ...before, closed: true, chosen: 0, createdEventId: 'poll-p1' };
    const sends: string[][] = [];
    const send: Sender = async (token) => {
      sends.push([token]);
      return 'ok';
    };
    await onPollClosed(db, send, 'p1', before, chosen, 'camille');
    assert.equal((await db.doc('events/poll-p1/rsvps/ines').get()).get('status'), 'yes');
    assert.equal((await db.doc('events/poll-p1/rsvps/noe').get()).get('status'), 'maybe');
    assert.equal((await db.doc('events/poll-p1/rsvps/noe').get()).get('answeredBy'), 'camille');
    assert.equal((await db.doc('events/poll-p1/rsvps/lou').get()).exists, false);
    assert.equal((await db.doc('remindersSent/pollChosen_p1').get()).exists, true);
    // A second run of the trigger signs up the same, and tells nobody again.
    const count = sends.length;
    await onPollClosed(db, send, 'p1', before, chosen, 'camille');
    assert.equal(sends.length, count);
  });
});
