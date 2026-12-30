// « Qui est-ce ? » v2 (PRD, récit 131): the answers of a photo show at the date its author chose
// (whoIsIt/{postId}.revealAt, 18 h, 30 days at most). The rules hide the answer and the guesses of
// the others until then; the server only keeps who answered, reveals early and tells the family:
// - guessers: the members who answered, sorted, kept from the guesses (never their content);
// - revealEarly (true unless false): revealed as soon as every member with the app, its author
//   left out, has answered; on a photo with faces (30/12), also once its author has judged
//   everything that was said (answer/verdicts);
// - judgeAskedAt: set once that author was told that everyone answered and that it waits for them;
// - revealedAt: set once the family was told, so the notice goes once, whoever reveals it (the
//   date by the run of every 30 minutes, the author with « Dévoiler maintenant », the last answer).
// A photo without revealAt was published before v2: it counts as revealed, nobody is told.
// No scheduled task of its own: arrivalReminder (every 30 minutes) looks for the dates passed.

import { DocumentData, Firestore, Timestamp } from 'firebase-admin/firestore';
import { isWhoIsItRevealed, revealWhoIsItIfDue } from './albumIndex';
import { Notice } from './logic';
import { deliver } from './prefs';
import { Sender } from './store';
import { realMembers } from './testHousehold';

const WHO_IS_IT = 'whoIsIt';
/** The members with the app (a phone signed in), [authorId] left out. */
async function playersOf(db: Firestore, authorId: string): Promise<string[]> {
  const members = await realMembers(db);
  return members
    .filter((m) => m.id !== authorId && typeof m.get('uid') === 'string' && m.get('uid') !== '')
    .map((m) => m.id);
}

type Said = Record<string, unknown>;
type Verdicts = Record<string, Record<string, boolean>>;

const strings = (value: unknown): string[] => (Array.isArray(value) ? value.map((v) => (typeof v === 'string' ? v : '')) : []);

/**
 * What was said of a face, as answer/verdicts keeps it: the person picked in the list, else the
 * text with case, accents and spaces aside; null for « Je ne connais pas ». The app builds the same
 * keys (docs/data-model.md): a verdict holds for everyone who said the same thing.
 */
export function saidKey(name: string, personId: string): string | null {
  const text = name.trim();
  if (text === '') return null;
  if (personId !== '') return `p:${personId}`;
  const plain = text.normalize('NFD').replace(/\p{M}+/gu, '').toLowerCase().replace(/[^a-z0-9]+/g, ' ').trim();
  return `t:${plain === '' ? text : plain}`;
}

/**
 * How many different things said of the faces its author has not judged. The app proposes a verdict
 * when both names come from the list; only « Valider les réponses » writes it.
 */
export function toJudge(guesses: Said[], verdicts: Verdicts): number {
  const left = new Set<string>();
  for (const guess of guesses) {
    const people = strings(guess.people);
    strings(guess.names).forEach((name, face) => {
      const key = saidKey(name, people[face] ?? '');
      if (key !== null && typeof verdicts[face]?.[key] !== 'boolean') left.add(`${face} ${key}`);
    });
  }
  return left.size;
}

/** Who answered, from the guesses: kept on the photo, so that anyone sees who, never what. */
export async function syncGuessers(db: Firestore, postId: string): Promise<string[] | null> {
  const post = db.collection(WHO_IS_IT).doc(postId);
  const guesses = await post.collection('guesses').select().get();
  const guessers = guesses.docs.map((d) => d.id).sort();
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(post);
    if (!snap.exists) return null;
    const before = snap.get('guessers');
    if (!Array.isArray(before) || before.join(',') !== guessers.join(',')) tx.update(post, { guessers });
    return guessers;
  });
}

/** Every member with the app, its author left out, answered a photo that reveals early. */
async function waitsForNobody(db: Firestore, data: DocumentData | undefined, now: Date): Promise<boolean> {
  if (!data || data.revealEarly === false || isWhoIsItRevealed(data, now)) return false;
  const players = await playersOf(db, String(data.authorId ?? ''));
  const answered = new Set(Array.isArray(data.guessers) ? data.guessers : []);
  return players.length > 0 && players.every((id) => answered.has(id));
}

/**
 * Every member with the app, its author left out, answered a photo that reveals early, and its
 * author has nothing left to judge (faces, 30/12): its date becomes now. Returns true when it did.
 */
export async function revealEarlyIfAllAnswered(db: Firestore, postId: string, now: Date): Promise<boolean> {
  const post = db.collection(WHO_IS_IT).doc(postId);
  if (!(await waitsForNobody(db, (await post.get()).data(), now))) return false;
  return db.runTransaction(async (tx) => {
    const fresh = await tx.get(post);
    if (!fresh.exists || isWhoIsItRevealed(fresh.data(), now)) return false;
    if (fresh.get('faces') !== undefined) {
      const verdicts = await tx.get(post.collection('answer').doc('verdicts'));
      const guesses = await tx.get(post.collection('guesses'));
      if (toJudge(guesses.docs.map((d) => d.data()), verdicts.get('verdicts') ?? {}) > 0) return false;
    }
    tx.update(post, { revealAt: Timestamp.fromDate(now) });
    return true;
  });
}

/** « de Lou », « d'Inès » (a first name starting with a vowel or an h takes the elision). */
export function ofName(name: string): string {
  return /^[aeiouyàâéèêëîïôûüh]/i.test(name) ? `d'${name}` : `de ${name}`;
}

/** « Les réponses de la photo de Lou sont là »: a tap opens its card. */
export function revealNotice(postId: string, authorName: string): Notice {
  const name = authorName.trim();
  return {
    channel: 'souvenirs',
    title: 'Qui est-ce ?',
    body: name === '' ? 'Les réponses de la photo sont là.' : `Les réponses de la photo ${ofName(name)} sont là.`,
    gazetteThreadId: `whoisit:${postId}`,
    tag: `whoisit:${postId}`,
  };
}

/**
 * A photo whose date passed and whose family was not told yet: marked, then one notice to the
 * whole family (their settings and the quiet hours apply: at night it goes at 8 h), and its photo
 * goes into Moments. Idempotent. Returns how many phones were reached, or null when nothing was due.
 */
export async function announceWhoIsItIfRevealed(db: Firestore, send: Sender, postId: string, now: Date): Promise<number | null> {
  const post = db.collection(WHO_IS_IT).doc(postId);
  const data = await db.runTransaction(async (tx) => {
    const snap = await tx.get(post);
    const d = snap.data();
    if (!d || d.revealAt === undefined || d.revealAt === null || d.revealedAt || !isWhoIsItRevealed(d, now)) return null;
    tx.update(post, { revealedAt: Timestamp.fromDate(now) });
    return d;
  });
  if (!data) return null;
  await revealWhoIsItIfDue(db, postId, now);
  const members = (await db.collection('members').select().get()).docs.map((m) => m.id);
  return deliver(db, send, members, revealNotice(postId, String(data.authorName ?? '')), now);
}

/**
 * Everyone answered a photo with faces, and the early reveal now waits for its author only: they are
 * told, once per photo, whatever changes afterwards.
 */
async function askAuthorToJudge(db: Firestore, send: Sender, postId: string, now: Date): Promise<void> {
  const post = db.collection(WHO_IS_IT).doc(postId);
  const data = (await post.get()).data();
  if (data?.faces === undefined || data.judgeAskedAt || !(await waitsForNobody(db, data, now))) return;
  const mine = await db.runTransaction(async (tx) => {
    const fresh = await tx.get(post);
    if (!fresh.exists || fresh.get('judgeAskedAt') || isWhoIsItRevealed(fresh.data(), now)) return false;
    tx.update(post, { judgeAskedAt: Timestamp.fromDate(now) });
    return true;
  });
  if (!mine) return;
  await deliver(db, send, [String(data.authorId)], {
    channel: 'souvenirs',
    title: 'Qui est-ce ?',
    body: 'Tout le monde a répondu. À toi de valider les réponses.',
    gazetteThreadId: `whoisit:${postId}`,
    tag: `whoisit:${postId}`,
  }, now);
}

/** A guess given or changed: who answered, then the early reveal and its notice, or its author's turn. */
export async function onWhoIsItGuess(db: Firestore, send: Sender, postId: string, now: Date): Promise<void> {
  if ((await syncGuessers(db, postId)) === null) return;
  if (await revealEarlyIfAllAnswered(db, postId, now)) await announceWhoIsItIfRevealed(db, send, postId, now);
  else await askAuthorToJudge(db, send, postId, now);
}

/** The author judged what was said: the early reveal may have waited for it. */
export async function onWhoIsItJudged(db: Firestore, send: Sender, postId: string, now: Date): Promise<void> {
  // Every publication writes an answer: without faces nothing waits for its author.
  if ((await db.collection(WHO_IS_IT).doc(postId).get()).get('faces') === undefined) return;
  if (await revealEarlyIfAllAnswered(db, postId, now)) await announceWhoIsItIfRevealed(db, send, postId, now);
}

/** Every 30 minutes: the photos whose date passed (18 h) and whose family was not told yet. */
export async function announceDueWhoIsIt(db: Firestore, send: Sender, now: Date): Promise<number> {
  const due = await db.collection(WHO_IS_IT).where('revealAt', '<=', Timestamp.fromDate(now)).select('revealedAt').get();
  let told = 0;
  for (const d of due.docs) {
    if (d.get('revealedAt')) continue;
    if ((await announceWhoIsItIfRevealed(db, send, d.id, now)) !== null) told++;
  }
  return told;
}

