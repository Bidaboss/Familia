// La story du jour (récit 142): trips/{tripId}/stories/{day}, one story a day for the whole trip.
// Fictional family: admin1 (admin principal), adult1 and adult3 take part with kid1 (child with the
// app, parent adult1), adult2 only follows.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, serverTimestamp, setDoc, Timestamp, updateDoc } from 'firebase/firestore';
import { ADMIN, ADULT, NEIGHBOUR, OTHER_ADULT, STRANGER, adultDoc, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

const KID = { memberId: 'kid1', email: 'kid1@example.com', uid: 'uid-kid1' };

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `memberEmails/${KID.email}`), { memberId: KID.memberId });
    await setDoc(doc(db, `members/${KID.memberId}`), adultDoc(KID, { profile: 'childWithApp', parentIds: ['adult1'] }));
    await setDoc(doc(db, 'trips/t1'), {
      title: 'Clairval',
      startDate: '2027-07-10',
      endDate: '2027-07-20',
      participantIds: ['adult1', 'adult3', 'kid1'],
      readerIds: ['admin1', 'admin2', 'adult1', 'adult2', 'adult3', 'kid1'],
      creatorId: 'adult1',
      creatorName: 'adult1',
      createdAt: Timestamp.fromMillis(0),
      updatedAt: Timestamp.fromMillis(0),
    });
  });
});

function entry(member, photos = [`${member.memberId}_1`], videos = []) {
  return { name: member.memberId, photos, videos };
}

function video(id, seconds = 30) {
  return { id, takenAt: null, seconds };
}

/** A valid new story of [author], with their own entry only. */
function story(author, own = entry(author), overrides = {}) {
  return {
    authorId: author.memberId,
    authorName: author.memberId,
    caption: 'Une belle journée',
    items: { [author.memberId]: own },
    photoCount: own.photos.length,
    videoCount: own.videos.length,
    changedFor: author.memberId,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

/** Stores a story directly, as if written earlier. */
async function storedStory(day, data) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), `trips/t1/stories/${day}`), { ...data, createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0) });
  });
}

/** The story of adult1 with adult3 and kid1 added to it. */
async function sharedStory() {
  const items = {
    adult1: entry(ADULT, ['adult1_1', 'adult1_2']),
    adult3: entry(NEIGHBOUR, ['adult3_1'], [video('v1')]),
    kid1: entry(KID, ['kid1_1']),
  };
  await storedStory('2027-07-12', { ...story(ADULT), items, photoCount: 4, videoCount: 1 });
}

/** The fields a write by [who] changes in [items]. */
function itemsEdit(who, items, photoCount, videoCount) {
  return { items, photoCount, videoCount, changedFor: who, updatedAt: serverTimestamp() };
}

describe('la story du jour (récit 142)', () => {
  test('a participant creates the story of a day of the trip, the followers read it, nobody else', async () => {
    await assertSucceeds(setDoc(doc(as(env, ADULT), 'trips/t1/stories/2027-07-12'), story(ADULT)));
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), 'trips/t1/stories/2027-07-12')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'trips/t1/stories/2027-07-12')));
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'trips/t1/stories/2027-07-13'), story(OTHER_ADULT)));
  });

  test('one story a day: the second participant of the day cannot create another', async () => {
    await setDoc(doc(as(env, ADULT), 'trips/t1/stories/2027-07-12'), story(ADULT));
    await assertFails(setDoc(doc(as(env, NEIGHBOUR), 'trips/t1/stories/2027-07-12'), story(NEIGHBOUR)));
  });

  test('the day is a day of the trip, and the story holds something', async () => {
    const db = as(env, ADULT);
    await assertFails(setDoc(doc(db, 'trips/t1/stories/2027-07-21'), story(ADULT)));
    await assertFails(setDoc(doc(db, 'trips/t1/stories/12-07-2027'), story(ADULT)));
    await assertFails(setDoc(doc(db, 'trips/t1/stories/2027-07-12'), story(ADULT, entry(ADULT, []))));
  });

  test('the creator names only themselves, their own photos, and counts right', async () => {
    const db = as(env, ADULT);
    await assertFails(setDoc(doc(db, 'trips/t1/stories/2027-07-12'), story(ADULT, entry(ADULT, ['adult3_1']))));
    await assertFails(setDoc(doc(db, 'trips/t1/stories/2027-07-12'), story(ADULT, entry(ADULT), { photoCount: 2 })));
    await assertFails(setDoc(doc(db, 'trips/t1/stories/2027-07-12'), story(ADULT, entry(ADULT), { authorName: 'adult3' })));
    await assertFails(setDoc(doc(db, 'trips/t1/stories/2027-07-12'), story(ADULT, entry(ADULT), {
      items: { adult1: entry(ADULT), adult3: entry(NEIGHBOUR) }, photoCount: 2,
    })));
    await assertFails(setDoc(doc(db, 'trips/t1/stories/2027-07-12'), story(ADULT, entry(ADULT), { caption: 'x'.repeat(281) })));
    await assertSucceeds(setDoc(doc(db, 'trips/t1/stories/2027-07-12'), story(ADULT, entry(ADULT), { caption: '' })));
  });

  test('10 elements at most for the whole story, 2 videos among them, of 1 min 30 at most', async () => {
    const db = as(env, ADULT);
    const ten = Array.from({ length: 10 }, (_, i) => `adult1_${i + 1}`);
    await assertSucceeds(setDoc(doc(db, 'trips/t1/stories/2027-07-12'), story(ADULT, entry(ADULT, ten))));
    const nine = ten.slice(0, 9);
    await assertFails(setDoc(doc(db, 'trips/t1/stories/2027-07-13'), story(ADULT, entry(ADULT, nine, [video('a'), video('b')]))));
    await assertFails(setDoc(doc(db, 'trips/t1/stories/2027-07-13'), story(ADULT, entry(ADULT, [], [video('a'), video('b'), video('c')]))));
    await assertFails(setDoc(doc(db, 'trips/t1/stories/2027-07-13'), story(ADULT, entry(ADULT, [], [video('a', 91)]))));
    await assertSucceeds(setDoc(doc(db, 'trips/t1/stories/2027-07-13'), story(ADULT, entry(ADULT, ['adult1_1'], [video('a'), video('b', 90)]))));
  });

  test('another participant adds their own photos and videos, within the limits', async () => {
    await storedStory('2027-07-12', story(ADULT));
    const db = as(env, NEIGHBOUR);
    const ref = doc(db, 'trips/t1/stories/2027-07-12');
    await assertFails(updateDoc(ref, itemsEdit('adult3', { adult1: entry(ADULT), adult3: entry(NEIGHBOUR) }, 1, 0)));
    await assertFails(updateDoc(ref, itemsEdit('adult3', { adult1: entry(ADULT, []), adult3: entry(NEIGHBOUR) }, 1, 0)));
    await assertFails(updateDoc(ref, itemsEdit('adult1', { adult1: entry(ADULT), adult3: entry(NEIGHBOUR) }, 2, 0)));
    await assertSucceeds(updateDoc(ref, itemsEdit('adult3', { adult1: entry(ADULT), adult3: entry(NEIGHBOUR, ['adult3_1'], [video('v1')]) }, 2, 1)));
    const nine = Array.from({ length: 9 }, (_, i) => `adult3_${i + 1}`);
    await assertFails(updateDoc(ref, itemsEdit('adult3', { adult1: entry(ADULT), adult3: entry(NEIGHBOUR, nine, [video('v1')]) }, 10, 1)));
  });

  test('a follower who does not take part adds nothing', async () => {
    await storedStory('2027-07-12', story(ADULT));
    const ref = doc(as(env, OTHER_ADULT), 'trips/t1/stories/2027-07-12');
    await assertFails(updateDoc(ref, itemsEdit('adult2', { adult1: entry(ADULT), adult2: entry(OTHER_ADULT) }, 2, 0)));
  });

  test('each removes their own elements; the creator does not remove those of the others', async () => {
    await sharedStory();
    const items = { adult1: entry(ADULT, ['adult1_1', 'adult1_2']), adult3: entry(NEIGHBOUR, ['adult3_1'], [video('v1')]), kid1: entry(KID, ['kid1_1']) };
    const neighbour = doc(as(env, NEIGHBOUR), 'trips/t1/stories/2027-07-12');
    await assertSucceeds(updateDoc(neighbour, itemsEdit('adult3', { ...items, adult3: entry(NEIGHBOUR, ['adult3_1']) }, 4, 0)));
    const creator = doc(as(env, ADULT), 'trips/t1/stories/2027-07-12');
    await assertFails(updateDoc(creator, itemsEdit('adult3', { adult1: items.adult1, kid1: items.kid1 }, 3, 0)));
    await assertSucceeds(updateDoc(creator, itemsEdit('adult1', { adult3: entry(NEIGHBOUR, ['adult3_1']), kid1: items.kid1 }, 2, 0)));
  });

  test('an adult who looks after a child and the admin principal only remove', async () => {
    await sharedStory();
    const items = { adult1: entry(ADULT, ['adult1_1', 'adult1_2']), adult3: entry(NEIGHBOUR, ['adult3_1'], [video('v1')]), kid1: entry(KID, ['kid1_1']) };
    // adult1 looks after kid1.
    const parent = doc(as(env, ADULT), 'trips/t1/stories/2027-07-12');
    await assertSucceeds(updateDoc(parent, itemsEdit('kid1', { adult1: items.adult1, adult3: items.adult3 }, 3, 1)));
    // The admin principal, who does not take part, removes the video of adult3 but adds nothing.
    const admin = doc(as(env, ADMIN), 'trips/t1/stories/2027-07-12');
    await assertFails(updateDoc(admin, itemsEdit('adult3', { adult1: items.adult1, adult3: entry(NEIGHBOUR, ['adult3_1', 'adult3_2'], [video('v1')]) }, 4, 1)));
    await assertSucceeds(updateDoc(admin, itemsEdit('adult3', { adult1: items.adult1, adult3: entry(NEIGHBOUR, ['adult3_1']) }, 3, 0)));
  });

  test('a removal keeps the entry as it was, never a photo twice nor a field more (C1 du renfort)', async () => {
    await sharedStory();
    const items = { adult1: entry(ADULT, ['adult1_1', 'adult1_2']), adult3: entry(NEIGHBOUR, ['adult3_1'], [video('v1')]), kid1: entry(KID, ['kid1_1']) };
    const admin = doc(as(env, ADMIN), 'trips/t1/stories/2027-07-12');
    await assertFails(updateDoc(admin, itemsEdit('adult1', { ...items, adult1: entry(ADULT, ['adult1_1', 'adult1_1']) }, 4, 1)));
    await assertFails(updateDoc(admin, itemsEdit('adult1', { ...items, adult1: { ...entry(ADULT, ['adult1_1']), extra: 'x' } }, 3, 1)));
    await assertSucceeds(updateDoc(admin, itemsEdit('adult1', { ...items, adult1: entry(ADULT, ['adult1_1']) }, 3, 1)));
  });

  test('the creator alone changes the caption', async () => {
    await sharedStory();
    await assertSucceeds(updateDoc(doc(as(env, ADULT), 'trips/t1/stories/2027-07-12'), { caption: 'Le lac', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(as(env, NEIGHBOUR), 'trips/t1/stories/2027-07-12'), { caption: 'Le port', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(as(env, ADULT), 'trips/t1/stories/2027-07-12'), { caption: 'x'.repeat(281), updatedAt: serverTimestamp() }));
  });

  test('the creator and the admin principal remove the whole story, no one else', async () => {
    await sharedStory();
    await assertFails(deleteDoc(doc(as(env, NEIGHBOUR), 'trips/t1/stories/2027-07-12')));
    await assertSucceeds(deleteDoc(doc(as(env, ADULT), 'trips/t1/stories/2027-07-12')));
    await sharedStory();
    await assertSucceeds(deleteDoc(doc(as(env, ADMIN), 'trips/t1/stories/2027-07-12')));
  });

  test('its J\'aime and comments are for the followers of the trip', async () => {
    await assertSucceeds(setDoc(doc(as(env, OTHER_ADULT), 'gazetteThreads/story:t1:2027-07-12'), { reactions: { adult2: '💛' } }));
    await assertFails(getDoc(doc(as(env, STRANGER), 'gazetteThreads/story:t1:2027-07-12')));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), 'trips/t1'), { readerIds: ['adult1', 'adult3', 'kid1'] });
    });
    await assertFails(getDoc(doc(as(env, OTHER_ADULT), 'gazetteThreads/story:t1:2027-07-12')));
    await assertFails(getDoc(doc(as(env, ADULT), 'gazetteThreads/story:t1')));
  });
});
