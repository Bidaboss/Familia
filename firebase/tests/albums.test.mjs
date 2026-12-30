// Albums v2 (récit 130): the index albumPhotos and the albums, written by the server; a phone
// reads them and moves a photo. Fictional family: admin1 (admin principal), admin2 (chef de
// famille of h1), adult1 and adult2 in h1, adult3 in h2, kid1 a child of adult2 in h1.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, deleteField, doc, getDoc, getDocs, query, serverTimestamp, setDoc, Timestamp, updateDoc, where } from 'firebase/firestore';
import { ADMIN, ADULT, NEIGHBOUR, OTHER_ADULT, SECOND_ADMIN, adultDoc, as, createEnv, seed } from './helpers.mjs';

const KID = { memberId: 'kid1', email: 'kid1@example.com', uid: 'uid-kid1' };

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

const T0 = Timestamp.fromMillis(Date.UTC(2026, 10, 20, 9));

/** A line of the index, as the server writes it. */
function line(albumKey, authorId, overrides = {}) {
  return {
    albumKey, originKey: albumKey, source: 'post', sourcePath: 'gazettePosts/p1',
    path: `gazettePosts/${authorId}/p1/a.jpg`, thumbPath: `gazettePosts/${authorId}/p1/a-thumb.jpg`,
    authorId, authorName: authorId, shotAt: T0, createdAt: T0, threadId: 'post:p1',
    visibility: 'family', movable: true, ...overrides,
  };
}

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `memberEmails/${KID.email}`), { memberId: KID.memberId });
    await setDoc(doc(db, `members/${KID.memberId}`), adultDoc(KID, { profile: 'childWithApp', parentIds: ['adult2'] }));
    await setDoc(doc(db, 'events/e1'), { title: 'Repas', date: '2026-11-21', authorId: 'adult1' });
    await setDoc(doc(db, 'events/help1'), { title: 'Déménagement', date: '2026-11-22', authorId: 'adult3', targetType: 'members', memberIds: ['adult3', 'adult2'] });
    await setDoc(doc(db, 'albumPhotos/post~p1~a'), line('moments:2026-11', 'adult2'));
    await setDoc(doc(db, 'albumPhotos/post~p2~a'), line('moments:2026-11', 'kid1'));
    await setDoc(doc(db, 'albumPhotos/trip~t1~adult3_1'), line('trips:t1', 'adult3', {
      source: 'trip', visibility: 'trip', readerIds: ['adult3', 'adult1'], movable: false,
    }));
    await setDoc(doc(db, 'albums/moments:2026-11'), { kind: 'moments', photoCount: 2, visibility: 'family', movable: true, month: '2026-11' });
    await setDoc(doc(db, 'albums/trips:t1'), { kind: 'trips', photoCount: 1, visibility: 'trip', readerIds: ['adult3', 'adult1'], movable: false, month: '2026-11' });
    await setDoc(doc(db, 'albums/custom:a1'), { kind: 'custom', photoCount: 0, visibility: 'family', movable: true, month: '2026-11' });
  });
});

const move = (to, by) => ({ albumKey: to, movedBy: by.memberId, movedAt: serverTimestamp() });

describe('reading the albums (récit 130)', () => {
  test('a photo the whole family sees, and the albums of the family, are read by every member', async () => {
    await assertSucceeds(getDoc(doc(as(env, NEIGHBOUR), 'albumPhotos/post~p1~a')));
    await assertSucceeds(getDoc(doc(as(env, KID), 'albums/moments:2026-11')));
    await assertSucceeds(getDocs(query(collection(as(env, NEIGHBOUR), 'albumPhotos'),
      where('albumKey', '==', 'moments:2026-11'), where('visibility', '==', 'family'))));
  });

  test('the photos and the album of a trip only by those who follow it', async () => {
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'albumPhotos/trip~t1~adult3_1')));
    await assertFails(getDoc(doc(as(env, OTHER_ADULT), 'albumPhotos/trip~t1~adult3_1')));
    await assertFails(getDoc(doc(as(env, OTHER_ADULT), 'albums/trips:t1')));
    await assertSucceeds(getDocs(query(collection(as(env, ADULT), 'albumPhotos'),
      where('albumKey', '==', 'trips:t1'), where('visibility', '==', 'trip'), where('readerIds', 'array-contains', 'adult1'))));
    await assertFails(getDocs(query(collection(as(env, OTHER_ADULT), 'albumPhotos'), where('albumKey', '==', 'trips:t1'))));
  });

  test('only the server writes them', async () => {
    await assertFails(setDoc(doc(as(env, ADMIN), 'albumPhotos/post~p9~a'), line('moments:2026-11', 'admin1')));
    await assertFails(setDoc(doc(as(env, ADMIN), 'albums/moments:2026-12'), { kind: 'moments', photoCount: 0, visibility: 'family' }));
  });
});

describe('moving a photo (récit 130, DEV-ALBUMS-2)', () => {
  test('its author moves it into an event, Moments of another month or an album that takes photos', async () => {
    const db = as(env, OTHER_ADULT);
    await assertSucceeds(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('events:e1', OTHER_ADULT)));
    await assertSucceeds(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('moments:2026-10', OTHER_ADULT)));
    await assertSucceeds(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('custom:a1', OTHER_ADULT)));
  });

  test('the responsible adults of a child move its photo, and the admin principal any photo', async () => {
    await assertSucceeds(updateDoc(doc(as(env, OTHER_ADULT), 'albumPhotos/post~p2~a'), move('events:e1', OTHER_ADULT)));
    await assertSucceeds(updateDoc(doc(as(env, SECOND_ADMIN), 'albumPhotos/post~p2~a'), move('moments:2026-10', SECOND_ADMIN)));
    await assertSucceeds(updateDoc(doc(as(env, ADMIN), 'albumPhotos/post~p1~a'), move('events:e1', ADMIN)));
  });

  test('never the photo of another adult, not even for a chef de famille or a child', async () => {
    await assertFails(updateDoc(doc(as(env, ADULT), 'albumPhotos/post~p1~a'), move('events:e1', ADULT)));
    await assertFails(updateDoc(doc(as(env, SECOND_ADMIN), 'albumPhotos/post~p1~a'), move('events:e1', SECOND_ADMIN)));
    await assertFails(updateDoc(doc(as(env, KID), 'albumPhotos/post~p1~a'), move('events:e1', KID)));
    await assertFails(updateDoc(doc(as(env, NEIGHBOUR), 'albumPhotos/post~p2~a'), move('events:e1', NEIGHBOUR)));
  });

  test('never into or out of a trip the whole family does not follow, nor towards an album that does not exist', async () => {
    await assertFails(updateDoc(doc(as(env, NEIGHBOUR), 'albumPhotos/trip~t1~adult3_1'), move('moments:2026-11', NEIGHBOUR)));
    const db = as(env, OTHER_ADULT);
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('trips:t1', OTHER_ADULT)));
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('events:nope', OTHER_ADULT)));
    // A coup de main (récit 129 bis): its album stays with those named.
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('events:help1', OTHER_ADULT)));
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('custom:nope', OTHER_ADULT)));
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('moments:2026-13', OTHER_ADULT)));
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('other:x', OTHER_ADULT)));
  });

  test('the album of the « Qui est-ce ? » takes back one of them, never another photo', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'albumPhotos/whoisit~w1~photo'), line('whoisit:all', 'adult2', { source: 'whoisit', sourcePath: 'whoIsIt/w1' }));
    });
    const db = as(env, OTHER_ADULT);
    await assertSucceeds(updateDoc(doc(db, 'albumPhotos/whoisit~w1~photo'), move('custom:a1', OTHER_ADULT)));
    await assertFails(updateDoc(doc(db, 'albumPhotos/whoisit~w1~photo'), move('whoisit:w1', OTHER_ADULT)));
    await assertFails(updateDoc(doc(as(env, ADULT), 'albumPhotos/whoisit~w1~photo'), move('whoisit:all', ADULT)));
    await assertSucceeds(updateDoc(doc(db, 'albumPhotos/whoisit~w1~photo'), move('whoisit:all', OTHER_ADULT)));
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('whoisit:all', OTHER_ADULT)));
  });

  test('only the album changes, signed by who moves it, at the time of the server', async () => {
    const db = as(env, OTHER_ADULT);
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), { ...move('events:e1', OTHER_ADULT), visibility: 'trip' }));
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), { ...move('events:e1', OTHER_ADULT), authorId: 'adult1' }));
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('events:e1', ADULT)));
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), { albumKey: 'events:e1', movedBy: 'adult2', movedAt: Timestamp.fromMillis(0) }));
    await assertFails(updateDoc(doc(db, 'albumPhotos/post~p1~a'), move('moments:2026-11', OTHER_ADULT)));
  });
});

describe('J\'aime of one photo of an album (récit 130)', () => {
  test('a photo of an event: every member; a photo of a trip: those who follow it', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'trips/t1'), { title: 'Corse', readerIds: ['adult3', 'adult1'], participantIds: ['adult3'], creatorId: 'adult3' });
    });
    await assertSucceeds(setDoc(doc(as(env, NEIGHBOUR), 'gazetteThreads/photo:events:e1:adult1_1'), { reactions: { adult3: '💛' } }));
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'gazetteThreads/photo:trips:t1:adult3_1'), { reactions: { adult1: '💛' } }));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'gazetteThreads/photo:trips:t1:adult3_2'), { reactions: { adult2: '💛' } }));
    await assertFails(setDoc(doc(as(env, ADULT), 'gazetteThreads/photo:events:e1'), { reactions: { adult1: '💛' } }));
  });

  test('a photo of a coup de main: those named and the admin principal, never the others', async () => {
    await assertSucceeds(setDoc(doc(as(env, NEIGHBOUR), 'gazetteThreads/photo:events:help1:adult3_1'), { reactions: { adult3: '💛' } }));
    await assertSucceeds(setDoc(doc(as(env, ADMIN), 'gazetteThreads/photo:events:help1:adult3_2'), { reactions: { admin1: '💛' } }));
    await assertFails(setDoc(doc(as(env, ADULT), 'gazetteThreads/photo:events:help1:adult3_3'), { reactions: { adult1: '💛' } }));
    await assertFails(setDoc(doc(as(env, ADULT), 'gazetteThreads/photo:events:nope:adult3_1'), { reactions: { adult1: '💛' } }));
  });
});

describe('removing a photo of Moments (Q4)', () => {
  test('who may remove it takes its line out, only for a photo of a publication', async () => {
    await assertFails(deleteDoc(doc(as(env, ADULT), 'albumPhotos/post~p1~a')));
    await assertSucceeds(deleteDoc(doc(as(env, OTHER_ADULT), 'albumPhotos/post~p1~a')));
    // The photo of a child: its responsible adult.
    await assertSucceeds(deleteDoc(doc(as(env, OTHER_ADULT), 'albumPhotos/post~p2~a')));
    // A photo of a trip goes with its own record, never by its line.
    await assertFails(deleteDoc(doc(as(env, NEIGHBOUR), 'albumPhotos/trip~t1~adult3_1')));
  });
});

describe('« ＋ Nouvel album » (Q3)', () => {
  const album = (by, overrides = {}) => ({
    kind: 'custom', refId: 'a2', title: 'Pique-nique', date: '2026-11-30', month: '2026-11', photoCount: 0,
    visibility: 'family', movable: true, creatorId: by.memberId, createdAt: serverTimestamp(), ...overrides,
  });

  test('any member makes one for the whole family, signed, empty', async () => {
    await assertSucceeds(setDoc(doc(as(env, KID), 'albums/custom:a2'), album(KID)));
    await assertFails(setDoc(doc(as(env, ADULT), 'albums/custom:a3'), album(ADULT)));
    await assertFails(setDoc(doc(as(env, ADULT), 'albums/custom:a2'), album(OTHER_ADULT)));
    await assertFails(setDoc(doc(as(env, ADULT), 'albums/custom:a2'), album(ADULT, { photoCount: 3 })));
    await assertFails(setDoc(doc(as(env, ADULT), 'albums/custom:a2'), album(ADULT, { visibility: 'trip' })));
    await assertFails(setDoc(doc(as(env, ADULT), 'albums/custom:a2'), album(ADULT, { title: ' ' })));
    await assertFails(setDoc(doc(as(env, ADULT), 'albums/custom:a2'), album(ADULT, { month: '2026-10' })));
    await assertFails(setDoc(doc(as(env, ADULT), 'albums/events:e1'), album(ADULT, { refId: 'e1' })));
  });

  test('its creator renames it, its creator or the admin principal removes it', async () => {
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'albums/custom:a2'), album(ADULT)));
    await assertSucceeds(updateDoc(doc(as(env, ADULT), 'albums/custom:a2'), { title: 'Pique-nique au lac' }));
    await assertFails(updateDoc(doc(as(env, ADULT), 'albums/custom:a2'), { photoCount: 5 }));
    await assertFails(updateDoc(doc(as(env, OTHER_ADULT), 'albums/custom:a2'), { title: 'Autre' }));
    await assertFails(deleteDoc(doc(as(env, OTHER_ADULT), 'albums/custom:a2')));
    await assertSucceeds(deleteDoc(doc(as(env, ADMIN), 'albums/custom:a2')));
    // Never an album the server makes.
    await assertFails(deleteDoc(doc(as(env, ADMIN), 'albums/moments:2026-11')));
  });
});

describe('« Changer la couverture » (récit 136)', () => {
  test('an adult who sees the album picks one of its photos, or goes back to the automatic cover', async () => {
    const album = (who) => doc(as(env, who), 'albums/moments:2026-11');
    await assertSucceeds(updateDoc(album(ADULT), { coverPhotoKey: 'post~p2~a' }));
    await assertSucceeds(updateDoc(album(OTHER_ADULT), { coverPhotoKey: 'post~p1~a' }));
    await assertSucceeds(updateDoc(album(NEIGHBOUR), { coverPhotoKey: deleteField() }));
  });

  test('never a photo of another album, one that does not exist, nor anything else of the album', async () => {
    const album = doc(as(env, ADULT), 'albums/moments:2026-11');
    await assertFails(updateDoc(album, { coverPhotoKey: 'trip~t1~adult3_1' }));
    await assertFails(updateDoc(album, { coverPhotoKey: 'post~p9~a' }));
    await assertFails(updateDoc(album, { coverPhotoKey: 'post/p1' }));
    await assertFails(updateDoc(album, { coverPhotoKey: 'post~p1~a', photoCount: 9 }));
    await assertFails(updateDoc(album, { cover: { thumbPath: 'x', authorName: 'x' } }));
  });

  test('never a child, never an album one does not see, never a surprise trip', async () => {
    await assertFails(updateDoc(doc(as(env, KID), 'albums/moments:2026-11'), { coverPhotoKey: 'post~p1~a' }));
    await assertFails(updateDoc(doc(as(env, ADMIN), 'albums/trips:t1'), { coverPhotoKey: 'trip~t1~adult3_1' }));
    await assertFails(updateDoc(doc(as(env, NEIGHBOUR), 'albums/trips:t1'), { coverPhotoKey: 'trip~t1~adult3_1' }));
  });

  test('a trip the whole family follows: yes', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), 'albums/trips:t1'), { movable: true });
    });
    await assertSucceeds(updateDoc(doc(as(env, NEIGHBOUR), 'albums/trips:t1'), { coverPhotoKey: 'trip~t1~adult3_1' }));
  });
});
