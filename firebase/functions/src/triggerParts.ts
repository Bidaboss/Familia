// AUDIT-15 (11/12/2026): Google builds and updates each function on its own, so two triggers on the
// same path and type cost two functions (four with their twins « …Fam »). index.ts declares one
// trigger per path and type, which runs each part of the work through runParts.
import type { Change, DocumentSnapshot, FirestoreAuthEvent, FirestoreEvent, QueryDocumentSnapshot } from 'firebase-functions/v2/firestore';

export type Written<P> = FirestoreEvent<Change<DocumentSnapshot> | undefined, P>;
export type Deleted<P> = FirestoreEvent<QueryDocumentSnapshot | undefined, P>;
export type Updated<P> = FirestoreEvent<Change<QueryDocumentSnapshot> | undefined, P>;
export type DeletedAuth<P> = FirestoreAuthEvent<QueryDocumentSnapshot | undefined, P>;
export type UpdatedAuth<P> = FirestoreAuthEvent<Change<QueryDocumentSnapshot> | undefined, P>;

/**
 * Runs every part with [event] at the same time, as the separate functions did. A part that fails
 * never stops the others: each failure is logged with the name of its part, then the first one is
 * raised so that the run shows as failed in the logs.
 */
export async function runParts<E>(event: E, parts: Record<string, (event: E) => Promise<unknown>>): Promise<void> {
  const names = Object.keys(parts);
  const results = await Promise.allSettled(names.map(async (name) => parts[name](event)));
  let first: PromiseRejectedResult | undefined;
  results.forEach((r, i) => {
    if (r.status !== 'rejected') return;
    console.error(names[i], r.reason);
    first ??= r;
  });
  if (first) throw first.reason;
}

type Parts<E> = Record<string, (event: E) => Promise<unknown>>;

/**
 * AUDIT-1 (21/12/2026): one « written » trigger per path instead of a « written », a « deleted »
 * and an « updated » on the same document (each one a function, twice with its twin). [written]
 * parts get every write, [updated] parts a change of a document that stays, and [deleted] parts
 * the document as it was before its deletion, as the separate functions did. All the parts that
 * apply run through runParts.
 */
export async function runWritten<P>(event: Written<P>, parts: { written?: Parts<Written<P>>; updated?: Parts<Updated<P>>; deleted?: Parts<Deleted<P>> }): Promise<void> {
  const existed = event.data?.before.exists === true;
  const exists = event.data?.after.exists === true;
  const all: Parts<null> = {};
  for (const [name, part] of Object.entries(parts.written ?? {})) all[name] = () => part(event);
  if (existed && exists) {
    const updated = event as Updated<P>;
    for (const [name, part] of Object.entries(parts.updated ?? {})) all[name] = () => part(updated);
  }
  if (existed && !exists) {
    const deleted: Deleted<P> = { ...event, data: event.data?.before as QueryDocumentSnapshot };
    for (const [name, part] of Object.entries(parts.deleted ?? {})) all[name] = () => part(deleted);
  }
  await runParts(null, all);
}
