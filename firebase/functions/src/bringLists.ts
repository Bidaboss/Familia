// « À apporter » dans la gazette (récit 155): the list of things to bring to an event (récit 4 bis,
// events/{eventId}/bring) gets one card in the gazette, born with its first line.
//
//   bringLists/{eventId}   written by the functions only, read by the members (like the event and
//                          its lines). One document per event that has at least one line:
//                          { date, lines, taken, firstAt, updatedAt }. The app reads the lists whose
//                          event is today or to come (date >= today), then the event and its lines:
//                          the card stands at firstAt and never comes back up by itself.
//
// Kept by onBringWritten (every line added, taken, let go or deleted) and by onEventUpdated (a new
// date). The document goes when the last line goes, or with the event. A twin « …Fam » keeps the
// lists of another family under families/{fid}/bringLists/, never in today's family.

import { FieldValue, Timestamp, type DocumentSnapshot, type Firestore } from 'firebase-admin/firestore';

export const BRING_LISTS = 'bringLists';

/** A line is taken once someone brings it: its taker, or anyone among « plusieurs possibles ». */
export function isTaken(line: DocumentSnapshot): boolean {
  if (line.get('many') === true) return ((line.get('takerIds') as string[] | undefined) ?? []).length > 0;
  return typeof line.get('takerId') === 'string';
}

/**
 * Rewrites bringLists/{eventId} from the lines of the event, in one transaction: lines added at
 * the same moment never lose a count. The first time stays the one of the first line ever added
 * while the list lives, so the card does not move.
 */
export async function syncBringList(db: Firestore, eventId: string): Promise<void> {
  const eventRef = db.collection('events').doc(eventId);
  const ref = db.collection(BRING_LISTS).doc(eventId);
  await db.runTransaction(async (tx) => {
    const [event, lines, list] = await Promise.all([tx.get(eventRef), tx.get(eventRef.collection('bring')), tx.get(ref)]);
    if (!event.exists || lines.empty) {
      if (list.exists) tx.delete(ref);
      return;
    }
    const lineCount = lines.size;
    const taken = lines.docs.filter(isTaken).length;
    const date = event.get('date') as string;
    const firstAt = (list.get('firstAt') as Timestamp | undefined) ?? earliest(lines.docs) ?? Timestamp.now();
    if (list.exists && list.get('lines') === lineCount && list.get('taken') === taken && list.get('date') === date) return;
    tx.set(ref, { date, lines: lineCount, taken, firstAt, updatedAt: FieldValue.serverTimestamp() });
  });
}

/** When the first line was added (a line written offline has its server time once it is sent). */
function earliest(lines: DocumentSnapshot[]): Timestamp | null {
  const times = lines.map((l) => l.get('createdAt') as Timestamp | undefined).filter((t): t is Timestamp => t instanceof Timestamp);
  if (times.length === 0) return null;
  return times.reduce((a, b) => (a.toMillis() <= b.toMillis() ? a : b));
}

/** The event moved to another day: its list follows, so the card leaves the gazette the day after the new date. */
export async function moveBringList(db: Firestore, eventId: string, before: string | undefined, after: string | undefined): Promise<void> {
  if (!after || before === after) return;
  const ref = db.collection(BRING_LISTS).doc(eventId);
  const list = await ref.get();
  if (list.exists) await ref.update({ date: after, updatedAt: FieldValue.serverTimestamp() });
}
