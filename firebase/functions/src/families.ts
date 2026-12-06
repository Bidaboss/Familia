// Plusieurs familles (récit 145): the family of today keeps its data at the root of Firestore,
// every other family the same collections under families/{fid}. Until the functions serve the
// other families, each collectionGroup query keeps the documents of the root family only, so a
// reminder, a notification or a clean-up never reaches into another family (non-fuite).
import type { DocumentReference } from 'firebase-admin/firestore';

/** True for a document of the family of today (not under families/{fid}). */
export function inRootFamily(ref: DocumentReference): boolean {
  return !ref.path.startsWith('families/');
}
