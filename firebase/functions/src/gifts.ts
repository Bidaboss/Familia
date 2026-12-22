// Listes et cadeaux (PRD, récits 9 to 10 bis): the reveal the day after the occasion, the
// birthday reminders at D-21 and D-14, the warnings to whoever reserved an item that its
// beneficiary changed, and the cleanup of what a deleted list or item leaves behind.
//
// The beneficiary of a list never gets any notification about their gifts (récit 10).

import type { DocumentSnapshot, Firestore } from 'firebase-admin/firestore';
import { FieldValue } from 'firebase-admin/firestore';
import { addDays, formatDay, Notice, parisDay, Profile } from './logic';
import { notify, Sender } from './store';
import { wasMarkedReceived, wasRevealed } from './wishesReveal';
import { cleanedUp } from './singleList';
import { withoutTestMembers } from './testHousehold';

export interface GiftMember {
  id: string;
  firstName: string;
  profile: Profile;
  parentIds: string[];
  birthDate: string | null; // AAAA-MM-JJ
  /** Read for « Cadeau commun avec… » (récit 73): a wish is shared within a household only. */
  householdId?: string;
}

export interface GiftItemData {
  title: string;
  url: string | null;
  price: number | null;
  note: string | null;
  authorId: string;
  visibleToBeneficiary: boolean;
  /** The base of its photo in Storage (récit 44), without « .jpg ». */
  photo?: string | null;
}

// --- Pure logic -------------------------------------------------------------------------------

/** The next birthday on or after [today]; 29 February is celebrated on 28 February in other years. */
export function nextBirthday(birthDate: string, today: string): string {
  const [, m, d] = birthDate.split('-').map(Number);
  const year = Number(today.slice(0, 4));
  const on = (y: number) => {
    const last = new Date(Date.UTC(y, m, 0)).getUTCDate();
    return `${y}-${String(m).padStart(2, '0')}-${String(Math.min(d, last)).padStart(2, '0')}`;
  };
  const thisYear = on(year);
  return thisYear >= today ? thisYear : on(year + 1);
}

/** Members whose birthday is exactly [days] days after [today]. */
export function birthdaysIn(members: GiftMember[], today: string, days: number): GiftMember[] {
  const target = addDays(today, days);
  return members.filter((m) => m.birthDate && m.birthDate <= today && nextBirthday(m.birthDate, today) === target);
}

/** PRD, récit 10: the adults are reminded, never the member whose birthday it is. */
export function birthdayRecipients(members: GiftMember[], birthdayId: string): string[] {
  return members.filter((m) => m.profile === 'adult' && m.id !== birthdayId).map((m) => m.id);
}

/** « dans 3 semaines » at D-21, « dans 2 semaines » at D-14, « dans 20 jours » for a reminder held a day. */
function birthdayIn(days: number): string {
  if (days === 21) return 'dans 3 semaines';
  if (days === 14) return 'dans 2 semaines';
  return days === 1 ? 'demain' : `dans ${days} jours`;
}

export function birthdayNotice(
  member: GiftMember, birthday: string, second: boolean, wishesListId: string | null, daysLeft: number = second ? 14 : 21,
): Notice {
  return {
    channel: 'gifts',
    title: `Anniversaire de ${member.firstName} ${birthdayIn(daysLeft)}`,
    // With the single list (récit 9 ter), no surprise list any more: the ideas of the family.
    body: second
      ? `Rien n'est encore réservé pour le ${formatDay(birthday)}. Regarde ses envies, ou ajoute une idée pour ${member.firstName}.`
      : `C'est le ${formatDay(birthday)}. Regarde ses envies, ou ajoute une idée pour ${member.firstName}.`,
    ...(wishesListId ? { listId: wishesListId } : {}),
  };
}

/** A list is revealed the day after its occasion. « Mes envies » has no date and is never revealed this way. */
export function isDueForReveal(list: { kind?: string; date?: string | null; revealed?: boolean }, today: string): boolean {
  return list.kind !== 'wishes' && list.kind !== 'ideas' && list.revealed !== true && typeof list.date === 'string' && list.date < today;
}

export function revealNotice(listId: string, title: string): Notice {
  return {
    channel: 'gifts',
    title: `« ${title} » : découvre tes cadeaux`,
    body: 'L\'occasion est passée : tu peux voir qui t\'a offert quoi, pour remercier.',
    listId,
  };
}

/** Only what the reservers see counts: a change of updatedAt alone warns nobody. */
export function itemChanged(before: GiftItemData, after: GiftItemData): boolean {
  const keys: (keyof GiftItemData)[] = ['title', 'url', 'price', 'note'];
  return keys.some((k) => (before[k] ?? null) !== (after[k] ?? null));
}

export function itemNotice(kind: 'edited' | 'deleted' | 'received', listId: string, beneficiaryName: string, title: string): Notice {
  if (kind === 'received') {
    return {
      channel: 'gifts',
      title: 'Réservation annulée',
      body: `${beneficiaryName} a déjà reçu « ${title} ». Ta réservation est annulée.`,
      listId,
    };
  }
  return kind === 'deleted'
    ? {
      channel: 'gifts',
      title: 'Réservation annulée',
      body: `${beneficiaryName} a retiré « ${title} » de sa liste. Ta réservation est annulée.`,
      listId,
    }
    : {
      channel: 'gifts',
      title: 'Article modifié',
      body: `${beneficiaryName} a modifié « ${title} », que tu as réservé. Jette un œil avant de l'acheter.`,
      listId,
    };
}

// --- Firestore --------------------------------------------------------------------------------

export async function loadGiftMembers(db: Firestore): Promise<GiftMember[]> {
  const snapshot = await db.collection('members').get();
  return snapshot.docs.map((doc) => ({
    id: doc.id,
    firstName: String(doc.get('firstName') ?? ''),
    profile: doc.get('profile'),
    parentIds: (doc.get('parentIds') as string[] | undefined) ?? [],
    birthDate: (doc.get('birthDate') as string | null | undefined) ?? null,
    householdId: String(doc.get('householdId') ?? ''),
  }));
}

/** Every morning: lists whose occasion was yesterday or before are revealed, and their beneficiary told. */
export async function revealGiftLists(db: Firestore, send: Sender, now: Date): Promise<number> {
  const today = parisDay(now);
  const lists = await db.collection('giftLists').where('revealed', '==', false).get();
  // « Liste unique » (récit 9 ter): a list copied into « Mes envies » and the ideas is revealed
  // there, gift by gift; revealing it here too would tell its beneficiary twice.
  const copied = new Set((await db.collection('migrations/singleList/lists').where('status', 'in', ['copied', 'partial']).get()).docs.map((d) => d.id));
  const due = lists.docs.filter((doc) => !copied.has(doc.id) && isDueForReveal(doc.data(), today));
  if (due.length === 0) return 0;
  const members = await loadGiftMembers(db);
  for (const list of due) {
    await list.ref.update({ revealed: true });
    const beneficiary = members.find((m) => m.id === list.get('beneficiaryId'));
    if (beneficiary && beneficiary.profile !== 'childWithoutApp') {
      await notify(db, send, [beneficiary.id], revealNotice(list.id, String(list.get('title') ?? '')));
    }
  }
  return due.length;
}

/**
 * Birthday reminders held back for a day because a surprise reminder went first (one notification a
 * day, audit fonctionnel 21/12 F4): giftReminderDelays/{memberId}_{birthday}_{21|14}, server only.
 */
export const REMINDER_DELAYS = 'giftReminderDelays';

/**
 * PRD, récit 10: at D-21 every adult but the birthday member is reminded; at D-14 again if nothing is
 * reserved and no surprise is in preparation for them (F2). Whoever got a surprise reminder today
 * ([alreadyTold]) gets theirs the next day, or the day after, until the birthday.
 */
export async function sendBirthdayGiftReminders(db: Firestore, send: Sender, now: Date, alreadyTold: Set<string> = new Set()): Promise<number> {
  const today = parisDay(now);
  const everyone = await loadGiftMembers(db);
  // The foyer de test has no birthday to prepare: the family would discover its member there.
  const real = await withoutTestMembers(db, everyone.map((m) => m.id));
  const members = everyone.filter((m) => real.includes(m.id));
  const told = new Set(alreadyTold);
  let sent = 0;
  const reminders: { member: GiftMember; birthday: string; second: boolean; ids: string[]; delay?: DocumentSnapshot }[] = [];
  // The ones held back earlier first: they are the oldest.
  for (const delay of (await db.collection(REMINDER_DELAYS).get()).docs) {
    const member = members.find((m) => m.id === delay.get('memberId'));
    const birthday = String(delay.get('birthday') ?? '');
    if (!member || birthday <= today) {
      await delay.ref.delete();
      continue;
    }
    const ids = (delay.get('recipientIds') as string[] | undefined) ?? [];
    reminders.push({ member, birthday, second: delay.get('second') === true, ids, delay });
  }
  for (const [days, second] of [[21, false], [14, true]] as const) {
    for (const member of birthdaysIn(members, today, days)) {
      reminders.push({ member, birthday: addDays(today, days), second, ids: birthdayRecipients(members, member.id) });
    }
  }
  for (const { member, birthday, second, ids, delay } of reminders) {
    if (second && (await nothingToRemind(db, member.id))) {
      await delay?.ref.delete();
      continue;
    }
    // A recipient who left, or is no longer an adult, is dropped.
    const adults = new Set(birthdayRecipients(members, member.id));
    const recipients = ids.filter((id) => adults.has(id) && !told.has(id));
    const later = ids.filter((id) => adults.has(id) && told.has(id));
    if (recipients.length > 0) {
      const wishes = await db.doc(`giftLists/wishes-${member.id}`).get();
      const notice = birthdayNotice(member, birthday, second, wishes.exists ? wishes.id : null, daysBetween(today, birthday));
      sent += await notify(db, send, recipients, notice);
      for (const id of recipients) told.add(id);
    }
    const ref = db.collection(REMINDER_DELAYS).doc(`${member.id}_${birthday}_${second ? 14 : 21}`);
    if (later.length === 0) {
      if (delay) await ref.delete();
    } else if (delay) {
      await ref.update({ recipientIds: later });
    } else {
      await ref.set({ memberId: member.id, birthday, second, recipientIds: FieldValue.arrayUnion(...later) }, { merge: true });
    }
  }
  return sent;
}

function daysBetween(from: string, to: string): number {
  return Math.round((Date.parse(`${to}T00:00:00Z`) - Date.parse(`${from}T00:00:00Z`)) / 86_400_000);
}

/** The D-14 reminder has nothing to say: a gift is reserved, or a surprise is in preparation (F2). */
async function nothingToRemind(db: Firestore, memberId: string): Promise<boolean> {
  const open = await db.collection('openSurprises').where('beneficiaryId', '==', memberId).limit(1).get();
  return !open.empty || hasReservation(db, memberId);
}

/** True when any item of the current lists of [memberId] is reserved. */
async function hasReservation(db: Firestore, memberId: string): Promise<boolean> {
  const lists = await db.collection('giftLists').where('beneficiaryId', '==', memberId).where('revealed', '==', false).get();
  for (const list of lists.docs) {
    const claims = await list.ref.collection('claims').limit(1).get();
    if (!claims.empty) return true;
  }
  return false;
}

/** A deleted list takes its items, reservations and parts with it. */
export async function deleteGiftListContent(db: Firestore, listId: string): Promise<void> {
  const list = db.collection('giftLists').doc(listId);
  await db.recursiveDelete(list.collection('items'));
  await db.recursiveDelete(list.collection('claims'));
  await db.recursiveDelete(list.collection('received'));
}

/**
 * PRD rév. 151: the amount of a part is read by its author and the responsible only. The others
 * see the total and the number of parts, kept here on the reservation after each change.
 */
export async function updateSharesTotal(db: Firestore, listId: string, itemId: string): Promise<void> {
  const claim = db.collection('giftLists').doc(listId).collection('claims').doc(itemId);
  // In a transaction: two parts added in the same second start two runs, and the one that read
  // before the second part must not write its older total over the newer one.
  await db.runTransaction(async (tx) => {
    const [snapshot, shares] = await Promise.all([tx.get(claim), tx.get(claim.collection('shares'))]);
    if (!snapshot.exists) return;
    const amounts = shares.docs.map((s) => Number(s.get('amount'))).filter((n) => Number.isFinite(n) && n > 0);
    const total = Math.round(amounts.reduce((sum, n) => sum + n, 0) * 100) / 100;
    if (snapshot.get('sharesTotal') === total && snapshot.get('sharesCount') === amounts.length) return;
    tx.update(claim, { sharesTotal: total, sharesCount: amounts.length });
  });
}

/** The parts of a released joint gift go with it. */
export async function deleteClaimShares(db: Firestore, listId: string, itemId: string): Promise<void> {
  await db.recursiveDelete(db.collection('giftLists').doc(listId).collection('claims').doc(itemId).collection('shares'));
}

/**
 * « Déjà acheté » (récit 68): a removed wish, or one marked « Reçue », leaves no participation behind.
 * Nobody could read nor take them back any more.
 */
export async function deleteItemContributions(db: Firestore, listId: string, itemId: string): Promise<void> {
  const item = db.collection('giftLists').doc(listId).collection('items').doc(itemId);
  await db.recursiveDelete(item.collection('contributions'));
  await db.recursiveDelete(item.collection('contributors'));
}

/** Who reserved the item, or took part in its joint gift. */
async function reservers(db: Firestore, listId: string, itemId: string): Promise<{ claim: DocumentSnapshot; ids: string[] }> {
  const claim = await db.collection('giftLists').doc(listId).collection('claims').doc(itemId).get();
  if (!claim.exists) return { claim, ids: [] };
  const shares = await claim.ref.collection('shares').get();
  const ids = new Set<string>([String(claim.get('holderId')), ...shares.docs.map((s) => s.id)]);
  return { claim, ids: [...ids] };
}

/**
 * The beneficiary's side may change or remove a reserved item (a refusal would give the surprise
 * away, see firestore.rules): whoever reserved it is warned. A removed item also loses its
 * reservation and parts.
 */
export async function onGiftItemChanged(
  db: Firestore, send: Sender, listId: string, itemId: string, before: GiftItemData | undefined, after: GiftItemData | undefined,
): Promise<number> {
  if (!before) return 0;
  if (after && !itemChanged(before, after)) return 0;
  // A revealed wish left the list for « On m'a offert »: nothing was cancelled (wishesReveal.ts).
  if (!after && (await wasRevealed(db, listId, itemId))) return 0;
  // An old list removed after the 21st (PRODUIT-58): its gifts live on in their copies.
  if (!after && (await cleanedUp(db, listId))) return 0;
  const { claim, ids } = await reservers(db, listId, itemId);
  // Offered in a surprise (« C'est offert »): it was given, not removed; nobody reads « supprimée ».
  const offered = !after && Boolean((before as { offeredIn?: unknown }).offeredIn);
  let sent = 0;
  if (ids.length > 0 && !offered) {
    const list = await db.collection('giftLists').doc(listId).get();
    const beneficiaryId = String(list.get('beneficiaryId') ?? '');
    const members = await loadGiftMembers(db);
    const name = members.find((m) => m.id === beneficiaryId)?.firstName ?? 'Le bénéficiaire';
    // Only the reservers learn it, never the beneficiary, nor the author of the change.
    const recipients = ids.filter((id) => id !== beneficiaryId && id !== before.authorId);
    const title = (after ?? before).title;
    const kind = after ? 'edited' : (await wasMarkedReceived(db, listId, itemId)) ? 'received' : 'deleted';
    if (recipients.length > 0) sent = await notify(db, send, recipients, itemNotice(kind, listId, name, title));
  }
  if (!after && claim.exists) await db.recursiveDelete(claim.ref);
  return sent;
}

/** A removed member: the lists made for them go too. */
export async function deleteMemberGiftLists(db: Firestore, memberId: string): Promise<void> {
  const lists = await db.collection('giftLists').where('beneficiaryId', '==', memberId).get();
  for (const list of lists.docs) await db.recursiveDelete(list.ref);
}
