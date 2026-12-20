// La gazette (récits 115, 116): gazetteThreads/{threadId} holds the J'aime of a card of the gazette
// and, under it, its comments. The phone writes the J'aime and the comments; the server alone keeps
// what the card shows of the comments: how many (commentCount), the 2 latest (last) and who wrote one
// (commenterIds, « déjà commenté », récit 157), so a card reads one document, never the whole
// conversation (brief §9, « ne charger les commentaires complets qu'à l'ouverture du détail »).
// An event and a recipe keep their comments under their own document: their thread gets only
// commenterIds (refreshOwnCommenters). The notifications of the comments: gazetteNotices.ts.

import { FieldPath, Firestore, Timestamp } from 'firebase-admin/firestore';

/** What a card shows of one of the latest comments: who, what, when. */
export interface LastComment {
  id: string;
  authorId: string;
  authorName: string;
  text: string;
  createdAt: Timestamp | null;
}

/** Who wrote at least one of [docs], each once, sorted (the same list whatever the order read). */
export function commentersOf(docs: { get(field: string): unknown }[]): string[] {
  const ids = docs.map((d) => d.get('authorId')).filter((id): id is string => typeof id === 'string' && id !== '');
  return [...new Set(ids)].sort();
}

function sameIds(a: unknown, b: string[]): boolean {
  return Array.isArray(a) && a.length === b.length && a.every((id, i) => id === b[i]);
}

/** The 2 latest comments are kept on the thread. */
export const LAST_SHOWN = 2;

/** A comment of the card is cut here: the card shows 2 lines at most (brief §4). */
export const LAST_TEXT_MAX = 200;

/** Up to [LAST_TEXT_MAX] characters of [text], on one line. */
export function lastText(text: string): string {
  const line = text.replace(/[^\S\u00A0]+/g, ' ').trim();
  return line.length > LAST_TEXT_MAX ? `${line.slice(0, LAST_TEXT_MAX - 1)}…` : line;
}

/**
 * A comment was added or removed: the count and the 2 latest are read again from the comments
 * themselves, so a trigger that runs twice (Cloud Functions may replay an event) leaves them right.
 * The thread is written only when they changed; a thread without any J'aime nor comment left is
 * kept (its J'aime may come back), with a count of 0.
 */
export async function refreshGazetteThread(db: Firestore, threadId: string): Promise<void> {
  const ref = db.collection('gazetteThreads').doc(threadId);
  await db.runTransaction(async (tx) => {
    const thread = await tx.get(ref);
    // Only the author of each comment is read (a family writes a few dozen at most on a card).
    const authors = await tx.get(ref.collection('comments').select('authorId'));
    const count = authors.size;
    const commenterIds = commentersOf(authors.docs);
    const latest = await tx.get(ref.collection('comments').orderBy('createdAt', 'desc').limit(LAST_SHOWN));
    const last: LastComment[] = latest.docs.reverse().map((d) => ({
      id: d.id,
      authorId: String(d.get('authorId') ?? ''),
      authorName: String(d.get('authorName') ?? ''),
      text: lastText(String(d.get('text') ?? '')),
      createdAt: (d.get('createdAt') as Timestamp | undefined) ?? null,
    }));
    if (!thread.exists && count === 0) return;
    const same = thread.exists
      && thread.get('commentCount') === count
      && JSON.stringify(thread.get('last') ?? []) === JSON.stringify(last)
      && sameIds(thread.get('commenterIds'), commenterIds);
    if (same) return;
    tx.set(ref, { commentCount: count, last, commenterIds }, { merge: true });
  });
}

/**
 * Récit 157 (« déjà commenté »): a comment of an event (events/{id}/comments) or of a recipe
 * (recipes/{id}/comments) was added or removed. Who wrote one is read again from those comments and
 * kept on the thread of its card (« event:{id} », « recipe:{id} »), next to its J'aime, so the card
 * reads nothing more. Run twice, the same. Nothing is written once the event or the recipe is gone
 * (its comments go one by one after it: its thread must not come back), nor for a thread that
 * would only get an empty list.
 */
export async function refreshOwnCommenters(db: Firestore, thing: { event: string } | { recipe: string }): Promise<void> {
  const [folder, id, threadId] = 'event' in thing
    ? ['events', thing.event, `event:${thing.event}`]
    : ['recipes', thing.recipe, `recipe:${thing.recipe}`];
  const owner = db.collection(folder).doc(id);
  const ref = db.collection('gazetteThreads').doc(threadId);
  await db.runTransaction(async (tx) => {
    const [parent, thread, authors] = await Promise.all([
      tx.get(owner),
      tx.get(ref),
      tx.get(owner.collection('comments').select('authorId')),
    ]);
    if (!parent.exists) return;
    const commenterIds = commentersOf(authors.docs);
    if (!thread.exists && commenterIds.length === 0) return;
    if (thread.exists && sameIds(thread.get('commenterIds'), commenterIds)) return;
    tx.set(ref, { commenterIds }, { merge: true });
  });
}

/** A card that no longer exists (a publication removed): its J'aime and its comments go with it. */
export async function deleteGazetteThread(db: Firestore, threadId: string): Promise<void> {
  const ref = db.collection('gazetteThreads').doc(threadId);
  await db.recursiveDelete(ref.collection('comments'));
  await ref.delete();
}


/**
 * The threads whose id starts with [prefix] (« album:trips:t1: », every day of the album of a trip)
 * go with their J'aime and their comments. Returns how many went.
 */
export async function deleteGazetteThreadsFrom(db: Firestore, prefix: string): Promise<number> {
  const found = await db.collection('gazetteThreads')
    .where(FieldPath.documentId(), '>=', prefix)
    .where(FieldPath.documentId(), '<', `${prefix}\uf8ff`)
    .select().get();
  for (const d of found.docs) await deleteGazetteThread(db, d.id);
  return found.size;
}

/**
 * The cards that go when their thing goes (relecture du renfort sur #685, C2): a removed event,
 * recipe, coup de main asked by sondage, trip, film, story of a day (récit 142), publication (récit 121) or « Qui est-ce ? » photo takes the thread of its card with it, so its
 * comments do not stay readable by the family.
 */
export async function deleteGazetteThreadsOfThing(
  db: Firestore,
  thing: { event: string } | { recipe: string } | { poll: string } | { trip: string } | { film: string; trip: string } | { story: string; trip: string } | { post: string } | { whoIsIt: string },
): Promise<void> {
  if ('whoIsIt' in thing) {
    await deleteGazetteThread(db, `whoisit:${thing.whoIsIt}`);
  } else if ('post' in thing) {
    await deleteGazetteThread(db, `post:${thing.post}`);
  } else if ('film' in thing) {
    await deleteGazetteThread(db, `film:${thing.trip}:${thing.film}`);
  } else if ('story' in thing) {
    await deleteGazetteThread(db, `story:${thing.trip}:${thing.story}`);
  } else if ('trip' in thing) {
    await deleteGazetteThreadsFrom(db, `album:trips:${thing.trip}:`);
    await deleteGazetteThreadsFrom(db, `film:${thing.trip}:`);
    await deleteGazetteThreadsFrom(db, `story:${thing.trip}:`);
  } else if ('event' in thing) {
    await deleteGazetteThread(db, `event:${thing.event}`);
    await deleteGazetteThreadsFrom(db, `album:events:${thing.event}:`);
  } else if ('recipe' in thing) {
    await deleteGazetteThread(db, `recipe:${thing.recipe}`);
  } else {
    await deleteGazetteThread(db, `poll:${thing.poll}`);
  }
}
