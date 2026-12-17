// Plusieurs familles (DEV-9): a trip of one family followed from another family. Its followers
// there (guests, by account) read the trip, its steps and its photos, and comment and react in the
// one thread of its photos and stories, signed « guest:{uid} »; nothing else of the family.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { Timestamp, collection, collectionGroup, deleteDoc, deleteField, doc, getDoc, getDocs, query, serverTimestamp, setDoc, updateDoc, where, writeBatch } from 'firebase/firestore';
import { ADMIN, ADULT, OTHER_ADULT, adultDoc, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

const F2 = 'families/f2';
const ONLY_F2 = { memberId: 'adult9', email: 'adult9@example.com', uid: 'uid-adult9' };
const GUESTS = { guestUids: [ONLY_F2.uid] };
// The names and families of an earlier version, on the trip itself (before audit F1).
const OLD_GUESTS = { ...GUESTS, guestNames: { [ONLY_F2.uid]: 'Neuf' }, guestFamilies: { [ONLY_F2.uid]: 'f2' } };

function trip(creator, overrides = {}) {
  return {
    title: 'Corse', startDate: '2027-07-10', endDate: '2027-07-20',
    participantIds: [creator.memberId], readerIds: [...new Set([creator.memberId, 'admin1'])],
    creatorId: creator.memberId, creatorName: creator.memberId,
    createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...overrides,
  };
}

const comment = (authorId, authorName, overrides = {}) => ({ text: 'Super !', authorId, authorName, createdAt: serverTimestamp(), ...overrides });

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'families/f2'), { name: 'Famille 2', colorIndex: 5 });
    await setDoc(doc(db, `${F2}/households/h9`), { name: 'Foyer 9' });
    for (const m of [OTHER_ADULT, ONLY_F2]) {
      await setDoc(doc(db, `${F2}/memberEmails/${m.email}`), { memberId: m.memberId });
      await setDoc(doc(db, `${F2}/members/${m.memberId}`), adultDoc(m, { householdId: 'h9' }));
      await setDoc(doc(db, `familyAccess/${m.email}`), { families: ['f2'] });
    }
    const stored = { createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0) };
    await setDoc(doc(db, 'trips/t1'), { ...trip(OTHER_ADULT), ...OLD_GUESTS, ...stored });
    await setDoc(doc(db, 'trips/t2'), { ...trip(OTHER_ADULT), ...stored });
    await setDoc(doc(db, 'trips/t1/steps/s1'), { type: 'flight', place: 'Ajaccio', departDate: '2027-07-10', updatedAt: Timestamp.fromMillis(0) });
    await setDoc(doc(db, 'trips/t2/steps/s1'), { type: 'flight', place: 'Bastia', departDate: '2027-07-10', updatedAt: Timestamp.fromMillis(0) });
    await setDoc(doc(db, 'albumPhotos/p1'), { albumKey: 'trips:t1', visibility: 'trip', readerIds: ['adult2'], guestUids: [ONLY_F2.uid] });
    await setDoc(doc(db, 'albumPhotos/p2'), { albumKey: 'trips:t2', visibility: 'trip', readerIds: ['adult2'] });
    await setDoc(doc(db, 'gazetteThreads/album:trips:t1:2027-07-11/comments/c1'), comment('adult2', 'adult2', { createdAt: Timestamp.fromMillis(0) }));
  });
});

describe('a follower of another family (guest)', () => {
  test('reads the trip, its steps and its photos, and nothing of a trip they do not follow', async () => {
    const db = as(env, ONLY_F2);
    await assertSucceeds(getDoc(doc(db, 'trips/t1')));
    await assertSucceeds(getDoc(doc(db, 'trips/t1/steps/s1')));
    await assertSucceeds(getDoc(doc(db, 'albumPhotos/p1')));
    await assertFails(getDoc(doc(db, 'trips/t2')));
    await assertFails(getDoc(doc(db, 'trips/t2/steps/s1')));
    await assertFails(getDoc(doc(db, 'albumPhotos/p2')));
  });

  test('finds the trips they follow in every family with one query, and only those', async () => {
    const db = as(env, ONLY_F2);
    const found = await assertSucceeds(getDocs(query(collectionGroup(db, 'trips'), where('guestUids', 'array-contains', ONLY_F2.uid))));
    if (found.docs.map((d) => d.ref.path).join() !== 'trips/t1') throw new Error(found.docs.map((d) => d.ref.path).join());
    await assertFails(getDocs(collectionGroup(db, 'trips')));
  });

  test('reads nothing else of the family: members, events, the gazette', async () => {
    const db = as(env, ONLY_F2);
    // Stories stay with each family (audit M2): neither the story nor its thread.
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'trips/t1/stories/2027-07-11'), { authorId: 'adult2' });
      await setDoc(doc(ctx.firestore(), 'gazetteThreads/story:t1:2027-07-11/comments/c1'), comment('adult2', 'adult2', { createdAt: Timestamp.fromMillis(0) }));
    });
    await assertFails(getDoc(doc(db, 'trips/t1/stories/2027-07-11')));
    await assertFails(getDoc(doc(db, 'gazetteThreads/story:t1:2027-07-11/comments/c1')));
    await assertFails(setDoc(doc(db, 'gazetteThreads/story:t1:2027-07-11/comments/c9'), comment(`guest:${ONLY_F2.uid}`, 'Neuf')));
    await assertFails(getDoc(doc(db, `members/${ADULT.memberId}`)));
    await assertFails(getDoc(doc(db, 'events/e1')));
    await assertFails(getDoc(doc(db, 'gazetteThreads/event:e1/comments/c1')));
  });

  test('comments in the one thread of the trip, signed as a guest with the name the trip gives', async () => {
    const db = as(env, ONLY_F2);
    const guest = `guest:${ONLY_F2.uid}`;
    await assertSucceeds(getDoc(doc(db, 'gazetteThreads/album:trips:t1:2027-07-11/comments/c1')));
    await assertSucceeds(setDoc(doc(db, 'gazetteThreads/album:trips:t1:2027-07-11/comments/c2'), comment(guest, 'Neuf')));
    await assertSucceeds(setDoc(doc(db, 'gazetteThreads/photo:trips:t1:p1/comments/c3'), comment(guest, 'Neuf')));
    await assertFails(setDoc(doc(db, 'gazetteThreads/album:trips:t1:2027-07-11/comments/c4'), comment(guest, 'x'.repeat(41))));
    await assertFails(setDoc(doc(db, 'gazetteThreads/album:trips:t1:2027-07-11/comments/c5'), comment('adult9', 'Neuf')));
    await assertFails(setDoc(doc(db, 'gazetteThreads/album:trips:t2:2027-07-11/comments/c6'), comment(guest, 'Neuf')));
    await assertFails(setDoc(doc(db, 'gazetteThreads/event:e1/comments/c7'), comment(guest, 'Neuf')));
    // Their own comment only.
    await assertSucceeds(updateDoc(doc(db, 'gazetteThreads/album:trips:t1:2027-07-11/comments/c2'), { text: 'Génial', editedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(db, 'gazetteThreads/album:trips:t1:2027-07-11/comments/c1'), { text: 'Génial', editedAt: serverTimestamp() }));
    await assertFails(deleteDoc(doc(db, 'gazetteThreads/album:trips:t1:2027-07-11/comments/c1')));
    await assertSucceeds(deleteDoc(doc(db, 'gazetteThreads/album:trips:t1:2027-07-11/comments/c2')));
    // And a member of the trip's family reads the guest's comment in the same thread.
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), 'gazetteThreads/photo:trips:t1:p1/comments/c3')));
  });

  test('reacts in that thread under their guest key only', async () => {
    const db = as(env, ONLY_F2);
    const guest = `guest:${ONLY_F2.uid}`;
    await assertSucceeds(setDoc(doc(db, 'gazetteThreads/album:trips:t1:2027-07-11'), { reactions: { [guest]: '❤️' } }));
    await assertFails(updateDoc(doc(db, 'gazetteThreads/album:trips:t1:2027-07-11'), { reactions: { [guest]: '❤️', adult2: '😂' } }));
    await assertFails(setDoc(doc(db, 'gazetteThreads/album:trips:t2:2027-07-11'), { reactions: { [guest]: '❤️' } }));
  });
});

describe('choosing followers of another family', () => {
  test('only someone who is in several families (or the admin principal) names guests', async () => {
    await assertSucceeds(setDoc(doc(as(env, OTHER_ADULT), 'trips/t3'), trip(OTHER_ADULT, GUESTS)));
    await assertSucceeds(setDoc(doc(as(env, ADMIN), 'trips/t4'), trip(ADMIN, GUESTS)));
    await assertFails(setDoc(doc(as(env, ADULT), 'trips/t5'), trip(ADULT, GUESTS)));
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'trips/t6'), trip(ADULT)));
  });

  test('its creator in one family only still edits a shared trip, but never its guests', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'trips/t7'), { ...trip(ADULT), ...OLD_GUESTS, createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0) });
    });
    const db = as(env, ADULT);
    await assertSucceeds(updateDoc(doc(db, 'trips/t7'), { title: 'Sardaigne', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(db, 'trips/t7'), { guestUids: [ONLY_F2.uid, 'uid-x'], updatedAt: serverTimestamp() }));
  });

  test('audit F1: the old guestNames and guestFamilies of a trip are never written, only removed', async () => {
    const db = as(env, OTHER_ADULT);
    await assertFails(setDoc(doc(db, 'trips/t12'), trip(OTHER_ADULT, OLD_GUESTS)));
    await assertFails(setDoc(doc(db, 'trips/t12'), trip(OTHER_ADULT, { ...GUESTS, guestNames: {} })));
    await assertSucceeds(setDoc(doc(db, 'trips/t12'), trip(OTHER_ADULT, GUESTS)));
    await assertFails(updateDoc(doc(db, 'trips/t12'), { guestFamilies: { [ONLY_F2.uid]: 'f2' }, updatedAt: serverTimestamp() }));
    // t1 still carries them: changed, refused; the trip edited without them, or they go.
    await assertFails(updateDoc(doc(db, 'trips/t1'), { guestNames: { [ONLY_F2.uid]: 'Autre' }, updatedAt: serverTimestamp() }));
    await assertSucceeds(updateDoc(doc(db, 'trips/t1'), { title: 'Sardaigne', updatedAt: serverTimestamp() }));
    await assertSucceeds(updateDoc(doc(db, 'trips/t1'), { guestNames: deleteField(), guestFamilies: deleteField(), updatedAt: serverTimestamp() }));
  });

  test('audit F1: the names and families of the guests, for those who manage the trip only', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      await setDoc(doc(db, 'trips/t10'), { ...trip(OTHER_ADULT, { readerIds: ['adult2', 'adult1', 'admin1'] }), guestUids: [ONLY_F2.uid], createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0) });
      await setDoc(doc(db, `trips/t10/guests/${ONLY_F2.uid}`), { name: 'Neuf', familyId: 'f2' });
    });
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'trips/t10')));
    await assertFails(getDoc(doc(as(env, ADULT), `trips/t10/guests/${ONLY_F2.uid}`)));
    await assertFails(getDoc(doc(as(env, ONLY_F2), `trips/t10/guests/${ONLY_F2.uid}`)));
    await assertFails(setDoc(doc(as(env, ADULT), `trips/t10/guests/${ONLY_F2.uid}`), { name: 'Autre', familyId: 'f2' }));
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), `trips/t10/guests/${ONLY_F2.uid}`)));
    // The trip and its guests in one batch, as the app saves them.
    const db = as(env, OTHER_ADULT);
    const batch = writeBatch(db);
    batch.set(doc(db, 'trips/t11'), trip(OTHER_ADULT, { guestUids: [ONLY_F2.uid] }));
    batch.set(doc(db, `trips/t11/guests/${ONLY_F2.uid}`), { name: 'Neuf', familyId: 'f2' });
    await assertSucceeds(batch.commit());
    await assertFails(setDoc(doc(db, `trips/t11/guests/${ONLY_F2.uid}`), { name: 'Neuf', familyId: 'f2', extra: 1 }));
  });

  test('a guest of one trip never edits it', async () => {
    await assertFails(updateDoc(doc(as(env, ONLY_F2), 'trips/t1'), { title: 'Sardaigne', updatedAt: serverTimestamp() }));
    await assertFails(setDoc(doc(as(env, ONLY_F2), 'trips/t1/steps/s2'), { type: 'flight', place: 'Ajaccio', departDate: '2027-07-10', updatedAt: serverTimestamp() }));
  });
});

describe('« Voir comme » a member who follows a trip of another family (retour d\'essai du 17/12)', () => {
  test('the admin principal, also in that family, finds its trips shared with the member, family by family', async () => {
    const LOOKED_AT = 'uid-adult2';
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      await setDoc(doc(db, `${F2}/memberEmails/${ADMIN.email}`), { memberId: ADMIN.memberId });
      await setDoc(doc(db, `${F2}/members/${ADMIN.memberId}`), adultDoc(ADMIN, { householdId: 'h9' }));
      const stored = { createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0) };
      await setDoc(doc(db, `${F2}/trips/t9`), { ...trip(ONLY_F2, { readerIds: [ONLY_F2.memberId] }), guestUids: [LOOKED_AT], ...stored });
    });
    const found = await assertSucceeds(getDocs(query(collection(as(env, ADMIN), `${F2}/trips`), where('guestUids', 'array-contains', LOOKED_AT))));
    if (found.docs.map((d) => d.id).join() !== 't9') throw new Error(found.docs.map((d) => d.id).join());
    // Someone else of the family, not the admin principal, cannot.
    await assertFails(getDocs(query(collection(as(env, ONLY_F2), `${F2}/trips`), where('guestUids', 'array-contains', LOOKED_AT))));
  });
});
