// Les défis du mois (récit 35 ter, validé par l'admin le 30/11). One défi a month, for the whole
// family, taken from a list the admin principal keeps in Administration:
//
//   defiList/{id}   the list: title, sentence, emoji, color, button, participation, rank (the order),
//                   proposedMonth (AAAA-MM once launched, null while waiting). Written by the admin.
//   defis/{month}   the défi of a month, written by the functions only: what the list said, plus
//                   participantIds (each member once, from their first publication linked to it),
//                   posts (how many publications), bloomedAt (a first member with the app took
//                   part), remindedAt (the 15th) and endedAt (the 1st of the next month).
//   defis/{month}/posts/{postId}  one mark per counted publication, so a post counts once.
//
// No ranking and no count per person, ever: only who took part (a dot per member) and how many.
// The month changes in arrivalReminder (every 30 min), with no new onSchedule.

import { type DocumentSnapshot, FieldValue, type Firestore } from 'firebase-admin/firestore';
import { parisDay } from './logic';
import { getFirestore, inFamilyOf, ROOT_FAMILY, servedFamily } from './familyScope';
import { queueDigest } from './digest';
import { type Sender } from './store';
import { celebrateChallenge } from './tree';
import { realMembers } from './testHousehold';

/** The 8 dark tints of the ticket (spec, « Le ticket joyeux »): white text stays readable on each. */
export const DEFI_COLORS = ['forest', 'plum', 'ocean', 'berry', 'night', 'rust', 'teal', 'cocoa'] as const;
export type DefiColor = (typeof DEFI_COLORS)[number];

/** How one takes part: a photo or a few words, or a news (« Une actualité »). */
export type Participation = 'photoOrWord' | 'news';

export interface DefiItem {
  title: string;
  sentence: string;
  emoji: string;
  color: DefiColor;
  button: string;
  participation: Participation;
}

/** From this hour in Paris on the 1st, the défi of the month is launched (spec: « le 1er à 9 h »). */
export const DEFI_HOUR = 9;
/** The day of the reminder to those who have not taken part (spec, arbitrage 5). */
export const DEFI_REMINDER_DAY = 15;

/**
 * The starting list (design/defis/liste-defis-12-mois.md, final texts of 30/11), December first.
 * Titles without the month (« Le mois de Noël », as the mock-ups): the month follows the order.
 * Put in defiList once, when the list has never been filled; then it is the admin's.
 */
export const STARTING_LIST: DefiItem[] = [
  { title: 'Le mois de Noël', sentence: 'Décorations, traditions, recettes de Noël : montrez Noël chez vous.', emoji: '🎄', color: 'forest', button: 'Partager Noël chez moi', participation: 'photoOrWord' },
  { title: 'Le mois des souhaits', sentence: 'Chacun partage son souhait pour l\'année, en photo ou en quelques mots.', emoji: '🌟', color: 'night', button: 'Partager mon souhait', participation: 'photoOrWord' },
  { title: 'Le mois de la cuisine', sentence: 'Cuisinez une recette d\'un autre foyer, en photo, avec un « merci pour la recette ».', emoji: '🍲', color: 'rust', button: 'Je partage mon plat', participation: 'photoOrWord' },
  { title: 'Le mois de la nature', sentence: 'Chacun fait comme il le souhaite : une fleur, une balade, un bourgeon.', emoji: '🌱', color: 'teal', button: 'Partager un coin de nature', participation: 'photoOrWord' },
  { title: 'Le mois du jeu', sentence: 'Proposez un jeu ou une devinette, les autres répondent en commentaire.', emoji: '🎲', color: 'plum', button: 'Proposer un jeu', participation: 'photoOrWord' },
  { title: 'Le mois de la musique', sentence: 'Partagez une chanson que vous aimez, avec un mot.', emoji: '🎵', color: 'berry', button: 'Partager une chanson', participation: 'photoOrWord' },
  { title: 'Le mois du dehors', sentence: 'Une sortie ou une marche, avec une photo.', emoji: '🥾', color: 'forest', button: 'Partager ma sortie', participation: 'photoOrWord' },
  { title: 'Le mois des vacances', sentence: 'Une photo ou un mot de l\'endroit où vous êtes.', emoji: '🏖️', color: 'ocean', button: 'Partager mes vacances', participation: 'photoOrWord' },
  { title: 'Le mois des vacances, la suite', sentence: 'Une photo ou un mot de l\'endroit où vous êtes.', emoji: '⛱️', color: 'teal', button: 'Partager mes vacances', participation: 'photoOrWord' },
  { title: 'Le mois de la rentrée', sentence: 'Une photo de rentrée.', emoji: '🎒', color: 'night', button: 'Partager ma rentrée', participation: 'photoOrWord' },
  { title: 'Le mois des couleurs', sentence: 'Feuilles, ciel, arbres d\'automne : une photo quand vous en croisez une belle, plusieurs si vous voulez.', emoji: '🍂', color: 'rust', button: 'Partager une couleur', participation: 'photoOrWord' },
  { title: 'Le mois du souvenir', sentence: 'Un souvenir partagé : une photo ancienne, un objet, une histoire.', emoji: '📜', color: 'cocoa', button: 'Partager un souvenir', participation: 'photoOrWord' },
];

// config/ is shared by every family (familyScope SHARED): each family has its own marker, or the
// list of the family of today would keep every other family from ever getting its starting list.
function listSeeded(): string {
  const scope = servedFamily();
  return scope ? `config/defiListSeeded-${scope.fid}` : 'config/defiListSeeded';
}

/** The month in Paris, AAAA-MM. */
export function parisMonthOf(now: Date): string {
  return parisDay(now).slice(0, 7);
}

function parisHour(now: Date): number {
  return Number(new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/Paris', hour: '2-digit', hourCycle: 'h23' }).format(now));
}

/** The month before [month] (AAAA-MM). */
export function previousMonth(month: string): string {
  const [y, m] = month.split('-').map(Number);
  return m === 1 ? `${y - 1}-12` : `${y}-${String(m - 1).padStart(2, '0')}`;
}

/** The members who count: those with the app (every profile but a child without it). */
export async function membersWithApp(db: Firestore): Promise<string[]> {
  const members = await realMembers(db);
  return members.filter((m) => m.get('profile') !== 'childWithoutApp').map((m) => m.id);
}

/**
 * Whether the tree grows: one member with the app who took part is enough (l'admin, 24/12), the
 * others may join until the end of the month.
 */
function treeGrows(participants: Set<string>, withApp: string[]): boolean {
  return withApp.some((id) => participants.has(id));
}

/**
 * Fills defiList once, if it has never been filled. The family of today gets [STARTING_LIST];
 * another family gets the list of the family of today as it is now (l'admin principal, 11/12 : « les mêmes défis
 * que la première famille »), none proposed yet; [STARTING_LIST] when that list is empty.
 * Returns how many were added.
 */
export async function seedDefiListOnce(db: Firestore, now: Date): Promise<number> {
  const marker = db.doc(listSeeded());
  if ((await marker.get()).exists) return 0;
  const existing = await db.collection('defiList').limit(1).get();
  let added = 0;
  if (existing.empty) {
    const items = (servedFamily() ? await listOfFirstFamily() : []) as Record<string, unknown>[];
    const source = items.length > 0 ? items : STARTING_LIST.map((item, rank) => ({ ...item, rank }));
    const batch = db.batch();
    source.forEach((item) => {
      batch.set(db.collection('defiList').doc(), { ...item, proposedMonth: null, createdAt: now });
      added++;
    });
    await batch.commit();
  }
  await marker.set({ at: FieldValue.serverTimestamp(), ranAt: now, added });
  return added;
}

/** The défis of the family of today, in their order, without what belongs to that family's months. */
async function listOfFirstFamily(): Promise<Record<string, unknown>[]> {
  const list = await inFamilyOf(ROOT_FAMILY, () => getFirestore().collection('defiList').orderBy('rank').get());
  return list.docs.map((d) => {
    const { proposedMonth: _month, createdAt: _at, ...item } = d.data();
    return item;
  });
}

/**
 * From the 1st at [DEFI_HOUR] (or at the first run after, if the month has none yet), launches the
 * défi of the month: the first of the list not proposed yet, in the order of the admin. The défi
 * of the month before ends (endedAt), for its recap card. An empty list launches nothing: no card
 * until the admin puts the défis back. Returns the month launched, or null.
 */
export async function launchDefiOfMonth(db: Firestore, now: Date): Promise<string | null> {
  const month = parisMonthOf(now);
  if (parisDay(now).endsWith('-01') && parisHour(now) < DEFI_HOUR) return null;
  const ref = db.collection('defis').doc(month);
  const before = db.collection('defis').doc(previousMonth(month));
  if ((await ref.get()).exists) return null;
  const list = await db.collection('defiList').get();
  const open = list.docs
    .filter((d) => d.get('proposedMonth') == null)
    .sort((a, b) => Number(a.get('rank') ?? 0) - Number(b.get('rank') ?? 0));
  // The month a family gets its list, its défi is the one of the family of today (l'admin principal, 11/12).
  const sameAsFirst = await firstFamilyTitle(db, month);
  // Every défi proposed once (audit 21/12, F16): the list starts over, the one proposed longest ago first.
  const again = open.length === 0 ? nextAgain(list.docs.map((d) => ({ d, month: d.get('proposedMonth'), rank: d.get('rank') })), month) : null;
  const next = open.find((d) => sameAsFirst !== null && d.get('title') === sameAsFirst) ?? open[0] ?? again;
  const wasMonth = next?.get('proposedMonth') ?? null;
  return db.runTransaction(async (t) => {
    const [doc, previous, item] = await Promise.all([t.get(ref), t.get(before), next ? t.get(next.ref) : Promise.resolve(null)]);
    if (doc.exists) return null;
    if (previous.exists && !previous.get('endedAt')) t.update(before, { endedAt: now });
    if (!next || !item?.exists || (item.get('proposedMonth') ?? null) !== wasMonth) return null;
    t.create(ref, {
      listId: next.id, month,
      title: item.get('title'), sentence: item.get('sentence'), emoji: item.get('emoji'),
      color: item.get('color'), button: item.get('button'), participation: item.get('participation'),
      participantIds: [], posts: 0, bloomedAt: null, remindedAt: null, endedAt: null, startedAt: now,
    });
    t.update(next.ref, { proposedMonth: month });
    return month;
  });
}

/**
 * When every défi of the list has been proposed: the one proposed longest ago (in the order of the
 * admin for the same month), never one of [month] itself. Null for an empty list.
 */
export function nextAgain<T>(items: { d: T; month: unknown; rank: unknown }[], month: string): T | null {
  const done = items
    .filter((i) => typeof i.month === 'string' && i.month < month)
    .sort((a, b) => String(a.month).localeCompare(String(b.month)) || Number(a.rank ?? 0) - Number(b.rank ?? 0));
  return done[0]?.d ?? null;
}

/**
 * For another family, in the month its list was copied: the title of the défi of the family of
 * today for [month], or null. Afterwards each family follows its own list.
 */
async function firstFamilyTitle(db: Firestore, month: string): Promise<string | null> {
  if (!servedFamily()) return null;
  const marker = await db.doc(listSeeded()).get();
  const ranAt = marker.get('ranAt') as { toDate?: () => Date } | undefined;
  if (!ranAt?.toDate || parisMonthOf(ranAt.toDate()) !== month) return null;
  const first = await inFamilyOf(ROOT_FAMILY, () => getFirestore().collection('defis').doc(month).get());
  const title = first.get('title');
  return typeof title === 'string' ? title : null;
}

export type DefiBloom = { month: string; title: string; emoji: string };

/**
 * A publication linked to the défi of [month] (the chip « 🏆 Défi » of Publier). It counts once;
 * its author takes part from their first one. The défi of a past month counts nothing. From the
 * first member with the app who takes part, the tree blooms (bloomedAt, familyTree bloomedMonths),
 * once. Returns the défi that just bloomed, or null.
 */
export async function countDefiPost(
  db: Firestore, month: string, postId: string, authorId: string, withApp: string[], now: Date,
): Promise<DefiBloom | null> {
  if (month !== parisMonthOf(now)) return null;
  const ref = db.collection('defis').doc(month);
  const mark = ref.collection('posts').doc(postId);
  const tree = db.collection('familyTree').doc('current');
  return db.runTransaction(async (t) => {
    const [doc, seen] = await Promise.all([t.get(ref), t.get(mark)]);
    if (!doc.exists || seen.exists || doc.get('endedAt')) return null;
    t.create(mark, { authorId, at: now });
    const participants = participantsOf(doc);
    participants.add(authorId);
    const bloomed = !doc.get('bloomedAt') && treeGrows(participants, withApp);
    t.update(ref, {
      posts: FieldValue.increment(1),
      participantIds: FieldValue.arrayUnion(authorId),
      ...(bloomed ? { bloomedAt: now } : {}),
    });
    if (!bloomed) return null;
    t.set(tree, { bloomedMonths: FieldValue.arrayUnion(month), updatedAt: now }, { merge: true });
    return { month, title: String(doc.get('title')), emoji: String(doc.get('emoji')) };
  });
}

/**
 * The months where someone took part while two thirds of the members were needed (rule of before
 * 24/12): the tree grows for them too. The month in progress is told like any other; the month just
 * over grows without a word.
 */
export async function growMissedMonths(db: Firestore, send: Sender, now: Date): Promise<void> {
  const month = parisMonthOf(now);
  for (const m of [previousMonth(month), month]) {
    const bloom = await growMissedMonth(db, m, now);
    if (bloom && m === month) await celebrate(db, send, bloom, now);
  }
}

async function growMissedMonth(db: Firestore, month: string, now: Date): Promise<DefiBloom | null> {
  const ref = db.collection('defis').doc(month);
  const missed = (d: DocumentSnapshot) => d.exists && !d.get('bloomedAt') && participantsOf(d).size > 0;
  // The members are read only when there is something to catch up.
  if (!missed(await ref.get())) return null;
  const withApp = await membersWithApp(db);
  return db.runTransaction(async (t) => {
    const doc = await t.get(ref);
    if (!missed(doc) || !treeGrows(participantsOf(doc), withApp)) return null;
    t.update(ref, { bloomedAt: now });
    t.set(db.collection('familyTree').doc('current'), { bloomedMonths: FieldValue.arrayUnion(month), updatedAt: now }, { merge: true });
    return { month, title: String(doc.get('title')), emoji: String(doc.get('emoji')) };
  });
}

function participantsOf(defi: DocumentSnapshot): Set<string> {
  return new Set((defi.get('participantIds') as string[] | undefined) ?? []);
}

/** The Bonne nouvelle and the résumé of the day: the tree grows. */
async function celebrate(db: Firestore, send: Sender, bloom: DefiBloom, now: Date): Promise<void> {
  await celebrateChallenge(db, send, { ...bloom, measure: 'linked', target: 0, householdId: null }, now);
}

/**
 * The chip « 🏆 Défi » unticked on a publication already counted (l'admin, 06/12): its mark goes,
 * the count goes down, and its author stops taking part unless another of their publications is
 * linked. A tree that has bloomed stays in bloom. Only for the month in progress.
 */
export async function uncountDefiPost(db: Firestore, month: string, postId: string, now: Date): Promise<void> {
  if (month !== parisMonthOf(now)) return;
  const ref = db.collection('defis').doc(month);
  const mark = ref.collection('posts').doc(postId);
  await db.runTransaction(async (t) => {
    const [doc, seen] = await Promise.all([t.get(ref), t.get(mark)]);
    if (!doc.exists || !seen.exists || doc.get('endedAt')) return;
    const authorId = String(seen.get('authorId'));
    const theirs = await t.get(ref.collection('posts').where('authorId', '==', authorId));
    t.delete(mark);
    const stillTakesPart = theirs.docs.some((d) => d.id !== postId);
    t.update(ref, {
      posts: FieldValue.increment(-1),
      ...(stillTakesPart ? {} : { participantIds: FieldValue.arrayRemove(authorId) }),
    });
  });
}

/**
 * A gazette publication was edited: the chip « 🏆 Défi » ticked counts it, unticked takes it back.
 * Returns the défi that just bloomed, or null.
 */
export async function onDefiPostEdited(
  db: Firestore, send: Sender, postId: string,
  before: { authorId?: unknown; defi?: unknown } | undefined, after: { authorId?: unknown; defi?: unknown } | undefined, now: Date,
): Promise<DefiBloom | null> {
  const was = defiOf(before);
  const is = defiOf(after);
  if (is && is !== was) return onDefiPost(db, send, postId, after, now);
  if (was && !is) await uncountDefiPost(db, was, postId, now);
  return null;
}

/**
 * The 15th, once: the members with the app who have not taken part yet. The caller puts them in
 * their résumé of the day. Returns who to remind (empty when done, too early, or no défi).
 */
export async function defiReminderOnce(db: Firestore, withApp: string[], now: Date): Promise<string[]> {
  const day = parisDay(now);
  if (Number(day.slice(8, 10)) < DEFI_REMINDER_DAY) return [];
  const ref = db.collection('defis').doc(day.slice(0, 7));
  return db.runTransaction(async (t) => {
    const doc = await t.get(ref);
    if (!doc.exists || doc.get('remindedAt') || doc.get('endedAt')) return [];
    t.update(ref, { remindedAt: now });
    const took = new Set<string>((doc.get('participantIds') as string[] | undefined) ?? []);
    return withApp.filter((id) => !took.has(id));
  });
}

/**
 * The run of every 30 minutes (arrivalReminder): the list filled once, the défi of the month
 * launched from the 1st at 9 h, and the reminder of the 15th put in the résumé of the day of
 * those who have not taken part (except those who turned `tree` off). Reads the members only on
 * the day of the reminder. Returns the month launched, or null.
 */
export async function runDefis(db: Firestore, now: Date): Promise<string | null> {
  await seedDefiListOnce(db, now);
  const launched = await launchDefiOfMonth(db, now);
  if (Number(parisDay(now).slice(8, 10)) >= DEFI_REMINDER_DAY) {
    const defi = await db.collection('defis').doc(parisMonthOf(now)).get();
    if (defi.exists && !defi.get('remindedAt') && !defi.get('endedAt')) {
      const remind = await defiReminderOnce(db, await membersWithApp(db), now);
      const told = await unmuted(db, remind);
      if (told.length > 0) await queueDigest(db, told, { kind: 'defiReminder', month: parisMonthOf(now) }, now);
    }
  }
  return launched;
}

/** [ids] without those who turned the notices of the tree off. */
async function unmuted(db: Firestore, ids: string[]): Promise<string[]> {
  if (ids.length === 0) return [];
  const settings = await db.getAll(...ids.map((id) => db.doc(`members/${id}/settings/notifications`)));
  const muted = new Set(settings.filter((s) => s.exists && s.get('tree') === false).map((s) => s.ref.parent.parent!.id));
  return ids.filter((id) => !muted.has(id));
}

/** The month of the défi a gazette publication is linked to (its field `defi`), or null. */
export function defiOf(post: { defi?: unknown } | undefined): string | null {
  const month = post?.defi;
  return typeof month === 'string' && /^20\d{2}-(0[1-9]|1[0-2])$/.test(month) ? month : null;
}

/**
 * A gazette publication was created: if it is linked to the défi of the month, its author takes
 * part, and from the first member the tree blooms, with the notice and its Bonne nouvelle.
 */
export async function onDefiPost(
  db: Firestore, send: Sender, postId: string, post: { authorId?: unknown; defi?: unknown } | undefined, now: Date,
): Promise<DefiBloom | null> {
  const month = defiOf(post);
  if (!month || typeof post?.authorId !== 'string' || month !== parisMonthOf(now)) return null;
  const bloom = await countDefiPost(db, month, postId, post.authorId, await membersWithApp(db), now);
  if (bloom) await celebrate(db, send, bloom, now);
  return bloom;
}
