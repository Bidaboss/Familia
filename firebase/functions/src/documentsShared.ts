// « Documents » become private by default (DESIGN-105, décision de l'admin du 24/11): each one lists who reads it in
// sharedWith. Those written before were given the participants of their trip once (24/11, the
// marker migrations/documentsShared stays in the base; the code left on 05/12, AUDIT-11).

import { FieldValue, type Firestore } from 'firebase-admin/firestore';

/**
 * Who stops reading a document when [gone] leave the trip: all of them but its owner, whose own
 * documents stay theirs (they go with the usual deletion rules).
 */
export function readersToDrop(gone: string[], ownerId: unknown): string[] {
  return gone.filter((id) => id !== ownerId);
}

/**
 * Takes those who left the trip off the sharedWith of its documents (relecture de la 598): Firestore
 * already refuses them, and this way Storage, which only reads the document, refuses them too.
 * Returns how many documents changed.
 */
export async function unshareDocuments(db: Firestore, tripId: string, gone: string[]): Promise<number> {
  if (gone.length === 0) return 0;
  const documents = db.collection('trips').doc(tripId).collection('documents');
  const seen = new Set<string>();
  let count = 0;
  // array-contains-any takes at most 30 values.
  for (let start = 0; start < gone.length; start += 30) {
    const found = await documents.where('sharedWith', 'array-contains-any', gone.slice(start, start + 30)).get();
    for (const document of found.docs) {
      if (seen.has(document.id)) continue;
      seen.add(document.id);
      const drop = readersToDrop(gone, document.get('ownerId'));
      const shared = document.get('sharedWith');
      if (!Array.isArray(shared) || !drop.some((id) => shared.includes(id))) continue;
      await document.ref.update({ sharedWith: FieldValue.arrayRemove(...drop) });
      count++;
    }
  }
  return count;
}
