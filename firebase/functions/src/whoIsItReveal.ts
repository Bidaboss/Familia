// « Qui est-ce ? » v2 (PRD, récit 131): the answers of a photo show at the date its author chose
// (whoIsIt/{postId}.revealAt, 18 h, 30 days at most). The rules hide the answer and the guesses of
// the others until then; the server only keeps who answered, reveals early and tells the family:
// - guessers: the members who answered, sorted, kept from the guesses (never their content);
// - revealEarly (true unless false): revealed as soon as every member with the app, its author
//   left out, has answered;
// - revealedAt: set once the family was told, so the notice goes once, whoever reveals it (the
//   date by the run of every 30 minutes, the author with « Dévoiler maintenant », the last answer).
// A photo without revealAt was published before v2: it counts as revealed, nobody is told.
// No scheduled task of its own: arrivalReminder (every 30 minutes) looks for the dates passed.

import { FieldValue, Firestore, Timestamp } from 'firebase-admin/firestore';
import { isWhoIsItRevealed, revealWhoIsItIfDue } from './albumIndex';
import { Notice } from './logic';
import { deliver } from './prefs';
import { Sender } from './store';

const WHO_IS_IT = 'whoIsIt';
/** Written once the photos from before v2 are in Moments (relaunch: delete it). */
export const WHO_IS_IT_V2_MARKER = 'config/whoIsItRevealV2';

/** The members with the app (a phone signed in), [authorId] left out. */
async function playersOf(db: Firestore, authorId: string): Promise<string[]> {
  const members = await db.collection('members').get();
  return members.docs
    .filter((m) => m.id !== authorId && typeof m.get('uid') === 'string' && m.get('uid') !== '')
    .map((m) => m.id);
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
 * Every member with the app, its author left out, answered a photo that reveals early: its date
 * becomes now. Returns true when it did.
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
    title: 'Qui est-ce ?',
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

/**
 * Once: the photos from before v2 (no date) count as revealed, so they all go into Moments, even
 * those Q2 kept waiting. Nobody is told. Returns how many lines were added, or null when done.
 */
export async function revealOldWhoIsItOnce(db: Firestore, now: Date): Promise<number | null> {
  const marker = db.doc(WHO_IS_IT_V2_MARKER);
  if ((await marker.get()).exists) return null;
  let added = 0;
  for (const d of (await db.collection(WHO_IS_IT).select('revealAt').get()).docs) {
    if (d.get('revealAt') === undefined && (await revealWhoIsItIfDue(db, d.id, now))) added++;
  }
  await marker.set({ added, at: FieldValue.serverTimestamp() });
  return added;
}
