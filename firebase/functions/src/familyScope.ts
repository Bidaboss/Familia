// Plusieurs familles (récit 145): the family of today keeps its data at the root of Firestore and
// Storage, every other family the same collections and folders under families/{fid}/. The
// functions are written once, for the root. This file runs the same code for another family:
//
// - each Firestore trigger of index.ts gets a twin on families/{fid}/<same path> (exported with
//   the suffix « Fam »), and each scheduled function also runs once per other family;
// - while a twin runs, getFirestore() and getStorage() of this file read and write under
//   families/{fid}/ (except the collections shared by all: config, consumption, families,
//   familyAccess, as in the app), inRootFamily() keeps the documents of THAT family only, and every
//   notification starts with « Nom de la famille · » and carries familyId (the app opens it).
//
// Nothing changes for the family of today: outside a twin, these are the plain Firebase objects.
import { AsyncLocalStorage } from 'node:async_hooks';
import { getFirestore as adminFirestore, type DocumentReference, type Firestore } from 'firebase-admin/firestore';
import { getMessaging as adminMessaging, type Message, type Messaging } from 'firebase-admin/messaging';
import { getStorage as adminStorage, type Storage } from 'firebase-admin/storage';
import * as fs from 'firebase-functions/v2/firestore';
import { onSchedule as adminOnSchedule, type ScheduleOptions, type ScheduledEvent } from 'firebase-functions/v2/scheduler';

export const ROOT_FAMILY = 'racine';
/** The collections every family shares, at the root (FamilyRoot.GLOBAL in the app). */
export const SHARED = new Set(['config', 'consumption', 'families', 'familyAccess']);

interface Scope { fid: string; name: string }
const current = new AsyncLocalStorage<Scope>();

/** The family being served: null for the family of today. */
export function servedFamily(): Scope | null {
  return current.getStore() ?? null;
}

/** The folder of a path for [fid]: « families/f2/events/e1 », or the path itself when shared. */
export function inFamily(fid: string, path: string): string {
  const clean = path.replace(/^\/+/, '');
  return SHARED.has(clean.split('/')[0]) ? clean : `families/${fid}/${clean}`;
}

/** Runs [block] for the family [fid] (its name read once from families/{fid}). */
export async function asFamily<T>(fid: string, block: () => Promise<T>): Promise<T> {
  const card = await adminFirestore().collection('families').doc(fid).get();
  const name = (card.get('name') as string | undefined)?.trim() || 'Famille';
  return current.run({ fid, name }, block);
}

/**
 * Runs [block] for [fid], whatever family is being served: the family of today (racine) leaves the
 * scope, any other enters it. For what crosses families on purpose (a shared trip, DEV-9).
 */
export async function inFamilyOf<T>(fid: string, block: () => Promise<T>): Promise<T> {
  return fid === ROOT_FAMILY ? current.exit(block) : asFamily(fid, block);
}

/** The other families than today's (families/{fid}, racine excepted). */
export async function otherFamilies(db: Firestore = adminFirestore()): Promise<string[]> {
  const cards = await db.collection('families').get();
  return cards.docs.map((d) => d.id).filter((id) => id !== ROOT_FAMILY);
}

/**
 * True for a document of the family being served: the family of today outside a twin (nothing
 * under families/), THAT family inside one. A collectionGroup query keeps only these.
 */
export function inRootFamily(ref: DocumentReference): boolean {
  const scope = servedFamily();
  return scope ? ref.path.startsWith(`families/${scope.fid}/`) : !ref.path.startsWith('families/');
}

// --- Firestore, Storage and Messaging of the family being served ---------------------------------

const ROOT_DB = Symbol('rootFirestore');

/** A Firestore whose paths fall under families/{fid}/ (the documents and queries it gives are the real ones). */
export function scopedFirestore(db: Firestore, fid: string): Firestore {
  return new Proxy(db, {
    get(target, prop, receiver) {
      if (prop === ROOT_DB) return target;
      if (prop === 'collection') return (path: string) => target.collection(inFamily(fid, path));
      if (prop === 'doc') return (path: string) => target.doc(inFamily(fid, path));
      const value = Reflect.get(target, prop, receiver);
      return typeof value === 'function' ? value.bind(target) : value;
    },
  });
}

/**
 * The Firestore of the root behind [db], whatever family is being served: for what a member's
 * families share on purpose (F10, 21/12: the count of the hour and the night of each phone).
 */
export function rootOf(db: Firestore): Firestore {
  return (db as Firestore & { [ROOT_DB]?: Firestore })[ROOT_DB] ?? db;
}

export function getFirestore(): Firestore {
  const db = adminFirestore();
  const scope = servedFamily();
  return scope ? scopedFirestore(db, scope.fid) : db;
}

type Bucket = ReturnType<Storage['bucket']>;

/** A bucket whose file paths and prefixes fall under families/{fid}/. */
export function scopedBucket(bucket: Bucket, fid: string): Bucket {
  return new Proxy(bucket, {
    get(target, prop, receiver) {
      if (prop === 'file') return (path: string, options?: object) => target.file(inFamily(fid, path), options);
      if (prop === 'deleteFiles' || prop === 'getFiles') {
        return (query: { prefix?: string } = {}, ...rest: unknown[]) =>
          (target[prop] as (q: object, ...r: unknown[]) => unknown).call(target, { ...query, prefix: inFamily(fid, query.prefix ?? '') }, ...rest);
      }
      const value = Reflect.get(target, prop, receiver);
      return typeof value === 'function' ? value.bind(target) : value;
    },
  });
}

export function getStorage(): { bucket: () => Bucket } {
  const scope = servedFamily();
  return { bucket: () => (scope ? scopedBucket(adminStorage().bucket(), scope.fid) : adminStorage().bucket()) };
}

/** « Famille 2 · Repas dimanche », and familyId for the app; the family of today unchanged. */
export function familyMessage<M extends Message>(message: M, scope: Scope | null = servedFamily()): M {
  if (!scope) return message;
  const m = message as M & { notification?: { title?: string }; data?: Record<string, string> };
  return {
    ...m,
    ...(m.notification ? { notification: { ...m.notification, title: `${scope.name} · ${m.notification.title ?? ''}` } } : {}),
    // A notice with buttons (AUDIT-2) carries its title in `data`: it is marked the same way.
    data: { ...(m.data ?? {}), ...(!m.notification && m.data?.title !== undefined ? { title: `${scope.name} · ${m.data.title}` } : {}), familyId: scope.fid },
  };
}

export function getMessaging(): Pick<Messaging, 'send'> {
  return { send: (message: Message, dryRun?: boolean) => adminMessaging().send(familyMessage(message), dryRun) };
}

// --- Triggers and their twins --------------------------------------------------------------------

type Kind = 'onDocumentCreated' | 'onDocumentUpdated' | 'onDocumentDeleted' | 'onDocumentWritten'
  | 'onDocumentCreatedWithAuthContext' | 'onDocumentUpdatedWithAuthContext' | 'onDocumentDeletedWithAuthContext' | 'onDocumentWrittenWithAuthContext';

interface Registration { kind: Kind; document: string; options: object; handler: (event: never) => unknown }
const registered = new Map<unknown, Registration>();

function wrap(kind: Kind) {
  return (documentOrOptions: string | (object & { document: string }), handler: (event: never) => unknown) => {
    const factory = fs[kind] as unknown as (o: unknown, h: unknown) => unknown;
    const fn = factory(documentOrOptions, handler);
    const options = typeof documentOrOptions === 'string' ? {} : documentOrOptions;
    const document = typeof documentOrOptions === 'string' ? documentOrOptions : documentOrOptions.document;
    registered.set(fn, { kind, document, options, handler });
    return fn;
  };
}

// The same signatures as firebase-functions/v2/firestore, for index.ts.
export const onDocumentCreated = wrap('onDocumentCreated') as typeof fs.onDocumentCreated;
export const onDocumentUpdated = wrap('onDocumentUpdated') as typeof fs.onDocumentUpdated;
export const onDocumentDeleted = wrap('onDocumentDeleted') as typeof fs.onDocumentDeleted;
export const onDocumentWritten = wrap('onDocumentWritten') as typeof fs.onDocumentWritten;
export const onDocumentCreatedWithAuthContext = wrap('onDocumentCreatedWithAuthContext') as typeof fs.onDocumentCreatedWithAuthContext;
export const onDocumentUpdatedWithAuthContext = wrap('onDocumentUpdatedWithAuthContext') as typeof fs.onDocumentUpdatedWithAuthContext;
export const onDocumentDeletedWithAuthContext = wrap('onDocumentDeletedWithAuthContext') as typeof fs.onDocumentDeletedWithAuthContext;
export const onDocumentWrittenWithAuthContext = wrap('onDocumentWrittenWithAuthContext') as typeof fs.onDocumentWrittenWithAuthContext;

/** A scheduled function runs for the family of today, then once for each other family. */
export function onSchedule(options: ScheduleOptions, handler: (event: ScheduledEvent) => Promise<void>) {
  return adminOnSchedule(options, async (event) => {
    // An error of one family never keeps the others from their run.
    try {
      await handler(event);
    } catch (e) {
      console.error('Famille d\'aujourd\'hui :', e);
    }
    for (const fid of await otherFamilies()) {
      try {
        await asFamily(fid, () => handler(event));
      } catch (e) {
        console.error(`Famille ${fid} :`, e);
      }
    }
  });
}

/** The twin of a trigger: the same code on families/{fid}/<path>, run for that family. */
export function twinOf(fn: unknown): unknown | null {
  const r = registered.get(fn);
  // A document shared by every family (config/…) has no copy under families/{fid}: no twin.
  if (!r || SHARED.has(r.document.split('/')[0])) return null;
  const document = `families/{fid}/${r.document}`;
  const handler = (event: { params: { fid: string } }) => asFamily(event.params.fid, async () => r.handler(event as never));
  const factory = fs[r.kind] as unknown as (o: unknown, h: unknown) => unknown;
  return factory({ ...r.options, document }, handler);
}

/** Adds to [exports] the twin of each trigger, named « <name>Fam ». */
export function exportTwins(exports: Record<string, unknown>): void {
  for (const [name, fn] of Object.entries(exports)) {
    const twin = twinOf(fn);
    if (twin) exports[`${name}Fam`] = twin;
  }
}
