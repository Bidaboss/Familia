// Entraide est retiré (récit 129 bis) : ses données partent, une seule fois. L'admin a donné son accord
// le 30/11 à 21 h 57 (« Idem pour entraide, tu peux tout supprimer »), sans sauvegarde ni liste.
// La purge passe par arrivalReminder, jamais par l'appli. Un repère dans config la rend idempotente.
// Restent les sondages « coup de main » (le nouveau système), les souvenirs déjà gagnés et les feuilles
// de l'arbre : l'arbre ne rétrécit jamais.
import { FieldValue, Firestore } from 'firebase-admin/firestore';
import { deleteGazetteThreadsFrom } from './gazetteThreads';

export const ENTRAIDE_PURGE_MARKER = 'config/entraidePurged';

/** Things first, then their loans: a loan whose thing is gone tells nobody (onLendLoanWritten). */
const COLLECTIONS = ['helpRequests', 'goodDeals', 'lendItems', 'lendLoans'] as const;
const THREADS = ['help:', 'deal:'] as const;
const FOLDERS = ['helpRequests/', 'goodDeals/', 'lendItems/'] as const;

export type EntraidePurge = Record<(typeof COLLECTIONS)[number], number> & { threads: number; files: number };

/**
 * Once: the coups de main of Entraide, the bons plans, the things to lend and their loans, with
 * every subcollection; the J'aime and comments of their cards in la gazette; their photos in Storage.
 * Returns null when already done.
 */
export async function purgeEntraideOnce(
  db: Firestore,
  removePrefix: (prefix: string) => Promise<number>,
  now: Date,
): Promise<EntraidePurge | null> {
  const marker = db.doc(ENTRAIDE_PURGE_MARKER);
  if ((await marker.get()).exists) return null;
  const counts = {} as Record<(typeof COLLECTIONS)[number], number>;
  for (const name of COLLECTIONS) {
    const docs = await db.collection(name).select().get();
    for (const d of docs.docs) await db.recursiveDelete(d.ref);
    counts[name] = docs.size;
  }
  let threads = 0;
  for (const prefix of THREADS) threads += await deleteGazetteThreadsFrom(db, prefix);
  let files = 0;
  for (const folder of FOLDERS) files += await removePrefix(folder);
  const done: EntraidePurge = { ...counts, threads, files };
  await marker.set({ ...done, at: FieldValue.serverTimestamp(), ranAt: now });
  return done;
}
