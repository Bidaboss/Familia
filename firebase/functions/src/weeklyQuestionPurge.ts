// La question de la semaine est retirée (l'admin, 30/11) : ses données partent, une seule fois.
// L'admin a donné son accord le 30/11 à 21 h 56 et 21 h 57, sans sauvegarde ni liste : « rien n'a été utilisé ».
// La purge passe par arrivalReminder, jamais par l'appli. Un repère dans config la rend idempotente.
// Restent les souvenirs déjà gagnés et les feuilles de l'arbre : l'arbre ne rétrécit jamais.
import { FieldValue, Firestore } from 'firebase-admin/firestore';
import { deleteGazetteThreadsFrom } from './gazetteThreads';

export const WEEKLY_PURGE_MARKER = 'config/weeklyQuestionsPurged';

/** What went: questions (with their answers), gazette threads, Storage files, résumés cleared. */
export type WeeklyPurge = { questions: number; threads: number; files: number; digests: number };

/**
 * Once: every weeklyQuestions/{weekId} with its answers, the J'aime and comments of their cards
 * (gazetteThreads/weekly:*), the photos of the answers (Storage weeklyQuestions/), and the question
 * still waiting in a résumé of the day. Returns null when already done.
 */
export async function purgeWeeklyQuestionsOnce(
  db: Firestore,
  removePrefix: (prefix: string) => Promise<number>,
  now: Date,
): Promise<WeeklyPurge | null> {
  const marker = db.doc(WEEKLY_PURGE_MARKER);
  if ((await marker.get()).exists) return null;
  const questions = await db.collection('weeklyQuestions').select().get();
  for (const q of questions.docs) await db.recursiveDelete(q.ref);
  const threads = await deleteGazetteThreadsFrom(db, 'weekly:');
  const files = await removePrefix('weeklyQuestions/');
  const waiting = await db.collection('engagementDigests').where('weekly', '!=', null).get();
  for (const d of waiting.docs) await d.ref.update({ weekly: null });
  const done: WeeklyPurge = { questions: questions.size, threads, files, digests: waiting.size };
  await marker.set({ ...done, at: FieldValue.serverTimestamp(), ranAt: now });
  return done;
}
