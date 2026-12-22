// « L'histoire sans fin » (récits 158, 158 bis, 158 ter) and its contest of ends (concours de fins,
// 21/12): the family writes a story one sentence at a time. Each one sees only the two last
// sentences, without their authors. At 30 sentences or 7 days after it began, each member writes an
// end; the family votes for the best one, in secret; then the whole story shows, closed by the end
// chosen, and a tap on a sentence or an end tells who wrote it.
//
// Every write goes through the function « tale » (index.ts), never straight from the phone, so
// that the hidden sentences, ends and votes live where only the server reads:
//
//   tales/{taleId}            read by every member, written by the server only:
//                             { status: 'open' | 'ending' | 'voting' | 'revealed', count, last,
//                             recent, startedAt, endingAt, votingAt, revealAt, warned?, updatedAt }:
//                             the number of sentences, the last one and the two last ([recent], the
//                             oldest first), without their authors; when the ends are written
//                             ([endingAt]), when the vote opens ([votingAt]), when it shows
//                             ([revealAt]), each moved forward when a time comes sooner; [warned]
//                             once « L'histoire sans fin touche à sa fin » rang. While the ends are
//                             written: { endsCount }. While the family votes: { ends: [{ key, text }] }
//                             without authors, mixed (each phone mixes them again for its member).
//                             Once revealed, also { revealedAt, lines: [{ text, authorId, authorName,
//                             byId?, byName?, hidden? }], starterId, starterName, authorCount, end?,
//                             otherEnds? }: [end] the one chosen, [otherEnds] the others mixed, each
//                             { text, authorId, authorName, byId?, byName? }. NEVER a number of votes.
//                             A story brought back to the gazette (158 bis): { souvenirAt,
//                             souvenirById, souvenirByName }.
//   tales/{taleId}/mine/{m}   read by that member only: { started, lastAt, skipped, skippedEnd,
//                             skippedVote, end, endKey, vote, kids }: « Tu l'as lancée », the place
//                             of their last sentence (« Ta phrase », the wait), « Pas cette fois »
//                             of Ma journée for each time, « Ta fin » and its key, « Ton vote » (the
//                             key of an end), and the same for each child without the app they write
//                             for: kids.{childId} = { end, endKey, vote }. Never anything about the others.
//                             end, endKey, vote and kids go away when the story shows (audit F1).
//   taleLines/{taleId}        read by nobody: { starterId, lines: [{ text, authorId, byId? }] }.
//   taleEnds/{taleId}         read by nobody: { ends: { [authorId]: { text, key, byId? } },
//                             votes: { [voterId]: key } }. Gone once the story is revealed.
//
// Rules of the game (maquette histoire-sans-fin-FIGE-v6, concours-de-fins-FIGE-v3):
//   - one story at a time per family, until it is revealed; a sentence or an end is 1 to 200
//     characters, text only, line breaks turned into spaces; a sentence is never changed nor removed
//     by its author, an end is changed until the vote opens;
//   - one writes again only once 2 sentences of others came after one's last (158 ter);
//   - a parent writes and votes for a child of their own without the app (« J'écris pour »);
//   - written at the same time: the first one to reach the server passes, the other is told the
//     story moved (the phone keeps the text and shows the new last sentence);
//   - the end is near (« On prévient »): at the 27th sentence or at 9 h the day before the 7th day,
//     whichever comes first; one notice;
//   - the ends are written (« On écrit la fin »): from the 30th sentence or 9 h the 7th day, until
//     9 h the next day or until every member wrote one; no more sentences;
//   - the vote: until 9 h the next day or until every member voted; one vote a member, never for
//     their own end, changed until it closes; a tie or no vote: drawn by lot, and nothing tells it;
//   - no end: the story shows without one; a single end: chosen without a vote, shown at once;
//   - only the admin principal ends it sooner (« Passer à la fin », 2 sentences at least): the ends
//     are written at once, without the notice of the day before;
//   - a story of a single sentence goes away without a word at its 7th day;
//   - five notices at most: it begins, the end is near, write the end, vote, it shows; nothing per
//     sentence, no reminder; each one keeps « Calme la nuit »;
//   - brought back to the gazette once by who began it or the admin principal, without a notice;
//   - the admin principal hides a sentence of a revealed story.
//
// Each family has its own stories (familyScope): the function runs in the family the phone names,
// and only for a member of it.

import { randomBytes, randomInt } from 'node:crypto';
import { FieldPath, FieldValue, Timestamp, type Firestore, type Transaction } from 'firebase-admin/firestore';
import { announceTile } from './gazetteTiles';
import { addDays, parisDay } from './logic';
import type { Sender } from './store';
import { realMembers } from './testHousehold';

export const TALES = 'tales';
export const TALE_LINES = 'taleLines';
export const TALE_ENDS = 'taleEnds';
export const TALE_MINE = 'mine';
/**
 * `taleLock/open` {taleId}: the one document every « Commencer » reads in its transaction, so two
 * beginnings at the same moment collide on it and the second one sees the first (a query read in a
 * transaction locks nothing when it finds nothing). Read by nobody else, no rule.
 */
export const TALE_LOCK = 'taleLock';
export const TALE_LOCK_ID = 'open';
/** The longest sentence, or end. */
export const TALE_TEXT_MAX = 200;
/** The ends are written once it reaches this many sentences. */
export const TALE_MAX_LINES = 30;
/** The family is told the end is near at this sentence (« Plus que 3 phrases »). */
export const TALE_WARN_LINES = TALE_MAX_LINES - 3;
/** Days between the beginning and the writing of the ends. */
export const TALE_DAYS = 7;
/** How many of the last sentences a member reads while the story is written (l'admin, 20/12: 2 since the bookmark). */
export const TALE_RECENT = 2;
/** How many sentences of others must come after one's last before one writes again (158 ter). */
export const TALE_WAIT = 2;

/** A story not revealed yet: written, its ends written, or voted. */
export const TALE_UNDERWAY = ['open', 'ending', 'voting'] as const;

export interface TaleLine { text: string; authorId: string; byId?: string }
interface TaleEnd { text: string; key: string; byId?: string }

/** What a refused action tells the phone, so it shows the right words (maquette E, F). */
export type TaleRefusal =
  | { ok: false; reason: 'moved'; count: number; last: string }
  | { ok: false; reason: 'wait'; missing: number }
  | { ok: false; reason: 'open' | 'closed' | 'text' | 'notAllowed' | 'tooShort' | 'already' | 'own' };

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

/** 9 h in Paris, [days] days after the day of [now]. */
export function nineInParis(now: Date, days: number): Date {
  const day = addDays(parisDay(now), days);
  // 9 h in Paris is 8 h UTC in winter, 7 h in summer: take the one that reads 09 in Paris.
  for (const utcHour of [8, 7]) {
    const at = new Date(`${day}T0${utcHour}:00:00Z`);
    const hour = new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/Paris', hour: '2-digit', hourCycle: 'h23' })
      .formatToParts(at).find((p) => p.type === 'hour')?.value;
    if (hour === '09') return at;
  }
  return new Date(`${day}T08:00:00Z`);
}

/** The ends and the vote last at least this long, even when the admin skips at 23 h (audit 21/12, F8). */
export const TALE_STAGE_MIN_MS = 12 * 60 * 60 * 1000;

/**
 * When a stage opened at [now] closes: 9 h in Paris the next day, or the day after when that leaves
 * less than [TALE_STAGE_MIN_MS]. [later] says « après-demain » for the notice.
 */
export function stageCloseAt(now: Date): { at: Date; later: boolean } {
  const next = nineInParis(now, 1);
  if (next.getTime() - now.getTime() >= TALE_STAGE_MIN_MS) return { at: next, later: false };
  return { at: nineInParis(now, 2), later: true };
}

/** 9 h in Paris, [TALE_DAYS] days after the day of [now]: the ends are written then. */
export function taleRevealAt(now: Date): Date {
  return nineInParis(now, TALE_DAYS);
}

interface MemberCard { id: string; firstName: string; profile: string; householdId: string | null; parentIds: string[]; isAdmin: boolean; hasApp: boolean }

function cardOf(id: string, snap: FirebaseFirestore.DocumentSnapshot): MemberCard {
  return {
    id,
    firstName: String(snap.get('firstName') ?? ''),
    profile: String(snap.get('profile') ?? ''),
    householdId: (snap.get('householdId') as string | null | undefined) ?? null,
    parentIds: Array.isArray(snap.get('parentIds')) ? (snap.get('parentIds') as string[]) : [],
    isAdmin: snap.get('isAdmin') === true,
    // Signed in once (a uid), as « Qui est-ce ? » counts its players (audit 21/12, F7).
    hasApp: typeof snap.get('uid') === 'string' && String(snap.get('uid')) !== '',
  };
}

async function memberCard(db: Firestore, id: string | null | undefined, tx?: Transaction): Promise<MemberCard | null> {
  if (!id) return null;
  const ref = db.collection('members').doc(id);
  const snap = tx ? await tx.get(ref) : await ref.get();
  return snap.exists ? cardOf(id, snap) : null;
}

/** Who the ends and the vote wait for: the foyer de test is not among them. */
async function allMembers(db: Firestore): Promise<MemberCard[]> {
  return (await realMembers(db)).map((d) => cardOf(d.id, d));
}

/** A parent of [child] (parentIds), or a chef de famille of its household, writes for it (« J'écris pour »). */
export function writesFor(writer: MemberCard, child: MemberCard): boolean {
  return child.profile === 'childWithoutApp'
    && writer.profile === 'adult'
    && (child.parentIds.includes(writer.id) || (writer.isAdmin && writer.householdId !== null && writer.householdId === child.householdId));
}

/**
 * Who writes an end and votes: each member who signed in (a uid), and each child without the app
 * that one of them writes for. An adult never signed in is not waited for (audit 21/12, F7). The
 * ends close sooner once they all wrote one, the vote once they all voted.
 */
function contestants(members: MemberCard[]): string[] {
  return members
    .filter((m) => m.profile === 'childWithoutApp'
      ? members.some((w) => w.hasApp && writesFor(w, m))
      : m.hasApp)
    .map((m) => m.id);
}

/** Who sees the end or the vote of [child] on their phone (kids.{childId} of their « mine »). */
function guardiansOf(members: MemberCard[], child: MemberCard): string[] {
  return members.filter((w) => writesFor(w, child)).map((w) => w.id);
}

async function openTaleId(db: Firestore, tx?: Transaction): Promise<string | null> {
  const query = db.collection(TALES).where('status', 'in', [...TALE_UNDERWAY]).limit(1);
  const snap = tx ? await tx.get(query) : await query.get();
  return snap.empty ? null : snap.docs[0].id;
}

function linesOf(data: FirebaseFirestore.DocumentData | undefined): TaleLine[] {
  const lines = data?.lines;
  return Array.isArray(lines) ? lines.filter((l): l is TaleLine => typeof l?.text === 'string' && typeof l?.authorId === 'string') : [];
}

function endsOf(data: FirebaseFirestore.DocumentData | undefined): Map<string, TaleEnd> {
  const ends = new Map<string, TaleEnd>();
  const raw = data?.ends;
  if (raw && typeof raw === 'object') {
    for (const [authorId, e] of Object.entries(raw as Record<string, Partial<TaleEnd>>)) {
      if (typeof e?.text === 'string' && typeof e?.key === 'string') ends.set(authorId, { text: e.text, key: e.key, ...(e.byId ? { byId: e.byId } : {}) });
    }
  }
  return ends;
}

function votesOf(data: FirebaseFirestore.DocumentData | undefined): Map<string, string> {
  const votes = new Map<string, string>();
  const raw = data?.votes;
  if (raw && typeof raw === 'object') {
    for (const [voterId, key] of Object.entries(raw as Record<string, unknown>)) if (typeof key === 'string') votes.set(voterId, key);
  }
  return votes;
}

/** A copy in a random order. */
function mixed<T>(items: readonly T[]): T[] {
  const out = [...items];
  for (let i = out.length - 1; i > 0; i--) {
    const j = randomInt(i + 1);
    [out[i], out[j]] = [out[j], out[i]];
  }
  return out;
}

/**
 * The end the family chose: the one with the most votes (votes for an end that is gone do not
 * count); a tie, or no vote at all, drawn by lot among those. Returns its author.
 */
export function chosenEnd(ends: ReadonlyMap<string, Pick<TaleEnd, 'key'>>, votes: ReadonlyMap<string, string>): string | null {
  if (ends.size === 0) return null;
  const tally = new Map<string, number>();
  for (const [authorId] of ends) tally.set(authorId, 0);
  const authorOfKey = new Map([...ends].map(([authorId, e]) => [e.key, authorId]));
  for (const key of votes.values()) {
    const authorId = authorOfKey.get(key);
    if (authorId !== undefined) tally.set(authorId, (tally.get(authorId) ?? 0) + 1);
  }
  const best = Math.max(...tally.values());
  const tied = [...tally].filter(([, n]) => n === best).map(([authorId]) => authorId);
  return tied[randomInt(tied.length)];
}

function validId(id: unknown): id is string {
  return typeof id === 'string' && id !== '' && !id.includes('/');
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
 * The member an action counts for: the caller, or a child without the app they write for
 * ([forId]). Null when the caller may not.
 */
async function actingAs(db: Firestore, caller: TaleCaller, forId: unknown): Promise<{ me: MemberCard; as: MemberCard } | null> {
  const me = await memberCard(db, caller.memberId);
  if (!me || me.profile === 'childWithoutApp') return null;
  if (typeof forId === 'string' && forId !== '' && forId !== me.id) {
    const child = await memberCard(db, forId);
    if (!child || !writesFor(me, child)) return null;
    return { me, as: child };
  }
  return { me, as: me };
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
    // The lock first: its last story not revealed yet means one is underway.
    const held = await tx.get(lock);
    const lastId = held.get('taleId');
    if (validId(lastId)) {
      const last = await tx.get(db.collection(TALES).doc(lastId));
      if (last.exists && (TALE_UNDERWAY as readonly string[]).includes(last.get('status'))) return false;
    }
    if ((await openTaleId(db, tx)) !== null) return false;
    const at = Timestamp.fromDate(now);
    const endingAt = taleRevealAt(now);
    const votingAt = nineInParis(endingAt, 1);
    tx.create(ref, {
      status: 'open', count: 1, last: clean, recent: [clean], startedAt: at,
      endingAt: Timestamp.fromDate(endingAt), votingAt: Timestamp.fromDate(votingAt), revealAt: Timestamp.fromDate(nineInParis(votingAt, 1)),
      updatedAt: at,
    });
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
 * caller writes for. At the 27th sentence the family is told the end is near; at the 30th, the ends
 * are written.
 */
export async function writeTale(
  db: Firestore, send: Sender, caller: TaleCaller, taleId: unknown, text: unknown, seen: unknown, forId: unknown, now: Date,
): Promise<TaleAnswer> {
  if (!validId(taleId)) return { ok: false, reason: 'closed' };
  const clean = cleanTaleText(text);
  if (clean === null) return { ok: false, reason: 'text' };
  const who = await actingAs(db, caller, forId);
  if (!who) return { ok: false, reason: 'notAllowed' };
  const { me } = who;
  const authorId = who.as.id;
  const ref = db.collection(TALES).doc(taleId);
  const answer = await db.runTransaction(async (tx): Promise<TaleAnswer | 'warn' | 'full'> => {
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
    const warn = all.length >= TALE_WARN_LINES && tale.get('warned') !== true;
    tx.update(secret.ref, { lines: all });
    tx.update(ref, {
      count: count + 1, last: clean, recent: all.slice(-TALE_RECENT).map((l) => l.text), updatedAt: Timestamp.fromDate(now),
      ...(warn ? { warned: true } : {}),
    });
    tx.set(ref.collection(TALE_MINE).doc(authorId), { lastAt: count + 1 }, { merge: true });
    if (count + 1 >= TALE_MAX_LINES) return 'full';
    return warn ? 'warn' : { ok: true, taleId };
  });
  if (answer === 'full') {
    await openEnding(db, send, taleId, now);
    return { ok: true, taleId };
  }
  if (answer === 'warn') {
    await warnTale(db, send, taleId, 'Plus que 3 phrases. Puis chacun écrira sa fin.', now);
    return { ok: true, taleId };
  }
  return answer;
}

/** « L'histoire sans fin touche à sa fin »: once a story, to the whole family with the app. */
async function warnTale(db: Firestore, send: Sender, taleId: string, body: string, now: Date): Promise<void> {
  await announceTile(db, send, `${taleThreadId(taleId)}:warn`, {
    threadId: taleThreadId(taleId),
    title: 'L\'histoire sans fin touche à sa fin',
    body,
    recipientIds: await membersWithAppBut(db),
  }, now);
}

/**
 * « On écrit la fin »: no more sentences; each member writes an end until 9 h the next day. A
 * story of a single sentence goes away without a word instead. Returns true when the ends open now.
 */
export async function openEnding(db: Firestore, send: Sender, taleId: string, now: Date): Promise<boolean> {
  const ref = db.collection(TALES).doc(taleId);
  const close = stageCloseAt(now);
  const opened = await db.runTransaction(async (tx) => {
    const [tale, secret] = await Promise.all([tx.get(ref), tx.get(db.collection(TALE_LINES).doc(taleId))]);
    if (!tale.exists || tale.get('status') !== 'open') return null;
    if (linesOf(secret.data()).length < 2) return 'alone' as const;
    const votingAt = close.at;
    tx.update(ref, {
      status: 'ending', endsCount: 0, updatedAt: Timestamp.fromDate(now),
      endingAt: Timestamp.fromDate(now), votingAt: Timestamp.fromDate(votingAt), revealAt: Timestamp.fromDate(nineInParis(votingAt, 1)),
    });
    tx.set(db.collection(TALE_ENDS).doc(taleId), { ends: {}, votes: {} });
    return true;
  });
  if (opened === null) return false;
  if (opened === 'alone') {
    await deleteTale(db, taleId);
    return false;
  }
  await announceTile(db, send, `${taleThreadId(taleId)}:ending`, {
    threadId: taleThreadId(taleId),
    title: 'À toi d\'écrire la fin',
    body: `L'histoire sans fin a besoin de ta fin, jusqu'à ${close.later ? 'après-demain' : 'demain'} 9 h.`,
    recipientIds: await membersWithAppBut(db),
  }, now);
  return true;
}

/**
 * « Envoyer ma fin » (or « Modifier ma fin »): the end of the caller, or of a child they write for
 * ([forId]), changed until the vote opens. Once every member wrote one, the vote opens at once.
 */
export async function writeTaleEnd(db: Firestore, send: Sender, caller: TaleCaller, taleId: unknown, text: unknown, forId: unknown, now: Date): Promise<TaleAnswer> {
  if (!validId(taleId)) return { ok: false, reason: 'closed' };
  const clean = cleanTaleText(text);
  if (clean === null) return { ok: false, reason: 'text' };
  const who = await actingAs(db, caller, forId);
  if (!who) return { ok: false, reason: 'notAllowed' };
  const members = await allMembers(db);
  const authorId = who.as.id;
  const ref = db.collection(TALES).doc(taleId);
  const endsRef = db.collection(TALE_ENDS).doc(taleId);
  const answer = await db.runTransaction(async (tx): Promise<TaleAnswer | 'all'> => {
    const [tale, secret] = await Promise.all([tx.get(ref), tx.get(endsRef)]);
    if (!tale.exists || tale.get('status') !== 'ending' || !secret.exists) return { ok: false, reason: 'closed' };
    const ends = endsOf(secret.data());
    const end: TaleEnd = { text: clean, key: ends.get(authorId)?.key ?? randomBytes(6).toString('hex'), ...(authorId !== who.me.id ? { byId: who.me.id } : {}) };
    ends.set(authorId, end);
    tx.update(endsRef, new FieldPath('ends', authorId), end);
    tx.update(ref, { endsCount: ends.size, updatedAt: Timestamp.fromDate(now) });
    const mine = { end: clean, endKey: end.key };
    if (authorId === who.me.id) {
      tx.set(ref.collection(TALE_MINE).doc(authorId), mine, { merge: true });
    } else {
      for (const g of guardiansOf(members, who.as)) tx.set(ref.collection(TALE_MINE).doc(g), { kids: { [authorId]: mine } }, { merge: true });
    }
    return contestants(members).every((id) => ends.has(id)) ? 'all' : { ok: true, taleId };
  });
  if (answer === 'all') {
    await openVoting(db, send, taleId, now);
    return { ok: true, taleId };
  }
  return answer;
}

/**
 * « On vote »: the ends without their authors, mixed, until 9 h the next day. No end: the story
 * shows without one; a single end: chosen without a vote, shown at once. Returns true when the vote
 * or the reveal happened now.
 */
export async function openVoting(db: Firestore, send: Sender, taleId: string, now: Date): Promise<boolean> {
  const ref = db.collection(TALES).doc(taleId);
  const close = stageCloseAt(now);
  const opened = await db.runTransaction(async (tx) => {
    const [tale, secret] = await Promise.all([tx.get(ref), tx.get(db.collection(TALE_ENDS).doc(taleId))]);
    if (!tale.exists || tale.get('status') !== 'ending') return null;
    const ends = endsOf(secret.data());
    if (ends.size < 2) return 'reveal' as const;
    tx.update(ref, {
      status: 'voting', updatedAt: Timestamp.fromDate(now), endsCount: ends.size,
      ends: mixed([...ends.values()].map((e) => ({ key: e.key, text: e.text }))),
      votingAt: Timestamp.fromDate(now), revealAt: Timestamp.fromDate(close.at),
    });
    return ends.size;
  });
  if (opened === null) return false;
  if (opened === 'reveal') return revealTale(db, send, taleId, now);
  await announceTile(db, send, `${taleThreadId(taleId)}:vote`, {
    threadId: taleThreadId(taleId),
    title: 'Choisis la meilleure fin',
    body: `${opened} fins attendent ta voix, jusqu'à ${close.later ? 'après-demain' : 'demain'} 9 h.`,
    recipientIds: await membersWithAppBut(db),
  }, now);
  return true;
}

/**
 * « Voter pour cette fin » (or « Changer mon vote »): the vote of the caller, or of a child they
 * vote for ([forId]), never for their own end. Once every member voted, the story shows.
 */
export async function voteTaleEnd(db: Firestore, send: Sender, caller: TaleCaller, taleId: unknown, key: unknown, forId: unknown, now: Date): Promise<TaleAnswer> {
  if (!validId(taleId)) return { ok: false, reason: 'closed' };
  const who = await actingAs(db, caller, forId);
  if (!who) return { ok: false, reason: 'notAllowed' };
  const members = await allMembers(db);
  const voterId = who.as.id;
  const ref = db.collection(TALES).doc(taleId);
  const endsRef = db.collection(TALE_ENDS).doc(taleId);
  const answer = await db.runTransaction(async (tx): Promise<TaleAnswer | 'all'> => {
    const [tale, secret] = await Promise.all([tx.get(ref), tx.get(endsRef)]);
    if (!tale.exists || tale.get('status') !== 'voting' || !secret.exists) return { ok: false, reason: 'closed' };
    const ends = endsOf(secret.data());
    if (typeof key !== 'string' || ![...ends.values()].some((e) => e.key === key)) return { ok: false, reason: 'closed' };
    if (ends.get(voterId)?.key === key) return { ok: false, reason: 'own' };
    const votes = votesOf(secret.data());
    votes.set(voterId, key);
    tx.update(endsRef, new FieldPath('votes', voterId), key);
    if (voterId === who.me.id) {
      tx.set(ref.collection(TALE_MINE).doc(voterId), { vote: key }, { merge: true });
    } else {
      for (const g of guardiansOf(members, who.as)) tx.set(ref.collection(TALE_MINE).doc(g), { kids: { [voterId]: { vote: key } } }, { merge: true });
    }
    return contestants(members).every((id) => votes.has(id)) ? 'all' : { ok: true, taleId };
  });
  if (answer === 'all') {
    await revealTale(db, send, taleId, now);
    return { ok: true, taleId };
  }
  return answer;
}

/** What a « mine » keeps of the ends and the vote, never kept once the story shows (F1). */
const VOICE_FIELDS = ['end', 'endKey', 'vote', 'kids'] as const;

/**
 * The whole story shows: its sentences with their authors go on the tile, closed by the end the
 * family chose and followed by the others, then the single notice « L'histoire sans fin est prête ».
 * A story of a single sentence goes away without a word. Returns true when it was revealed now.
 */
export async function revealTale(db: Firestore, send: Sender, taleId: string, now: Date): Promise<boolean> {
  const ref = db.collection(TALES).doc(taleId);
  const secretRef = db.collection(TALE_LINES).doc(taleId);
  const endsRef = db.collection(TALE_ENDS).doc(taleId);
  const done = await db.runTransaction(async (tx) => {
    const [tale, secret, endsSnap] = await Promise.all([tx.get(ref), tx.get(secretRef), tx.get(endsRef)]);
    if (!tale.exists || !(TALE_UNDERWAY as readonly string[]).includes(tale.get('status'))) return null;
    const lines = linesOf(secret.data());
    if (lines.length < 2) return 'alone' as const;
    const ends = endsOf(endsSnap.data());
    const chosenId = chosenEnd(ends, votesOf(endsSnap.data()));
    const ids = [...new Set([...lines, ...[...ends].map(([authorId, e]) => ({ authorId, byId: e.byId }))]
      .flatMap((l) => [l.authorId, ...(l.byId ? [l.byId] : [])]).concat(String(secret.get('starterId') ?? '')))].filter((id) => id !== '');
    const cards = new Map<string, MemberCard | null>();
    for (const id of ids) cards.set(id, await memberCard(db, id, tx));
    const name = (id: string) => cards.get(id)?.firstName.trim() ?? '';
    const shownAs = (text: string, authorId: string, byId?: string) =>
      ({ text, authorId, authorName: name(authorId), ...(byId ? { byId, byName: name(byId) } : {}) });
    const starterId = String(secret.get('starterId') ?? '');
    const shown = lines.map((l) => shownAs(l.text, l.authorId, l.byId));
    const chosen = chosenId === null ? null : ends.get(chosenId)!;
    const others = [...ends].filter(([id]) => id !== chosenId).map(([id, e]) => shownAs(e.text, id, e.byId));
    // Audit sécurité 21/12 F1: the « mine » of each member lose their ends, keys and votes, theirs
    // and their children's: put side by side, they told who voted for whose end.
    const mines = await tx.get(ref.collection(TALE_MINE));
    // Everyone shown on the tile counts: the sentences, the chosen end and the others (FIN, 21/12).
    const authorCount = new Set([...lines.map((l) => l.authorId), ...ends.keys()]).size;
    tx.update(ref, {
      status: 'revealed', revealedAt: Timestamp.fromDate(now), updatedAt: Timestamp.fromDate(now),
      lines: shown, starterId, starterName: name(starterId), authorCount,
      ends: FieldValue.delete(),
        ...(chosen && chosenId ? { end: shownAs(chosen.text, chosenId, chosen.byId) } : {}),
      ...(others.length > 0 ? { otherEnds: mixed(others) } : {}),
    });
    // The votes are forgotten: nobody, not even the server, keeps who chose what.
    if (endsSnap.exists) tx.delete(endsRef);
    for (const m of mines.docs) {
      if (VOICE_FIELDS.some((f) => m.get(f) !== undefined)) tx.update(m.ref, Object.fromEntries(VOICE_FIELDS.map((f) => [f, FieldValue.delete()])));
    }
    return { count: lines.length, authorCount, withEnd: chosen !== null };
  });
  if (done === null) return false;
  if (done === 'alone') {
    await deleteTale(db, taleId);
    return false;
  }
  const authors = `${done.authorCount} ${done.authorCount > 1 ? 'auteurs' : 'auteur'}`;
  await announceTile(db, send, `${taleThreadId(taleId)}:ready`, {
    threadId: taleThreadId(taleId),
    title: 'L\'histoire sans fin est prête',
    body: done.withEnd
      ? `${done.count} phrases, ${authors}, et la fin choisie par la famille.`
      : `${done.count} phrases, ${authors}. Qui a écrit quoi ?`,
    recipientIds: await membersWithAppBut(db),
  }, now);
  return true;
}

/**
 * « Passer à la fin » (FIN-5): the admin principal only, from 2 sentences; the ends are written at
 * once, without the notice of the day before. Who began the story no longer ends it.
 */
export async function skipToEnd(db: Firestore, send: Sender, caller: TaleCaller, taleId: unknown, now: Date): Promise<TaleAnswer> {
  if (!validId(taleId)) return { ok: false, reason: 'closed' };
  if (!caller.isOwner) return { ok: false, reason: 'notAllowed' };
  const [tale, secret] = await Promise.all([db.collection(TALES).doc(taleId).get(), db.collection(TALE_LINES).doc(taleId).get()]);
  if (!tale.exists || tale.get('status') !== 'open') return { ok: false, reason: 'closed' };
  if (linesOf(secret.data()).length < 2) return { ok: false, reason: 'tooShort' };
  await openEnding(db, send, taleId, now);
  return { ok: true, taleId };
}

/** « Pas cette fois » of Ma journée: this story leaves the caller's list for its present time, for them only. */
export async function skipTale(db: Firestore, caller: TaleCaller, taleId: unknown): Promise<TaleAnswer> {
  if (!validId(taleId)) return { ok: false, reason: 'closed' };
  if (caller.memberId === null) return { ok: false, reason: 'notAllowed' };
  const ref = db.collection(TALES).doc(taleId);
  const tale = await ref.get();
  const field = ({ open: 'skipped', ending: 'skippedEnd', voting: 'skippedVote' } as Record<string, string>)[String(tale.get('status'))];
  if (!tale.exists || field === undefined) return { ok: false, reason: 'closed' };
  await ref.collection(TALE_MINE).doc(caller.memberId).set({ [field]: true }, { merge: true });
  return { ok: true, taleId };
}

/** « Remettre dans la gazette » (158 bis): who began it or the admin principal, once, no notice. */
export async function bringBackTale(db: Firestore, caller: TaleCaller, taleId: unknown, now: Date): Promise<TaleAnswer> {
  if (!validId(taleId)) return { ok: false, reason: 'closed' };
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
  if (!validId(taleId)) return { ok: false, reason: 'closed' };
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

/** The story, its secrets and every « mine » (a story of a single sentence at its date). */
export async function deleteTale(db: Firestore, taleId: string): Promise<void> {
  await db.recursiveDelete(db.collection(TALES).doc(taleId));
  await db.collection(TALE_LINES).doc(taleId).delete();
  await db.collection(TALE_ENDS).doc(taleId).delete();
}

const at = (d: FirebaseFirestore.QueryDocumentSnapshot, field: string) => (d.get(field) as Timestamp | undefined)?.toMillis();

/**
 * Every 30 minutes, each story whose time came moves on: the end is near the day before its 7th
 * day, the ends open its 7th day (or a story of a single sentence goes away), the vote opens 24 h
 * later, it shows 24 h after. Returns how many stories moved.
 */
export async function advanceTales(db: Firestore, send: Sender, now: Date): Promise<number> {
  const underway = await db.collection(TALES).where('status', 'in', [...TALE_UNDERWAY]).get();
  const t = now.getTime();
  let moved = 0;
  for (const d of underway.docs) {
    const status = d.get('status');
    if (status === 'open') {
      // A story begun before the contest of ends has only revealAt, its 7th day.
      const endingAt = at(d, 'endingAt') ?? at(d, 'revealAt');
      if (endingAt === undefined) continue;
      if (endingAt <= t) {
        if (await openEnding(db, send, d.id, now)) moved++;
      } else if (d.get('warned') !== true && Number(d.get('count') ?? 0) >= 2 && nineInParis(new Date(endingAt), -1).getTime() <= t) {
        // A story of a single sentence hears nothing: it would go away the next day (audit 21/12, F6).
        // warned stays unset, so a 2nd sentence written later still brings the notice.
        await d.ref.update({ warned: true });
        await warnTale(db, send, d.id, 'Demain, on écrit la fin.', now);
        moved++;
      }
    } else if (status === 'ending') {
      const votingAt = at(d, 'votingAt');
      if (votingAt !== undefined && votingAt <= t && await openVoting(db, send, d.id, now)) moved++;
    } else {
      const revealAt = at(d, 'revealAt');
      if (revealAt !== undefined && revealAt <= t && await revealTale(db, send, d.id, now)) moved++;
    }
  }
  return moved;
}

/** A member removed: their « mine » of each story goes (their sentences and ends stay, as written). */
export async function deleteTaleStateOf(db: Firestore, memberId: string): Promise<void> {
  const tales = await db.collection(TALES).select().get();
  for (const t of tales.docs) {
    const mine = t.ref.collection(TALE_MINE).doc(memberId);
    if ((await mine.get()).exists) await mine.delete();
  }
}
