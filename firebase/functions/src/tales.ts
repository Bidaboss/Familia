// « L'histoire sans fin » (récits 158, 158 bis, 158 ter): the family writes a story one sentence
// at a time. Each one sees only the three last sentences, without their authors; 7 days after it began (or
// sooner, by who began it), the whole story shows and a tap on a sentence tells who wrote it.
//
// Every write goes through the function « tale » (index.ts), never straight from the phone, so
// that the hidden sentences live where only the server reads:
//
//   tales/{taleId}            read by every member, written by the server only:
//                             { status: 'open' | 'revealed', count, last, recent, startedAt,
//                               revealAt, updatedAt } while it is written: the number of sentences,
//                             the last one and the two last ([recent], the oldest first), without
//                             their authors, the day it shows. Once revealed, also
//                             { revealedAt, lines: [{ text, authorId, authorName, byId?, byName?,
//                             hidden? }], starterId, starterName, authorCount }. A story brought
//                             back to the gazette (158 bis): { souvenirAt, souvenirById, souvenirByName }.
//   tales/{taleId}/mine/{m}   read by that member only: { started, lastAt, skipped }: « Tu l'as
//                             lancée », the place of their last sentence (« Ta phrase », the wait),
//                             « Pas cette fois » of Ma journée. Never anything about the others.
//   taleLines/{taleId}        read by nobody: { starterId, lines: [{ text, authorId, byId? }] }.
//
// Rules of the game (maquette histoire-sans-fin-FIGE-v6, section 6):
//   - one story at a time per family; a sentence is 1 to 200 characters, text only, line breaks
//     turned into spaces, never changed nor removed by its author;
//   - one writes again only once 2 sentences of others came after one's last (158 ter): the authors
//     of the two last sentences cannot write;
//   - a parent writes for a child of their own without the app (« J'écris pour »); the sentence
//     counts for the child;
//   - written at the same time: the first one to reach the server passes, the other is told the
//     story moved (the phone keeps the text and shows the new last sentence);
//   - revealed at 9 h, 7 days after it began (the run of every 30 minutes), at 30 sentences, or
//     sooner by who began it or the admin principal (2 sentences at least); a story of a single
//     sentence goes away without a word at its date;
//   - two notices only: when it begins and when it shows; nothing per sentence, no reminder;
//   - brought back to the gazette once by who began it or the admin principal, without a notice;
//   - the admin principal hides a sentence of a revealed story.
//
// Each family has its own stories (familyScope): the function runs in the family the phone names,
// and only for a member of it.

import { Timestamp, type Firestore, type Transaction } from 'firebase-admin/firestore';
import { announceTile } from './gazetteTiles';
import { addDays, parisDay } from './logic';
import type { Sender } from './store';

export const TALES = 'tales';
export const TALE_LINES = 'taleLines';
export const TALE_MINE = 'mine';
/**
 * `taleLock/open` {taleId}: the one document every « Commencer » reads in its transaction, so two
 * beginnings at the same moment collide on it and the second one sees the first (a query read in a
 * transaction locks nothing when it finds nothing). Read by nobody else, no rule.
 */
export const TALE_LOCK = 'taleLock';
export const TALE_LOCK_ID = 'open';
/** The longest sentence. */
export const TALE_TEXT_MAX = 200;
/** Revealed at once when it reaches this many sentences. */
export const TALE_MAX_LINES = 30;
/** Days between the beginning and the reveal. */
export const TALE_DAYS = 7;
/** How many of the last sentences a member reads while the story is written (l'admin, 20/12: 2 since the bookmark). */
export const TALE_RECENT = 2;
/** How many sentences of others must come after one's last before one writes again (158 ter). */
export const TALE_WAIT = 2;

export interface TaleLine { text: string; authorId: string; byId?: string }

/** What a refused action tells the phone, so it shows the right words (maquette E, F). */
export type TaleRefusal =
  | { ok: false; reason: 'moved'; count: number; last: string }
  | { ok: false; reason: 'wait'; missing: number }
  | { ok: false; reason: 'open' | 'closed' | 'text' | 'notAllowed' | 'tooShort' | 'already' };

export type TaleAnswer = { ok: true; taleId: string } | TaleRefusal;

/** The members a phone may act as: who calls, and the admin principal flag. */
export interface TaleCaller { memberId: string | null; isOwner: boolean }

/** A sentence as it is kept: line breaks turned into spaces, trimmed; null when empty or too long. */
export function cleanTaleText(text: unknown): string | null {
  if (typeof text !== 'string') return null;
  const clean = text.replace(/\s*[\r\n]+\s*/g, ' ').trim();
  return clean.length >= 1 && clean.length <= TALE_TEXT_MAX ? clean : null;
}

/**
 * How many sentences of others are still missing before [authorId] writes again (0: they may).
 * Only the two last authors wait: the last one 2, the one before 1.
 */
export function taleWait(lines: readonly Pick<TaleLine, 'authorId'>[], authorId: string): number {
  const n = lines.length;
  if (n >= 1 && lines[n - 1].authorId === authorId) return TALE_WAIT;
  if (n >= 2 && lines[n - 2].authorId === authorId) return TALE_WAIT - 1;
  return 0;
}

/** 9 h in Paris, [TALE_DAYS] days after the day of [now]. */
export function taleRevealAt(now: Date): Date {
  const day = addDays(parisDay(now), TALE_DAYS);
  // 9 h in Paris is 8 h UTC in winter, 7 h in summer: take the one that reads 09 in Paris.
  for (const utcHour of [8, 7]) {
    const at = new Date(`${day}T0${utcHour}:00:00Z`);
    const hour = new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/Paris', hour: '2-digit', hourCycle: 'h23' })
      .formatToParts(at).find((p) => p.type === 'hour')?.value;
    if (hour === '09') return at;
  }
  return new Date(`${day}T08:00:00Z`);
}

interface MemberCard { id: string; firstName: string; profile: string; householdId: string | null; parentIds: string[]; isAdmin: boolean }

async function memberCard(db: Firestore, id: string | null | undefined, tx?: Transaction): Promise<MemberCard | null> {
  if (!id) return null;
  const ref = db.collection('members').doc(id);
  const snap = tx ? await tx.get(ref) : await ref.get();
  if (!snap.exists) return null;
  return {
    id,
    firstName: String(snap.get('firstName') ?? ''),
    profile: String(snap.get('profile') ?? ''),
    householdId: (snap.get('householdId') as string | null | undefined) ?? null,
    parentIds: Array.isArray(snap.get('parentIds')) ? (snap.get('parentIds') as string[]) : [],
    isAdmin: snap.get('isAdmin') === true,
  };
}

/** A parent of [child] (parentIds), or a chef de famille of its household, writes for it (« J'écris pour »). */
export function writesFor(writer: MemberCard, child: MemberCard): boolean {
  return child.profile === 'childWithoutApp'
    && writer.profile === 'adult'
    && (child.parentIds.includes(writer.id) || (writer.isAdmin && writer.householdId !== null && writer.householdId === child.householdId));
}

async function openTaleId(db: Firestore, tx?: Transaction): Promise<string | null> {
  const query = db.collection(TALES).where('status', '==', 'open').limit(1);
  const snap = tx ? await tx.get(query) : await query.get();
  return snap.empty ? null : snap.docs[0].id;
}

function linesOf(data: FirebaseFirestore.DocumentData | undefined): TaleLine[] {
  const lines = data?.lines;
  return Array.isArray(lines) ? lines.filter((l): l is TaleLine => typeof l?.text === 'string' && typeof l?.authorId === 'string') : [];
}

/** The tile of a story, and what a tap on its notice opens. */
export function taleThreadId(taleId: string): string {
  return `tale:${taleId}`;
}

async function membersWithAppBut(db: Firestore, ...ids: (string | null)[]): Promise<string[]> {
  const docs = await db.collection('members').select('profile').get();
  return docs.docs.filter((d) => d.get('profile') !== 'childWithoutApp' && !ids.includes(d.id)).map((d) => d.id);
}

/**
 * « Commencer une histoire »: the first sentence, and the single notice of its beginning to the
 * family (who began it stays secret: they are not told, and nobody is told who).
 */
export async function startTale(db: Firestore, send: Sender, caller: TaleCaller, text: unknown, now: Date): Promise<TaleAnswer> {
  const clean = cleanTaleText(text);
  if (clean === null) return { ok: false, reason: 'text' };
  const me = await memberCard(db, caller.memberId);
  if (!me || me.profile === 'childWithoutApp') return { ok: false, reason: 'notAllowed' };
  const ref = db.collection(TALES).doc();
  const lock = db.collection(TALE_LOCK).doc(TALE_LOCK_ID);
  const started = await db.runTransaction(async (tx) => {
    // The lock first: its last story still open means one is being written.
    const held = await tx.get(lock);
    const lastId = held.get('taleId');
    if (typeof lastId === 'string' && lastId !== '' && !lastId.includes('/')) {
      const last = await tx.get(db.collection(TALES).doc(lastId));
      if (last.exists && last.get('status') === 'open') return false;
    }
    if ((await openTaleId(db, tx)) !== null) return false;
    const at = Timestamp.fromDate(now);
    tx.create(ref, { status: 'open', count: 1, last: clean, recent: [clean], startedAt: at, revealAt: Timestamp.fromDate(taleRevealAt(now)), updatedAt: at });
    tx.create(db.collection(TALE_LINES).doc(ref.id), { starterId: me.id, lines: [{ text: clean, authorId: me.id }] });
    tx.create(ref.collection(TALE_MINE).doc(me.id), { started: true, lastAt: 1, skipped: false });
    tx.set(lock, { taleId: ref.id, at });
    return true;
  });
  if (!started) return { ok: false, reason: 'open' };
  await announceTile(db, send, taleThreadId(ref.id), {
    threadId: taleThreadId(ref.id),
    title: 'L\'histoire sans fin commence',
    body: 'À toi d\'écrire la suite ?',
    recipientIds: await membersWithAppBut(db, me.id),
  }, now);
  return { ok: true, taleId: ref.id };
}

/**
 * « Envoyer ma phrase » after the sentence number [seen] the phone showed. [forId]: a child the
 * caller writes for. At 30 sentences the story shows.
 */
export async function writeTale(
  db: Firestore, send: Sender, caller: TaleCaller, taleId: unknown, text: unknown, seen: unknown, forId: unknown, now: Date,
): Promise<TaleAnswer> {
  if (typeof taleId !== 'string' || taleId === '' || taleId.includes('/')) return { ok: false, reason: 'closed' };
  const clean = cleanTaleText(text);
  if (clean === null) return { ok: false, reason: 'text' };
  const me = await memberCard(db, caller.memberId);
  if (!me || me.profile === 'childWithoutApp') return { ok: false, reason: 'notAllowed' };
  let authorId = me.id;
  if (typeof forId === 'string' && forId !== '' && forId !== me.id) {
    const child = await memberCard(db, forId);
    if (!child || !writesFor(me, child)) return { ok: false, reason: 'notAllowed' };
    authorId = child.id;
  }
  const ref = db.collection(TALES).doc(taleId);
  const answer = await db.runTransaction(async (tx): Promise<TaleAnswer | 'full'> => {
    const [tale, secret] = await Promise.all([tx.get(ref), tx.get(db.collection(TALE_LINES).doc(taleId))]);
    if (!tale.exists || tale.get('status') !== 'open' || !secret.exists) return { ok: false, reason: 'closed' };
    const lines = linesOf(secret.data());
    const count = lines.length;
    if (seen !== count) return { ok: false, reason: 'moved', count, last: String(tale.get('last') ?? '') };
    const missing = taleWait(lines, authorId);
    if (missing > 0) return { ok: false, reason: 'wait', missing };
    const line: TaleLine = authorId === me.id ? { text: clean, authorId } : { text: clean, authorId, byId: me.id };
    // The whole list, not arrayUnion: two equal sentences of the same author must both stay.
    const all = [...lines, line];
    tx.update(secret.ref, { lines: all });
    tx.update(ref, { count: count + 1, last: clean, recent: all.slice(-TALE_RECENT).map((l) => l.text), updatedAt: Timestamp.fromDate(now) });
    tx.set(ref.collection(TALE_MINE).doc(authorId), { lastAt: count + 1 }, { merge: true });
    return count + 1 >= TALE_MAX_LINES ? 'full' : { ok: true, taleId };
  });
  if (answer === 'full') {
    await revealTale(db, send, taleId, now);
    return { ok: true, taleId };
  }
  return answer;
}

/**
 * The whole story shows: its sentences with their authors go on the tile, then the single notice
 * « L'histoire sans fin est prête ». A story of a single sentence goes away without a word.
 * Returns true when it was revealed now.
 */
export async function revealTale(db: Firestore, send: Sender, taleId: string, now: Date): Promise<boolean> {
  const ref = db.collection(TALES).doc(taleId);
  const secretRef = db.collection(TALE_LINES).doc(taleId);
  const done = await db.runTransaction(async (tx) => {
    const [tale, secret] = await Promise.all([tx.get(ref), tx.get(secretRef)]);
    if (!tale.exists || tale.get('status') !== 'open') return null;
    const lines = linesOf(secret.data());
    if (lines.length < 2) return 'alone' as const;
    const ids = [...new Set(lines.flatMap((l) => [l.authorId, ...(l.byId ? [l.byId] : [])]).concat(String(secret.get('starterId') ?? '')))].filter((id) => id !== '');
    const cards = new Map<string, MemberCard | null>();
    for (const id of ids) cards.set(id, await memberCard(db, id, tx));
    const name = (id: string) => cards.get(id)?.firstName.trim() ?? '';
    const starterId = String(secret.get('starterId') ?? '');
    const shown = lines.map((l) => ({ text: l.text, authorId: l.authorId, authorName: name(l.authorId), ...(l.byId ? { byId: l.byId, byName: name(l.byId) } : {}) }));
    const authorCount = new Set(lines.map((l) => l.authorId)).size;
    tx.update(ref, {
      status: 'revealed', revealedAt: Timestamp.fromDate(now), updatedAt: Timestamp.fromDate(now),
      lines: shown, starterId, starterName: name(starterId), authorCount,
    });
    return { count: lines.length, authorCount };
  });
  if (done === null) return false;
  if (done === 'alone') {
    await deleteTale(db, taleId);
    return false;
  }
  await announceTile(db, send, `${taleThreadId(taleId)}:ready`, {
    threadId: taleThreadId(taleId),
    title: 'L\'histoire sans fin est prête',
    body: `${done.count} phrases, ${done.authorCount} ${done.authorCount > 1 ? 'auteurs' : 'auteur'}. Qui a écrit quoi ?`,
    recipientIds: await membersWithAppBut(db),
  }, now);
  return true;
}

/** « Dévoiler »: who began it or the admin principal, from 2 sentences. */
export async function revealTaleNow(db: Firestore, send: Sender, caller: TaleCaller, taleId: unknown, now: Date): Promise<TaleAnswer> {
  if (typeof taleId !== 'string' || taleId === '' || taleId.includes('/')) return { ok: false, reason: 'closed' };
  const [tale, secret] = await Promise.all([db.collection(TALES).doc(taleId).get(), db.collection(TALE_LINES).doc(taleId).get()]);
  if (!tale.exists || tale.get('status') !== 'open') return { ok: false, reason: 'closed' };
  if (!caller.isOwner && (caller.memberId === null || secret.get('starterId') !== caller.memberId)) return { ok: false, reason: 'notAllowed' };
  if (linesOf(secret.data()).length < 2) return { ok: false, reason: 'tooShort' };
  await revealTale(db, send, taleId, now);
  return { ok: true, taleId };
}

/** « Pas cette fois » of Ma journée: this story leaves the caller's list, for them only. */
export async function skipTale(db: Firestore, caller: TaleCaller, taleId: unknown): Promise<TaleAnswer> {
  if (typeof taleId !== 'string' || taleId === '' || taleId.includes('/')) return { ok: false, reason: 'closed' };
  if (caller.memberId === null) return { ok: false, reason: 'notAllowed' };
  const ref = db.collection(TALES).doc(taleId);
  const tale = await ref.get();
  if (!tale.exists || tale.get('status') !== 'open') return { ok: false, reason: 'closed' };
  await ref.collection(TALE_MINE).doc(caller.memberId).set({ skipped: true }, { merge: true });
  return { ok: true, taleId };
}

/** « Remettre dans la gazette » (158 bis): who began it or the admin principal, once, no notice. */
export async function bringBackTale(db: Firestore, caller: TaleCaller, taleId: unknown, now: Date): Promise<TaleAnswer> {
  if (typeof taleId !== 'string' || taleId === '' || taleId.includes('/')) return { ok: false, reason: 'closed' };
  const ref = db.collection(TALES).doc(taleId);
  return db.runTransaction(async (tx): Promise<TaleAnswer> => {
    const tale = await tx.get(ref);
    if (!tale.exists || tale.get('status') !== 'revealed') return { ok: false, reason: 'closed' };
    if (!caller.isOwner && (caller.memberId === null || tale.get('starterId') !== caller.memberId)) return { ok: false, reason: 'notAllowed' };
    if (tale.get('souvenirAt')) return { ok: false, reason: 'already' };
    const me = await memberCard(db, caller.memberId, tx);
    tx.update(ref, { souvenirAt: Timestamp.fromDate(now), souvenirById: caller.memberId ?? '', souvenirByName: me?.firstName.trim() ?? '' });
    return { ok: true, taleId };
  });
}

/** The admin principal hides the sentence [index] of a revealed story: no text, no author. */
export async function hideTaleLine(db: Firestore, caller: TaleCaller, taleId: unknown, index: unknown): Promise<TaleAnswer> {
  if (typeof taleId !== 'string' || taleId === '' || taleId.includes('/')) return { ok: false, reason: 'closed' };
  if (!caller.isOwner) return { ok: false, reason: 'notAllowed' };
  const ref = db.collection(TALES).doc(taleId);
  return db.runTransaction(async (tx): Promise<TaleAnswer> => {
    const tale = await tx.get(ref);
    const lines = tale.get('lines');
    if (!tale.exists || tale.get('status') !== 'revealed' || !Array.isArray(lines)) return { ok: false, reason: 'closed' };
    if (typeof index !== 'number' || !Number.isInteger(index) || index < 0 || index >= lines.length) return { ok: false, reason: 'closed' };
    const next = lines.map((l, i) => (i === index ? { text: '', authorId: '', authorName: '', hidden: true } : l));
    tx.update(ref, { lines: next });
    return { ok: true, taleId };
  });
}

/** The story, its secret and every « mine » (a story of a single sentence at its date). */
export async function deleteTale(db: Firestore, taleId: string): Promise<void> {
  await db.recursiveDelete(db.collection(TALES).doc(taleId));
  await db.collection(TALE_LINES).doc(taleId).delete();
}

/** Every 30 minutes: the story whose date passed shows (or goes away with a single sentence). */
export async function revealDueTales(db: Firestore, send: Sender, now: Date): Promise<number> {
  const open = await db.collection(TALES).where('status', '==', 'open').get();
  let shown = 0;
  for (const d of open.docs) {
    const at = d.get('revealAt') as Timestamp | undefined;
    if (!at || at.toMillis() > now.getTime()) continue;
    if (await revealTale(db, send, d.id, now)) shown++;
  }
  return shown;
}

/** A member removed: their « mine » of each story goes (their sentences stay, as written). */
export async function deleteTaleStateOf(db: Firestore, memberId: string): Promise<void> {
  const tales = await db.collection(TALES).select().get();
  for (const t of tales.docs) {
    const mine = t.ref.collection(TALE_MINE).doc(memberId);
    if ((await mine.get()).exists) await mine.delete();
  }
}
