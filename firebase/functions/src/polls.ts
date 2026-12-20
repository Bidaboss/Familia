// Sondages (PRD, récits 2 bis et 2 ter): who is told of a new poll, its closing at the end date,
// its result, and the event made from the date chosen. Data model: docs/data-model.md.

import { Firestore, Timestamp } from 'firebase-admin/firestore';
import { formatDay, formatTime, Notice } from './logic';
import { loadMembers, notify, Sender } from './store';
import { inRootFamily } from './families';

/** What a « coup de main » asks besides its question (récit 129 bis). */
export interface HelpData {
  wanted: number;
  details: string | null;
  endTime: string | null;
  place: string | null;
  placeKind: 'address' | 'household' | null;
  placeHouseholdId: string | null;
}

export interface PollData {
  kind: 'date' | 'choice' | 'help';
  /** For a « coup de main » only. */
  help?: HelpData;
  question: string;
  options: string[];
  multiple: boolean;
  askedIds: string[];
  viewerIds: string[];
  closed: boolean;
  chosen: number | null;
  createdEventId: string | null;
  /** The event it was asked from (récit 2 quater), or null. */
  eventId?: string | null;
  authorId: string;
  authorName: string;
}

export interface VoteData {
  memberId: string;
  /** One per option; null for an option added or changed since the vote (remapVotes). */
  answers?: ('yes' | 'maybe' | 'no' | null)[];
  choices?: number[];
  votedBy: string;
  /** « Pas concerné » (17/12): a child left out of the poll, with no answer. */
  out?: boolean;
}

/** « 2026-12-20 12:30 » → « dimanche 20 décembre à 12 h 30 ». */
export function formatOption(option: string): string {
  const [day, time] = option.split(' ');
  return time ? `${formatDay(day)} à ${formatTime(time)}` : formatDay(day);
}

export function newPollNotice(pollId: string, poll: PollData): Notice {
  if (poll.kind === 'help') {
    return { channel: 'events', title: 'Un coup de main ?', body: `${poll.authorName} demande : « ${poll.question} »`, pollId };
  }
  const body = poll.kind === 'date'
    ? `${poll.authorName} propose des dates pour « ${poll.question} ». Dis quand tu es disponible.`
    : `${poll.authorName} te demande ton avis : « ${poll.question} »`;
  return { channel: 'events', title: 'Nouveau sondage', body, pollId };
}

/** The options with the most votes, in their order; empty when nobody voted. */
export function winners(poll: PollData, votes: VoteData[]): number[] {
  const counts = poll.options.map(() => 0);
  for (const v of votes) for (const c of v.choices ?? []) if (c >= 0 && c < counts.length) counts[c]++;
  const best = Math.max(...counts);
  return best === 0 ? [] : counts.flatMap((n, i) => (n === best ? [i] : []));
}

export function resultNotice(pollId: string, poll: PollData, votes: VoteData[]): Notice {
  const won = winners(poll, votes);
  const count = votes.filter((v) => (v.choices ?? []).includes(won[0])).length;
  const voices = `${count} voix`;
  let body: string;
  if (won.length === 0) body = `Personne n'a voté pour « ${poll.question} ».`;
  else if (won.length === 1) body = `« ${poll.question} » : ${poll.options[won[0]]} l'emporte (${voices}).`;
  else body = `« ${poll.question} » : égalité entre ${won.map((i) => poll.options[i]).join(' et ')} (${voices} chacun).`;
  return { channel: 'events', title: 'Résultat du sondage', body, pollId };
}

export function chooseDateNotice(pollId: string, poll: PollData): Notice {
  return {
    channel: 'events',
    title: 'Sondage terminé',
    body: `Les réponses pour « ${poll.question} » sont là : choisis la date.`,
    pollId,
  };
}

/** The prefix of the event made from a date poll: its id is derived from the poll, so it is made once. */
export const POLL_EVENT_PREFIX = 'poll-';

/** « poll-p1 » → « p1 »; null for any other event. */
export function pollOfEvent(eventId: string): string | null {
  return eventId.startsWith(POLL_EVENT_PREFIX) ? eventId.slice(POLL_EVENT_PREFIX.length) || null : null;
}

/** The one notice of a date chosen (récit 127), to those signed up: « Repas de Noël » : samedi 19 décembre à 12 h 30. */
export function chosenNotice(pollId: string, poll: PollData, eventId: string): Notice {
  const option = poll.chosen == null ? '' : formatOption(poll.options[poll.chosen] ?? '');
  return {
    channel: 'events',
    title: 'Date retenue',
    body: `« ${poll.question} » : ${option}. C'est dans le Planning, avec ta réponse.`,
    pollId,
    eventId,
  };
}

/** Those signed up to the date chosen: who said yes or maybe to it, with their answer. */
export function chosenGuests(chosen: number, votes: VoteData[]): { memberId: string; status: 'yes' | 'maybe'; votedBy: string }[] {
  return votes.flatMap((v) => {
    const a = v.answers?.[chosen];
    return a === 'yes' || a === 'maybe' ? [{ memberId: v.memberId, status: a, votedBy: v.votedBy }] : [];
  });
}

/** A new poll: everyone asked is told, except its author. */
export async function onPollCreated(db: Firestore, send: Sender, pollId: string, poll: PollData): Promise<number> {
  const asked = poll.askedIds.filter((id) => id !== poll.authorId);
  return asked.length === 0 ? 0 : notify(db, send, asked, newPollNotice(pollId, poll));
}

async function votesOf(db: Firestore, pollId: string): Promise<VoteData[]> {
  return (await db.collection('polls').doc(pollId).collection('votes').get()).docs.map((d) => d.data() as VoteData);
}

/**
 * A poll was closed. A free poll: the result goes to everyone who sees it, except the member who
 * closed it. A date poll closed by its end date: its author is asked to choose. A date chosen
 * (récit 127): those who said yes or maybe to it are signed up to the event the app made, with
 * their answer, and those of them with the app get ONE notice, once (remindersSent), except the
 * member who chose.
 */
export async function onPollClosed(
  db: Firestore, send: Sender, pollId: string, before: PollData, after: PollData, actorId: string | null,
): Promise<void> {
  if (after.kind === 'help') {
    // Ended by its author before it was complete: the event is made with those found (récit 129 bis).
    // Closed by its end date (actorId null): the day has passed, nothing is made.
    if (!before.closed && after.closed && after.chosen == null && actorId) await completeHelp(db, send, pollId, true, actorId);
    return;
  }
  if (after.kind === 'date' && before.chosen == null && after.chosen != null && after.createdEventId) {
    const eventId = after.createdEventId;
    const guests = chosenGuests(after.chosen, await votesOf(db, pollId));
    const batch = db.batch();
    for (const g of guests) {
      batch.set(db.collection('events').doc(eventId).collection('rsvps').doc(g.memberId), {
        status: g.status, answeredBy: g.votedBy, updatedAt: Timestamp.now(),
      });
    }
    await batch.commit();
    const members = await loadMembers(db);
    const withApp = new Set(members.filter((m) => m.profile !== 'childWithoutApp').map((m) => m.id));
    const to = guests.map((g) => g.memberId).filter((id) => withApp.has(id) && id !== actorId);
    if (to.length === 0) return;
    try {
      await db.collection('remindersSent').doc(`pollChosen_${pollId}`).create({
        expireAt: Timestamp.fromMillis(Date.now() + 3 * 24 * 60 * 60 * 1000),
      });
    } catch {
      return; // Already told by an earlier run of this trigger.
    }
    await notify(db, send, to, chosenNotice(pollId, after, eventId));
    return;
  }
  if (before.closed || !after.closed) return;
  // Closed because its event was deleted: nobody is told of a result that no longer matters.
  if (after.eventId && !(await db.collection('events').doc(after.eventId).get()).exists) return;
  if (after.kind === 'choice') {
    const to = after.viewerIds.filter((id) => id !== actorId);
    if (to.length === 0) return;
    const votes = await votesOf(db, pollId);
    await notify(db, send, to, resultNotice(pollId, after, votes));
  } else if (after.chosen == null && actorId == null) {
    const to = [after.authorId];
    if (to.length > 0) await notify(db, send, to, chooseDateNotice(pollId, after));
  }
}

/**
 * A vote moved to the options of a poll modified (récit 127): each answer follows its option when
 * it is kept, an option changed or new has no answer yet (null for a date, left out for a choice).
 * Null when nothing of the vote is left, so that it is deleted. « Pas concerné » stays as it is.
 */
export function remapVote(kind: PollData['kind'], before: string[], after: string[], vote: VoteData): VoteData | null {
  if (vote.out === true) return vote;
  if (kind === 'date') {
    const answers = after.map((option) => {
      const i = before.indexOf(option);
      return i >= 0 ? (vote.answers?.[i] ?? null) : null;
    });
    return answers.some((a) => a != null) ? { ...vote, answers } : null;
  }
  const choices = (vote.choices ?? [])
    .map((c) => after.indexOf(before[c]))
    .filter((i) => i >= 0);
  return choices.length > 0 ? { ...vote, choices } : null;
}

const sameOptions = (a: string[], b: string[]) => a.length === b.length && a.every((o, i) => o === b[i]);

/**
 * A poll modified by its author (« Modifier le sondage », récit 127): when its options changed,
 * every vote is moved to the new options, so that an answer stays on its date and a date changed
 * or removed loses its answers. Returns how many votes were rewritten or deleted.
 */
export async function remapVotes(db: Firestore, pollId: string, before: PollData, after: PollData): Promise<number> {
  if (after.closed || sameOptions(before.options, after.options)) return 0;
  const votes = await db.collection('polls').doc(pollId).collection('votes').get();
  // A vote given after the change already has the new options: it stays as it is.
  const editedAt = (after as { updatedAt?: Timestamp }).updatedAt;
  const batch = db.batch();
  let count = 0;
  for (const doc of votes.docs) {
    const votedAt = doc.get('updatedAt') as Timestamp | undefined;
    if (editedAt instanceof Timestamp && votedAt instanceof Timestamp && votedAt.toMillis() >= editedAt.toMillis()) continue;
    // Already moved for this change by an earlier run of the trigger (relecture de la #751, C1).
    const remappedAt = doc.get('remappedAt') as Timestamp | undefined;
    if (editedAt instanceof Timestamp && remappedAt instanceof Timestamp && remappedAt.isEqual(editedAt)) continue;
    // « Pas concerné » has no answer to move: left as it is.
    if (doc.get('out') === true) continue;
    count++;
    const moved = remapVote(after.kind, before.options, after.options, doc.data() as VoteData);
    if (moved == null) batch.delete(doc.ref);
    else batch.set(doc.ref, editedAt instanceof Timestamp ? { ...moved, remappedAt: editedAt } : moved);
  }
  await batch.commit();
  return count;
}

/**
 * From the task every 30 minutes: closes the polls whose end date has passed. Only the open ones
 * are read (composite index closed + closesAt), so the read does not grow with old polls.
 */
export async function closeDuePolls(db: Firestore, now: Date): Promise<number> {
  const due = await db.collection('polls')
    .where('closed', '==', false)
    .where('closesAt', '<=', Timestamp.fromDate(now))
    .get();
  for (const doc of due.docs) await doc.ref.update({ closed: true, updatedAt: Timestamp.now() });
  return due.size;
}

/**
 * An event deleted (récit 2 quater): its polls are closed, not deleted, so that what was answered
 * stays readable. Returns how many were closed.
 */
export async function closeEventPolls(db: Firestore, eventId: string): Promise<number> {
  const open = await db.collection('polls').where('eventId', '==', eventId).where('closed', '==', false).get();
  for (const doc of open.docs) await doc.ref.update({ closed: true, updatedAt: Timestamp.now() });
  return open.size;
}

export async function deletePollVotes(db: Firestore, pollId: string): Promise<void> {
  await db.recursiveDelete(db.collection('polls').doc(pollId).collection('votes'));
}

/** A member removed from the family: their votes go too. */
export async function deleteVotesOf(db: Firestore, memberId: string): Promise<void> {
  const votes = await db.collectionGroup('votes').where('memberId', '==', memberId).get();
  for (const v of votes.docs) if (inRootFamily(v.ref)) await v.ref.delete();
}

// --- « Demander un coup de main » (récit 129 bis) ---------------------------------------------

/** The one option of a « coup de main » for « Peu importe »: no day, no time, never an event. */
export const HELP_ANY_DAY = 'any';

/** Those who said « Je peux », among those asked, in the order of the votes. */
export function helpYes(poll: PollData, votes: VoteData[]): string[] {
  return votes.filter((v) => poll.askedIds.includes(v.memberId) && v.answers?.[0] === 'yes').map((v) => v.memberId);
}

/** « Camille », « Camille et Inès », « Camille, Inès et Noé ». */
export function namesList(names: string[]): string {
  if (names.length <= 1) return names.join('');
  return `${names.slice(0, -1).join(', ')} et ${names[names.length - 1]}`;
}

/**
 * The event of a « coup de main » complete: on its day and hour, for the one who asked and those
 * who said yes only (targetType 'members'), without a place; the end hour and the details in the
 * note. Null for « Peu importe »: no day, no event.
 */
export function helpEvent(poll: PollData, yes: string[]): Record<string, unknown> | null {
  const option = poll.options[0];
  if (!option || option === HELP_ANY_DAY) return null;
  const [date, time] = option.split(' ');
  const help = poll.help;
  const until = help?.endTime ? `Jusqu'à ${formatTime(help.endTime)}.` : null;
  const note = [until, help?.details ?? null].filter((t): t is string => !!t).join('\n').slice(0, 1000) || null;
  return {
    title: poll.question.trim().slice(0, 80),
    date,
    time: time ?? null,
    // No place (l'admin, 30/11: « Enlève le bloc Où »), even for an older poll that had one.
    place: null,
    note,
    targetType: 'members',
    targetMemberId: null,
    householdId: null,
    memberIds: [...new Set([poll.authorId, ...yes])].slice(0, 30),
    authorId: poll.authorId,
    authorName: poll.authorName,
  };
}

/** The one notice of a « coup de main » complete, to the one who asked and those who said yes. */
export function helpCompleteNotice(pollId: string, poll: PollData, helperNames: string[], eventId: string | null): Notice {
  const who = helperNames.length > 0 ? ` Avec ${namesList(helperNames)}.` : '';
  const planning = eventId ? " C'est dans le Planning." : '';
  return {
    channel: 'events',
    title: "Coup de main : c'est complet",
    body: `« ${poll.question} »${who}${planning}`,
    pollId,
    ...(eventId ? { eventId } : {}),
  };
}

/** « Inès ne peut plus », to the one who asked only. */
export function helpWithdrawnNotice(pollId: string, poll: PollData, name: string, eventId: string | null): Notice {
  return {
    channel: 'events',
    title: 'Coup de main',
    body: `${name} ne peut plus pour « ${poll.question} ».`,
    pollId,
    ...(eventId ? { eventId } : {}),
  };
}

/**
 * A « coup de main » is complete: enough said yes, or its author ended it ([manual]). Once only (a
 * transaction marks it chosen): the poll is closed with its event, the event is made for the one who
 * asked and those who said yes, with their « Je viens », and they are told once, except [actorId].
 * Ended by hand with nobody: it stays closed, nobody is told. Returns the event id, or null.
 */
export async function completeHelp(
  db: Firestore, send: Sender, pollId: string, manual: boolean, actorId: string | null,
): Promise<string | null> {
  const ref = db.collection('polls').doc(pollId);
  const votes = await votesOf(db, pollId);
  const done = await db.runTransaction(async (tx) => {
    const poll = (await tx.get(ref)).data() as PollData | undefined;
    if (!poll || poll.kind !== 'help' || poll.chosen != null) return null;
    const yes = helpYes(poll, votes);
    if (!manual && (poll.closed || yes.length < (poll.help?.wanted ?? 1))) return null;
    if (yes.length === 0) return null;
    const event = helpEvent(poll, yes);
    const eventId = event ? `${POLL_EVENT_PREFIX}${pollId}` : null;
    tx.update(ref, { closed: true, chosen: 0, createdEventId: eventId, updatedAt: Timestamp.now() });
    return { poll, yes, event, eventId };
  });
  if (!done) return null;
  const { poll, yes, event, eventId } = done;
  if (event && eventId) {
    const eventRef = db.collection('events').doc(eventId);
    try {
      await eventRef.create({ ...event, createdAt: Timestamp.now(), updatedAt: Timestamp.now() });
    } catch {
      // Made by an earlier run of this trigger.
    }
    const batch = db.batch();
    for (const id of event.memberIds as string[]) {
      const vote = votes.find((v) => v.memberId === id);
      batch.set(eventRef.collection('rsvps').doc(id), { status: 'yes', answeredBy: vote?.votedBy ?? id, updatedAt: Timestamp.now() });
    }
    await batch.commit();
  }
  const members = await loadMembers(db);
  const byId = new Map(members.map((m) => [m.id, m]));
  const withApp = new Set(members.filter((m) => m.profile !== 'childWithoutApp').map((m) => m.id));
  // A child without the app is told through their responsible adults, who answered for them.
  const told = [...new Set([poll.authorId, ...yes].flatMap((id) => (withApp.has(id) ? [id] : byId.get(id)?.parentIds ?? [])))];
  const to = told.filter((id) => id !== actorId);
  if (to.length === 0) return eventId;
  try {
    await db.collection('remindersSent').doc(`helpComplete_${pollId}`).create({
      expireAt: Timestamp.fromMillis(Date.now() + 3 * 24 * 60 * 60 * 1000),
    });
  } catch {
    return eventId; // Already told by an earlier run.
  }
  const names = yes.map((id) => byId.get(id)?.firstName).filter((n): n is string => !!n);
  await notify(db, send, to, helpCompleteNotice(pollId, poll, names, eventId));
  return eventId;
}

/**
 * A vote of a « coup de main » written. While it is open, enough yes complete it. Once complete, a
 * yes turned no (« Je ne peux plus ») leaves the event, and only the one who asked is told.
 */
export async function onHelpVoteWritten(
  db: Firestore, send: Sender, pollId: string, memberId: string, before: VoteData | null, after: VoteData | null,
): Promise<void> {
  const poll = (await db.collection('polls').doc(pollId).get()).data() as PollData | undefined;
  if (!poll || poll.kind !== 'help') return;
  if (poll.chosen == null) {
    if (!poll.closed && after?.answers?.[0] === 'yes') await completeHelp(db, send, pollId, false, null);
    return;
  }
  if (before?.answers?.[0] !== 'yes' || after?.answers?.[0] === 'yes') return;
  const eventId = poll.createdEventId;
  if (eventId) {
    const eventRef = db.collection('events').doc(eventId);
    const event = await eventRef.get();
    const ids = (event.get('memberIds') as string[] | undefined) ?? [];
    // The one who asked always stays: the rules want one member at least.
    if (event.exists && ids.includes(memberId) && memberId !== poll.authorId) {
      await eventRef.update({ memberIds: ids.filter((id) => id !== memberId), updatedAt: Timestamp.now() });
    }
    await eventRef.collection('rsvps').doc(memberId).delete();
  }
  const members = await loadMembers(db);
  const name = members.find((m) => m.id === memberId)?.firstName;
  const to = [poll.authorId].filter((id) => id !== after?.votedBy);
  if (name && to.length > 0) await notify(db, send, to, helpWithdrawnNotice(pollId, poll, name, eventId));
}
