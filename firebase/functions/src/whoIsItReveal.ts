// « Qui est-ce ? » v2 (PRD, récit 131): the answers of a photo show at the date its author chose
// (whoIsIt/{postId}.revealAt, 18 h, 30 days at most). The rules hide the answer and the guesses of
// the others until then; the server only keeps who answered, reveals early and tells the family:
// - guessers: the members who answered, sorted, kept from the guesses (never their content);
// - revealEarly (true unless false): revealed as soon as every member with the app, its author
//   left out, has answered; on a photo with faces (30/12), also once its author has judged
//   everything that was said (answer/verdicts);
// - revealedAt: set once the family was told, so the notice goes once, whoever reveals it (the
//   date by the run of every 30 minutes, the author with « Dévoiler maintenant », the last answer).
// A photo without revealAt was published before v2: it counts as revealed, nobody is told.
// No scheduled task of its own: arrivalReminder (every 30 minutes) looks for the dates passed.

import { Firestore, Timestamp } from 'firebase-admin/firestore';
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
 * How many different things said of the faces its author still has to judge. A name of the list on
 * both sides is right or wrong by itself; a free text, or a face the author does not know, is theirs.
 */
export function toJudge(answer: Said, guesses: Said[], verdicts: Verdicts): number {
  const names = strings(answer.names);
  const people = strings(answer.people);
  const left = new Set<string>();
  for (const guess of guesses) {
    const said = strings(guess.names);
    const picked = strings(guess.people);
    names.forEach((name, face) => {
      const personId = picked[face] ?? '';
      const key = saidKey(said[face] ?? '', personId);
      if (key === null || typeof verdicts[face]?.[key] === 'boolean') return;
      if (personId !== '' && name.trim() !== '' && (people[face] ?? '') !== '') return;
      left.add(`${face} ${key}`);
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

/**
 * Every member with the app, its author left out, answered a photo that reveals early, and its
 * author has nothing left to judge (faces, 30/12): its date becomes now. Returns true when it did.
 */
export async function revealEarlyIfAllAnswered(db: Firestore, postId: string, now: Date): Promise<boolean> {
  const post = db.collection(WHO_IS_IT).doc(postId);
  const snap = await post.get();
  const data = snap.data();
  if (!data || data.revealEarly === false || isWhoIsItRevealed(data, now)) return false;
  const players = await playersOf(db, String(data.authorId ?? ''));
  if (players.length === 0) return false;
  const answered = new Set(Array.isArray(data.guessers) ? data.guessers : []);
  if (!players.every((id) => answered.has(id))) return false;
  return db.runTransaction(async (tx) => {
    const fresh = await tx.get(post);
    if (!fresh.exists || isWhoIsItRevealed(fresh.data(), now)) return false;
    if (fresh.get('faces') !== undefined) {
      const answers = await tx.get(post.collection('answer'));
      const guesses = await tx.get(post.collection('guesses'));
      const part = (id: string) => answers.docs.find((d) => d.id === id)?.data() ?? {};
      if (toJudge(part('main'), guesses.docs.map((d) => d.data()), part('verdicts').verdicts ?? {}) > 0) return false;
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

/** A guess given or changed: who answered, then the early reveal, then the notice if it came. */
export async function onWhoIsItGuess(db: Firestore, send: Sender, postId: string, now: Date): Promise<void> {
  if ((await syncGuessers(db, postId)) === null) return;
  if (await revealEarlyIfAllAnswered(db, postId, now)) await announceWhoIsItIfRevealed(db, send, postId, now);
}

/** The author judged what was said, or corrected a name: the early reveal may have waited for it. */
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

