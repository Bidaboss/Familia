// Régler mes notifications (PRD, récit 6 quinquies). Each member chooses what reaches them, in
// members/{id}/settings/notifications:
// - one switch per family (`planning`, `reminders`, `gifts`, `goodNews`, `comments`,
//   `helpRequests`, `trips`, `weekly`): `false` turns it off. The three levels of the screen
//   (« Tout », « L'essentiel », « Presque rien ») only set these switches at once, so a switch
//   changed afterwards always counts;
// - `newPosts` (récit 153, « Nouvelles publications »): `'daily'` keeps the new publications of the
//   gazette for one résumé at 18 h (gazetteNotices.ts, sendGazetteDigest); anything else, or no key,
//   is « Toutes », at once (récit 147). Its own setting: the switch `comments` never mutes them;
// - `quietHours`: holds what comes between 22 h and 8 h (Paris) until 8 h, grouped. On unless
//   set to `false` (nuit du 21 : a member who never opened their settings sleeps too).
// What aims at the member directly never goes quiet: a « Rejoignez-moi », a coup de main they
// took, the Bonne nouvelle of a child they are responsible for (AVIS-12), a capsule opened for
// them, an answer to « Mes demandes », the consumption alert of the admin principal.
//
// quietQueue/{memberId} holds the notices kept for the morning (`items`); only the functions use it.
// Plusieurs familles (F10, 21/12): it stays at the root for every family, as notifyLog, so that a
// member of two families gets one night and one count of the hour (règle du 06/12, « comptés
// ensemble »). An item held for another family carries `heldIn` (its id): at 8 h it goes out as
// that family, and a night of two families names each item of the other one.
//
// The Mode présentation (récit 48) was removed on 18/11 (PRODUIT-132): config/presentation, if it
// still exists, is ignored.
//
// Résumé du soir (récit 70) was removed on 30/11 (DEV-2): every small news goes at once. The
// settings may still hold `evening*` keys, ignored.

import { FieldValue, type Firestore } from 'firebase-admin/firestore';
import { inFamilyOf, ROOT_FAMILY, rootOf, scopedFirestore, servedFamily } from './familyScope';
import type { Channel } from './logic';
import { withoutTestMembers } from './testHousehold';

export type Family = 'planning' | 'reminders' | 'gifts' | 'goodNews' | 'comments' | 'helpRequests' | 'trips' | 'weekly';

export const FAMILIES: readonly Family[] = ['planning', 'reminders', 'gifts', 'goodNews', 'comments', 'helpRequests', 'trips', 'weekly'];

/** The family of each Android channel; null for a channel that only carries what aims at me. */
export const FAMILY_OF: Readonly<Record<Channel, Family | null>> = {
  events: 'planning',
  reminders: 'reminders',
  gifts: 'gifts',
  goodNews: 'goodNews',
  // La bienvenue d'un nouveau membre (récit 43) is a good news of the family.
  welcome: 'goodNews',
  comments: 'comments',
  helpRequests: 'helpRequests',
  trips: 'trips',
  // Le rappel du soir des stories (récit 142, règle 11): a notice of the trips, its own Android channel.
  storyReminder: 'trips',
  // « Rendez-vous de la semaine »: souvenirs, défi, récap, question de la semaine, vœux.
  weekly: 'weekly',
  souvenirs: 'weekly',
  tree: 'weekly',
  recap: 'weekly',
  birthdays: 'weekly',
  joinMe: null,
  capsules: null,
  feedback: null,
  admin: null,
};

/** What the filter needs to know of a notice. */
export interface Filtered {
  channel: Channel;
  /** Aimed at the member directly: never muted, whatever the settings. */
  direct?: boolean;
  /** A reaction (« Inès a réagi »). */
  reaction?: boolean;
  /** Sent by the admin principal (a good news of the meal): never held back by the burst cap. */
  fromOwner?: boolean;
  /**
   * A member named in the gazette: unlike [direct] it
   * keeps the quiet hours (récit 119, « mentions comprises ») and the settings of the comments.
   */
  named?: boolean;
  /**
   * A new publication of the gazette, told to the whole family (récit 147): it keeps the quiet
   * hours, is never held back by the burst cap, and follows « Nouvelles publications » (récit 153),
   * never the switch of the comments: a member who chose « Une fois par jour » does not get it.
   */
  newPost?: boolean;
  /** The résumé of 18 h of the new publications (récit 153): as [newPost], for « Une fois par jour ». */
  postDigest?: boolean;
  /** Keeps the quiet hours and the settings, never held back by the burst cap (« J'aime » on a card of vœux, récit 149). */
  uncapped?: boolean;
  /**
   * Timed for where it is read (a « rappel du départ », F12 and AUDIT-31): the quiet hours,
   * which are those of Paris, do not hold it; unlike [direct], the settings still apply.
   */
  awake?: boolean;
}

export interface Prefs {
  off: ReadonlySet<Family>;
  quietHours: boolean;
  /** « Nouvelles publications : Une fois par jour » (récit 153); false is « Toutes », the default. */
  dailyPosts: boolean;
}

export const DEFAULT_PREFS: Prefs = { off: new Set(), quietHours: true, dailyPosts: false };

/** The settings document as the app writes it; anything unknown keeps the default. */
export function prefsFrom(data: Record<string, unknown> | undefined): Prefs {
  if (!data) return DEFAULT_PREFS;
  return {
    off: new Set(FAMILIES.filter((f) => data[f] === false)),
    quietHours: data.quietHours !== false,
    dailyPosts: data.newPosts === 'daily',
  };
}

/** Whether [notice] may reach a member with [prefs] at all. */
export function allows(prefs: Prefs, notice: Filtered): boolean {
  const family = FAMILY_OF[notice.channel];
  if (notice.direct || family === null) return true;
  // « Nouvelles publications » (récit 153): their own setting, never the switch of the comments.
  if (notice.newPost) return !prefs.dailyPosts;
  if (notice.postDigest) return prefs.dailyPosts;
  return !prefs.off.has(family);
}

function parisHour(now: Date): number {
  return Number(new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/Paris', hour: '2-digit', hourCycle: 'h23' }).format(now));
}

/** From 22 h to 8 h in Paris. */
export function isQuietHour(now: Date): boolean {
  const hour = parisHour(now);
  return hour >= 22 || hour < 8;
}

export async function loadPrefs(db: Firestore, memberIds: string[]): Promise<Map<string, Prefs>> {
  const prefs = new Map<string, Prefs>();
  if (memberIds.length === 0) return prefs;
  const docs = await db.getAll(...memberIds.map((id) => db.doc(`members/${id}/settings/notifications`)));
  docs.forEach((doc, i) => prefs.set(memberIds[i], prefsFrom(doc.data())));
  return prefs;
}

/** Who gets [notice] now and who gets it at 8 h; the others turned it off. */
export async function audience(db: Firestore, memberIds: string[], notice: Filtered, now: Date): Promise<{ now: string[]; later: string[] }> {
  const prefs = await loadPrefs(db, memberIds);
  // What aims at the member directly rings even at night: a « rejoins-moi » cannot wait for 8 h.
  const quiet = isQuietHour(now) && !notice.direct && !notice.awake && FAMILY_OF[notice.channel] !== null;
  const result = { now: [] as string[], later: [] as string[] };
  for (const id of memberIds) {
    const p = prefs.get(id) ?? DEFAULT_PREFS;
    if (!allows(p, notice)) continue;
    if (quiet && p.quietHours) result.later.push(id);
    else result.now.push(id);
  }
  return result;
}

/**
 * The phone a notice goes to: its member, and whether its app shows the buttons of a notification
 * (AUDIT-2: `actions` on members/{id}/devices/{token}, written by the APK that knows them).
 */
export interface Device { memberId: string; actions: boolean }

export type AnySender<N> = (token: string, notice: N, device?: Device) => Promise<'ok' | 'unregistered' | 'error'>;

/** Sends [notice] to every phone of [memberIds], forgetting the phones that are gone. */
export async function sendToDevices<N>(db: Firestore, send: AnySender<N>, memberIds: string[], notice: N): Promise<number> {
  return (await sendCounting(db, send, memberIds, notice)).sent;
}

/** As [sendToDevices], also counting the phones that could not be reached this time. */
async function sendCounting<N>(db: Firestore, send: AnySender<N>, memberIds: string[], notice: N): Promise<{ sent: number; failed: number }> {
  let sent = 0;
  let failed = 0;
  for (const memberId of memberIds) {
    const devices = await db.collection('members').doc(memberId).collection('devices').get();
    for (const device of devices.docs) {
      const result = await send(device.id, notice, { memberId, actions: device.get('actions') === true });
      if (result === 'ok') sent++;
      if (result === 'error') failed++;
      if (result === 'unregistered') await device.ref.delete();
    }
  }
  return { sent, failed };
}

/**
 * The clock of [deliver] when no `now` is given: the real time in production. The tests fix it to
 * the afternoon (test/setup.ts), so a suite run at night is not held by « Calme la nuit ».
 */
let clock: () => Date = () => new Date();

/** The time a notice takes when it is not given one: see [setClockForTests]. */
export function noticeTime(): Date {
  return clock();
}

/** Tests only: the time [deliver] takes when it is not given one. */
export function setClockForTests(next: () => Date): void {
  clock = next;
}

/** The single way out for a notice: filtered by each member's settings, held during quiet hours, never for the foyer de test. */
export async function deliver<N extends Filtered>(db: Firestore, send: AnySender<N>, memberIds: string[], notice: N, now: Date = noticeTime()): Promise<number> {
  const { now: ready, later } = await audience(db, await withoutTestMembers(db, memberIds), notice, now);
  if (later.length > 0) await holdForMorning(db, later, notice, now);
  // What was held above for the night is not counted: it was not sent.
  const { go, wait } = burstCap && cappable(notice) ? await splitBurst(db, ready, now) : { go: ready, wait: [] };
  if (wait.length > 0) {
    const item = { ...JSON.parse(JSON.stringify(notice)), heldAt: now.toISOString() };
    const batch = db.batch();
    for (const id of wait) batch.set(db.collection(BURST_QUEUE).doc(id), { items: FieldValue.arrayUnion(item) }, { merge: true });
    await batch.commit();
  }
  return sendToDevices(db, send, go, notice);
}

// --- Avalanche de notifications (démo du 21) -----------------------------------------------------
//
// When a dozen people arrive, react and post in the same hour, nobody's phone should ring more than
// BURST_MAX times an hour. notifyLog/{memberId} keeps when the last notices went out; past the cap,
// a notice waits in burstQueue/{memberId}, and arrivalReminder (every 30 min) sends what waited as
// one notice. What cannot wait is never counted nor held: « Rejoins-moi », the reminders of an
// event, the retours, the admin and the good news of the admin principal. Only the functions read and write these two collections.

/** At most this many notices an hour on a member's phone, the grouped ones included. */
export const BURST_MAX = 3;
export const BURST_WINDOW_MS = 60 * 60 * 1000;
const BURST_QUEUE = 'burstQueue';
const NOTIFY_LOG = 'notifyLog';

/** Channels whose notifications may hold a surprise (gifts, time capsules). Same list in NotificationChannels.kt. */
export const PRIVATE_CHANNELS: ReadonlySet<Channel> = new Set<Channel>(['gifts', 'capsules']);

/** What always rings at once, whatever came before. */
const NEVER_CAPPED: ReadonlySet<Channel> = new Set<Channel>(['joinMe', 'reminders', 'feedback', 'admin']);

// Turned on once by index.ts, so the sends of the other tests are never counted.
let burstCap = false;

/** Counts the notices of each member and groups what goes past [BURST_MAX] an hour. */
export function capBursts(on = true): void {
  burstCap = on;
}

export function cappable(notice: Filtered): boolean {
  // The good news of the admin principal (the photo of the meal) rings at once.
  // A new publication of the gazette rings at once too (récit 147), the night apart.
  return !NEVER_CAPPED.has(notice.channel) && notice.fromOwner !== true && notice.newPost !== true && notice.postDigest !== true && notice.uncapped !== true;
}

/**
 * Takes one of [memberId]'s places of the hour, if one is left (a transaction, so two sends never
 * take the same). At the root for every family (F10): two families share the same 3 places.
 */
async function takeSlot(db: Firestore, memberId: string, now: Date): Promise<boolean> {
  const ref = rootOf(db).collection(NOTIFY_LOG).doc(memberId);
  return db.runTransaction(async (tx) => {
    const since = now.getTime() - BURST_WINDOW_MS;
    const at = ((await tx.get(ref)).get('at') as string[] | undefined ?? []).filter((t) => Date.parse(t) > since);
    if (at.length >= BURST_MAX) return false;
    tx.set(ref, { at: [...at, now.toISOString()] });
    return true;
  });
}

async function splitBurst(db: Firestore, memberIds: string[], now: Date): Promise<{ go: string[]; wait: string[] }> {
  const result = { go: [] as string[], wait: [] as string[] };
  for (const id of memberIds) {
    // A failed count never stops a notice: it then goes as usual.
    let free = true;
    try {
      free = await takeSlot(db, id, now);
    } catch (e) {
      console.error('notifyLog: count failed', id, e);
    }
    (free ? result.go : result.wait).push(id);
  }
  return result;
}

/** Aimed at me and waiting for my answer: the Planning (a car) and Entraide (a turn, a loan, a coup de main). */
export function asksAnswer(notice: Filtered): boolean {
  return notice.direct === true && (notice.channel === 'events' || notice.channel === 'helpRequests');
}

/**
 * What waited past the cap, as few notices as possible: the notices of a same tag (the cards of the
 * day) keep the last one, a surprise keeps its private channel, and the rest is one notice.
 */
export function burstNotices<N extends Filtered & { title: string; body: string; tag?: string }>(items: N[], heading = 'Dans Familia'): N[] {
  const byTag = new Map<string, number>();
  items.forEach((n, i) => { if (n.tag) byTag.set(n.tag, i); });
  const kept = items.filter((n, i) => !n.tag || byTag.get(n.tag) === i);
  const shared = kept.filter((n) => !PRIVATE_CHANNELS.has(n.channel));
  const surprises = morningNotices(kept.filter((n) => PRIVATE_CHANNELS.has(n.channel)), heading);
  if (shared.length <= 1) return [...shared, ...surprises];
  const counts = new Map<Channel, number>();
  for (const n of shared) counts.set(n.channel, (counts.get(n.channel) ?? 0) + 1);
  const channel = [...counts.entries()].sort((a, b) => b[1] - a[1])[0][0];
  // A notice that asks me something (« C'est ton tour », a passenger, a loan) is never lost in the
  // group: it comes first, and the group says that an answer is waiting.
  const asks = shared.filter(asksAnswer);
  const titles = [...new Set([...asks, ...shared.filter((n) => !asksAnswer(n))].map((n) => n.title))].join(' · ');
  const body = `${asks.length > 0 ? 'Une demande attend ta réponse. ' : ''}${shared.length} notifications : ${titles}`;
  // With a demand inside, the group is aimed at me too: it rings at night as the demand alone would.
  const one = { channel, title: heading, body: body.length > MAX_BODY ? `${body.slice(0, MAX_BODY - 1)}…` : body, ...(asks.length > 0 ? { direct: true } : {}) } as N;
  return [one, ...surprises];
}

/**
 * From arrivalReminder: for each member who has a free place again, what waited goes out grouped,
 * taking one place. The night waits for 8 h, as in [deliver]; what reached none of the phones waits for the next run, for a day at most.
 */
export async function sendBurstHeld<N extends Filtered & { title: string; body: string; tag?: string }>(db: Firestore, send: AnySender<N>, now: Date): Promise<number> {
  const queues = await db.collection(BURST_QUEUE).get();
  if (queues.empty) return 0;
  let sent = 0;
  for (const queue of queues.docs) {
    const prefs = (await loadPrefs(db, [queue.id])).get(queue.id) ?? DEFAULT_PREFS;
    const waits = (notice: N): 'quietQueue' | null => {
      if (isQuietHour(now) && prefs.quietHours && !notice.direct && !notice.awake && FAMILY_OF[notice.channel] !== null) return 'quietQueue';
      return null;
    };
    const group = (items: (N & { heldAt?: string })[]) => burstNotices(items
      .filter((n) => !n.heldAt || now.getTime() - Date.parse(n.heldAt) < MAX_HELD_MS)
      .map(({ heldAt: _heldAt, ...n }) => n as unknown as N));
    // A place of the hour is taken only when something rings now (note C1 de #295); still at the
    // cap, everything waits for the next run.
    const ringing = group((queue.get('items') as (N & { heldAt?: string })[] | undefined) ?? []).some((n) => waits(n) === null);
    if (ringing && !(await takeSlot(db, queue.id, now))) continue;
    const items = await db.runTransaction(async (tx) => {
      const doc = await tx.get(queue.ref);
      tx.delete(queue.ref);
      return ((doc.get('items') as (N & { heldAt?: string })[] | undefined) ?? []);
    });
    const again: unknown[] = [];
    for (const notice of group(items)) {
      const item = { ...JSON.parse(JSON.stringify(notice)), heldAt: now.toISOString() };
      const queueName = waits(notice);
      if (queueName !== null) {
        await holdForMorning(db, [queue.id], notice, now);
        continue;
      }
      let result = { sent: 0, failed: 0 };
      try {
        result = await sendCounting(db, send, [queue.id], notice);
      } catch (e) {
        console.error('burstQueue: send failed', queue.id, e);
        result = { sent: 0, failed: 1 };
      }
      sent += result.sent;
      if (result.sent === 0 && result.failed > 0) again.push(item);
    }
    if (again.length > 0) await queue.ref.set({ items: FieldValue.arrayUnion(...again) }, { merge: true });
  }
  return sent;
}

const MAX_BODY = 180;

/**
 * The notices of the night, one per channel so that a surprise keeps its private channel: a
 * single one as it came, several as « Cette nuit dans Familia » with their titles.
 */
export function morningNotices<N extends Filtered & { title: string; body: string }>(items: N[], heading = 'Cette nuit dans Familia'): N[] {
  const byChannel = new Map<Channel, N[]>();
  for (const item of items) byChannel.set(item.channel, [...(byChannel.get(item.channel) ?? []), item]);
  return [...byChannel.values()].map((group) => {
    if (group.length === 1) return group[0];
    const titles = [...new Set(group.map((n) => n.title))].join(' · ');
    const body = `${group.length} notifications : ${titles}`;
    return { channel: group[0].channel, title: heading, body: body.length > MAX_BODY ? `${body.slice(0, MAX_BODY - 1)}…` : body } as N;
  });
}

/** A notice of the night that still cannot go out after a day is dropped: it is no longer news. */
const MAX_HELD_MS = 24 * 60 * 60 * 1000;

/** A notice kept for 8 h: what [deliver] stores, with the family it was held for (F10). */
type Held<N> = N & { heldAt?: string; heldIn?: string };

/**
 * Keeps [notice] for 8 h for [memberIds], in the quietQueue of the root whatever family is being
 * served (F10): an item of another family carries `heldIn`. Firestore refuses undefined fields: the
 * notice is kept as plain JSON.
 */
export async function holdForMorning(db: Firestore, memberIds: string[], notice: object, now: Date): Promise<void> {
  if (memberIds.length === 0) return;
  const scope = servedFamily();
  const item = { ...JSON.parse(JSON.stringify(notice)), heldAt: now.toISOString(), ...(scope ? { heldIn: scope.fid } : {}) };
  const root = rootOf(db);
  const batch = root.batch();
  for (const id of memberIds) batch.set(root.collection('quietQueue').doc(id), { items: FieldValue.arrayUnion(item) }, { merge: true });
  await batch.commit();
}

/**
 * The family a group of the night goes out as: the family of today when one of its items is
 * of it, else the family of the last item. The items of another family than that one start with
 * « Nom de la famille · », so a night of two families says which is which.
 */
export function nightFamily<N extends { title: string }>(group: Held<N>[], names: ReadonlyMap<string, string>): { fid: string; items: N[] } {
  const of = (n: Held<N>) => n.heldIn ?? ROOT_FAMILY;
  const fid = group.some((n) => of(n) === ROOT_FAMILY) ? ROOT_FAMILY : of(group[group.length - 1]);
  const items = group.map(({ heldAt: _heldAt, heldIn, ...n }) => {
    const plain = n as unknown as N;
    const other = (heldIn ?? ROOT_FAMILY) !== fid;
    return other ? { ...plain, title: `${names.get(heldIn ?? '') ?? 'Famille'} · ${plain.title}` } : plain;
  });
  return { fid, items };
}

/**
 * A group of the night split by person (C1 du renfort, 21/12): the items of another family join the
 * family the group goes out as (see [nightFamily]) only when the card of [memberId] there has the
 * same address; else each such family goes alone, to its own phones. So the same id given to two
 * different people never carries one's night to the other.
 */
export async function samePersonGroups<N>(root: Firestore, memberId: string, group: Held<N>[]): Promise<Held<N>[][]> {
  const of = (n: Held<N>) => n.heldIn ?? ROOT_FAMILY;
  const fids = [...new Set(group.map(of))];
  if (fids.length <= 1) return [group];
  const lead = fids.includes(ROOT_FAMILY) ? ROOT_FAMILY : of(group[group.length - 1]);
  const emails = new Map<string, string | null>();
  for (const fid of fids) {
    const card = await root.doc(`${fid === ROOT_FAMILY ? '' : `families/${fid}/`}members/${memberId}`).get();
    const email = card.get('email');
    emails.set(fid, typeof email === 'string' && email.trim() !== '' ? email.trim().toLowerCase() : null);
  }
  const leadEmail = emails.get(lead) ?? null;
  const joins = (fid: string) => fid === lead || (leadEmail !== null && emails.get(fid) === leadEmail);
  return [group.filter((n) => joins(of(n))), ...fids.filter((f) => !joins(f)).map((f) => group.filter((n) => of(n) === f))];
}

/**
 * From 8 h, what was held during the night goes out, once. Returns how many phones got something.
 * A channel that reached none of the member's phones (an error, the network) goes back to the
 * queue and is tried again by the next run, for a day at most.
 *
 * The queue is at the root for every family (F10): the run of the family of today sends it all,
 * each group as its family (the phones and the name of that family). The run of another family only
 * empties what its own folder may still hold from before 21/12.
 */
export async function sendHeldNotices<N extends Filtered & { title: string; body: string; tag?: string }>(db: Firestore, send: AnySender<N>, now: Date): Promise<number> {
  if (isQuietHour(now)) return 0;
  const legacy = servedFamily() !== null;
  const root = rootOf(db);
  const queues = await (legacy ? db : root).collection('quietQueue').get();
  if (queues.empty) return 0;
  const names = new Map<string, string>();
  if (!legacy) {
    for (const card of (await root.collection('families').get()).docs) names.set(card.id, (card.get('name') as string | undefined)?.trim() || 'Famille');
  }
  let sent = 0;
  for (const queue of queues.docs) {
    // Taken and emptied at once, so two runs never send the same night twice.
    const items = await db.runTransaction(async (tx) => {
      const doc = await tx.get(queue.ref);
      tx.delete(queue.ref);
      return ((doc.get('items') as Held<N>[] | undefined) ?? []);
    });
    // One notice for the whole night, a surprise apart on its own channel (no avalanche at 8 h):
    // the shared items go together, each private channel by itself.
    // A message of the admin principal (récit 69) goes alone too, whole, so its tap opens it.
    const alone = (n: N) => n.channel === 'admin';
    const shared = items.filter((n) => !PRIVATE_CHANNELS.has(n.channel) && !alone(n));
    const groups: Held<N>[][] = shared.length > 0 ? [shared] : [];
    for (const channel of new Set(items.map((n) => n.channel).filter((c) => PRIVATE_CHANNELS.has(c)))) {
      groups.push(items.filter((n) => n.channel === channel));
    }
    for (const n of items.filter(alone)) groups.push([n]);
    // The same id in two families is the same person only with the same address (C1 du renfort).
    const byPerson: Held<N>[][] = legacy ? groups : (await Promise.all(groups.map((g) => samePersonGroups(root, queue.id, g)))).flat();
    const again: Held<N>[] = [];
    for (const group of byPerson) {
      const { fid, items: plain } = legacy ? { fid: ROOT_FAMILY, items: group.map(({ heldAt: _heldAt, ...n }) => n as unknown as N) } : nightFamily(group, names);
      const [notice] = burstNotices(plain, 'Cette nuit dans Familia');
      let result = { sent: 0, failed: 0 };
      try {
        // The family of today (or the folder of a legacy run) as it is; another family as itself:
        // its phones, and « Nom · » with its id on the notice (getMessaging of familyScope).
        result = legacy || fid === ROOT_FAMILY
          ? await sendCounting(db, send, [queue.id], notice)
          : await inFamilyOf(fid, () => sendCounting(scopedFirestore(root, fid), send, [queue.id], notice));
      } catch (e) {
        console.error('quietQueue: send failed', queue.id, e);
        result = { sent: 0, failed: 1 };
      }
      sent += result.sent;
      if (result.sent === 0 && result.failed > 0) {
        again.push(...group.filter((n) => !n.heldAt || now.getTime() - Date.parse(n.heldAt) < MAX_HELD_MS));
      }
    }
    if (again.length > 0) await queue.ref.set({ items: FieldValue.arrayUnion(...again) }, { merge: true });
  }
  return sent;
}


/** A member who leaves takes their held notices with them. */
export async function deleteQuietQueueOf(db: Firestore, memberId: string): Promise<void> {
  // The night is shared by the families of the member (F10): only what was held for the family
  // they leave goes. Their count of the hour (a few times of the last hour) goes only with the
  // family of today, a twin leaves it to their other families.
  const fid = servedFamily()?.fid ?? ROOT_FAMILY;
  const night = rootOf(db).collection('quietQueue').doc(memberId);
  await db.runTransaction(async (tx) => {
    const items = ((await tx.get(night)).get('items') as { heldIn?: string }[] | undefined) ?? [];
    const kept = items.filter((n) => (n.heldIn ?? ROOT_FAMILY) !== fid);
    if (kept.length === 0) tx.delete(night);
    else if (kept.length < items.length) tx.set(night, { items: kept });
  });
  // What a family folder may still hold from before 21/12.
  if (fid !== ROOT_FAMILY) await db.collection('quietQueue').doc(memberId).delete();
  // What the résumé du soir (removed on 30/11) may have left behind.
  await db.collection('eveningQueue').doc(memberId).delete();
  // What the Mode présentation (removed on 18/11) may have left behind.
  await db.collection('presentationQueue').doc(memberId).delete();
  await db.collection(BURST_QUEUE).doc(memberId).delete();
  if (fid === ROOT_FAMILY) await db.collection(NOTIFY_LOG).doc(memberId).delete();
}
