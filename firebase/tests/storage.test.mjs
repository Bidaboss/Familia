// Cloud Storage rules: closed by default. Each module that opens a folder adds its tests here.
// Fictional data only.
import { after, before, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { deleteObject, getBytes, getMetadata, ref, uploadString } from 'firebase/storage';
import { doc, setDoc, Timestamp } from 'firebase/firestore';
import { ADMIN, ADULT, NEIGHBOUR, OTHER_ADULT, seed, STRANGER } from './helpers.mjs';

const rules = (name) => readFileSync(new URL(`../${name}`, import.meta.url), 'utf8');
let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-familia',
    firestore: { rules: rules('firestore.rules') },
    storage: { rules: rules('storage.rules') },
  });
});
after(() => env.cleanup());
beforeEach(async () => {
  await env.clearFirestore();
  await env.clearStorage();
  await seed(env);
});

function storageAs(account) {
  return env.authenticatedContext(account.uid, { email: account.email, email_verified: true }).storage();
}

const jpeg = { contentType: 'image/jpeg' };
const mp4 = { contentType: 'video/mp4' };

describe('storage closed by default', () => {
  test('a member can neither send nor read a file outside a module folder', async () => {
    const storage = storageAs(ADULT);
    await assertFails(uploadString(ref(storage, 'misc/photo.jpg'), 'x', 'raw', jpeg));
    await assertFails(getBytes(ref(storage, 'misc/photo.jpg')));
  });

  test('someone outside the family and a signed-out visitor are refused', async () => {
    await assertFails(uploadString(ref(storageAs(STRANGER), 'misc/photo.jpg'), 'x', 'raw', jpeg));
    await assertFails(getBytes(ref(env.unauthenticatedContext().storage(), 'misc/photo.jpg')));
  });
});

describe('goodNews folder (récit 32)', () => {
  // Each test sends to a folder of its own, so a file left by another test never gets in the way.
  let post = 0;
  beforeEach(() => { post += 1; });
  const photo = (author, name = 'p1.jpg') => `goodNews/${author}/n${post}/${name}`;
  const bytes = (n) => 'x'.repeat(n);

  test('a member sends the photo and its thumbnail in their own folder, and the family reads them', async () => {
    const storage = storageAs(ADULT);
    await assertSucceeds(uploadString(ref(storage, photo('adult1')), bytes(300 * 1024), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, photo('adult1', 'p1-thumb.jpg')), bytes(30 * 1024), 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(OTHER_ADULT), photo('adult1'))));
  });

  test('nobody sends in the folder of someone else', async () => {
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), photo('adult1')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(STRANGER), photo('adult1')), 'x', 'raw', jpeg));
  });

  test('only a compressed JPEG with a photo name, never too big', async () => {
    const storage = storageAs(ADULT);
    await assertFails(uploadString(ref(storage, photo('adult1')), bytes(513 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storage, photo('adult1', 'p1-thumb.jpg')), bytes(65 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storage, photo('adult1', 'p1.png')), 'x', 'raw', { contentType: 'image/png' }));
    await assertFails(uploadString(ref(storage, photo('adult1')), 'x', 'raw', { contentType: 'image/png' }));
    await assertFails(uploadString(ref(storage, photo('adult1', 'p1.jpg.exe')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, 'goodNews/adult1/n.1/p1.jpg'), 'x', 'raw', jpeg));
  });

  test('a photo is never replaced, and only its author deletes it', async () => {
    const storage = storageAs(ADULT);
    await assertSucceeds(uploadString(ref(storage, photo('adult1')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, photo('adult1')), 'y', 'raw', jpeg));
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), photo('adult1'))));
    await assertSucceeds(deleteObject(ref(storage, photo('adult1'))));
  });

  test('someone outside the family does not read them', async () => {
    await assertSucceeds(uploadString(ref(storageAs(ADULT), photo('adult1')), 'x', 'raw', jpeg));
    await assertFails(getBytes(ref(storageAs(STRANGER), photo('adult1'))));
    await assertFails(getBytes(ref(env.unauthenticatedContext().storage(), photo('adult1'))));
  });
});

describe('gazettePosts folder (récits 117 et 119 b)', () => {
  let post = 0;
  beforeEach(() => { post += 1; });
  const photo = (author, name = 'a1.jpg') => `gazettePosts/${author}/p${post}/${name}`;

  test('its author sends the photo and its thumbnail, and the family reads them', async () => {
    const storage = storageAs(ADULT);
    await assertSucceeds(uploadString(ref(storage, photo('adult1')), 'x'.repeat(500 * 1024), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, photo('adult1', 'a1-thumb.jpg')), 'x'.repeat(30 * 1024), 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(OTHER_ADULT), photo('adult1'))));
    await assertFails(getBytes(ref(storageAs(STRANGER), photo('adult1'))));
  });

  test('never in the folder of someone else, never too big, never replaced', async () => {
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), photo('adult1')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(ADULT), photo('adult1')), 'x'.repeat(513 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(ADULT), photo('adult1', 'a1.png')), 'x', 'raw', { contentType: 'image/png' }));
    await assertSucceeds(uploadString(ref(storageAs(ADULT), photo('adult1')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(ADULT), photo('adult1')), 'y', 'raw', jpeg));
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), photo('adult1'))));
  });

  test('a video of 20 Mo at most and its thumbnail, by its author (récit 120)', async () => {
    const mp4 = { contentType: 'video/mp4' };
    const storage = storageAs(ADULT);
    await assertSucceeds(uploadString(ref(storage, photo('adult1', 'v1.mp4')), 'x'.repeat(1024 * 1024), 'raw', mp4));
    await assertSucceeds(uploadString(ref(storage, photo('adult1', 'v1-thumb.jpg')), 'x'.repeat(60 * 1024), 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(OTHER_ADULT), photo('adult1', 'v1.mp4'))));
    await assertFails(uploadString(ref(storage, photo('adult1', 'v2.mp4')), 'x'.repeat(20 * 1024 * 1024 + 1), 'raw', mp4));
    await assertFails(uploadString(ref(storage, photo('adult1', 'v3.mp4')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, photo('adult1', 'v4.mov')), 'x', 'raw', { contentType: 'video/quicktime' }));
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), photo('adult1', 'v5.mp4')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storage, photo('adult1', 'v1.mp4')), 'y', 'raw', mp4));
    await assertSucceeds(deleteObject(ref(storage, photo('adult1', 'v1.mp4'))));
  });
});

describe('trips folder (récit 15)', () => {
  // ADULT created the trip and takes part with adult3; adult2 does not follow it.
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'trips/t1'), {
        title: 'Corse', startDate: '2027-07-10', endDate: '2027-07-20',
        participantIds: ['adult1', 'adult3'], readerIds: ['admin1', 'adult1', 'adult3'],
        creatorId: 'adult1', creatorName: 'adult1', createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0),
      });
    });
  });
  const file = (author, name = '1.jpg') => `trips/t1/${author}/${name}`;
  const bytes = (n) => 'x'.repeat(n);

  test('a participant sends a photo and its thumbnail in their folder, and the followers see them', async () => {
    const storage = storageAs(NEIGHBOUR);
    await assertSucceeds(uploadString(ref(storage, file('adult3')), bytes(300 * 1024), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, file('adult3', '1-thumb.jpg')), bytes(30 * 1024), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, file('adult3', '30.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(ADULT), file('adult3'))));
  });

  test('nobody outside the followers reads them', async () => {
    await uploadString(ref(storageAs(NEIGHBOUR), file('adult3')), 'x', 'raw', jpeg);
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file('adult3'))));
    await assertFails(getBytes(ref(storageAs(STRANGER), file('adult3'))));
    await assertFails(getBytes(ref(env.unauthenticatedContext().storage(), file('adult3'))));
  });

  // Root files: guests left out again (07/12, covers gone in prod after the root guest reads).
  test('plusieurs familles (DEV-9): a follower from another family reads no file of the trip yet, never sends one', async () => {
    const guest = { email: 'adult9@example.com', uid: 'uid-adult9' };
    await uploadString(ref(storageAs(NEIGHBOUR), file('adult3')), 'x', 'raw', jpeg);
    await assertFails(getBytes(ref(storageAs(guest), file('adult3'))));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'trips/t1'), { guestUids: [guest.uid] }, { merge: true });
      await setDoc(doc(ctx.firestore(), 'trips/t1/documents/d1'), { ownerId: 'adult3' });
      await ctx.storage().ref('trips/t1/documents/adult3/d1.pdf').putString('x', 'raw', { contentType: 'application/pdf' });
      await setDoc(doc(ctx.firestore(), 'families/f2/trips/t8'), { readerIds: ['adult2'], guestUids: [guest.uid] });
      await ctx.storage().ref('families/f2/trips/t8/adult2/1.jpg').putString('x', 'raw', jpeg);
      await setDoc(doc(ctx.firestore(), 'families/f2/trips/t9'), { readerIds: ['adult2'] });
      await ctx.storage().ref('families/f2/trips/t9/adult2/1.jpg').putString('x', 'raw', jpeg);
    });
    await assertFails(getBytes(ref(storageAs(guest), file('adult3'))));
    await assertFails(getBytes(ref(storageAs(guest), 'trips/t1/documents/adult3/d1.pdf')));
    await assertFails(uploadString(ref(storageAs(guest), file('adult9')), 'x', 'raw', jpeg));
    await assertFails(getBytes(ref(storageAs(guest), 'families/f2/trips/t8/adult2/1.jpg')));
    await assertFails(getBytes(ref(storageAs(guest), 'families/f2/trips/t9/adult2/1.jpg')));
  });

  test('only a participant, in their own folder, with one of the 30 places and a small JPEG', async () => {
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), file('adult2')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(NEIGHBOUR), file('adult1')), 'x', 'raw', jpeg));
    const storage = storageAs(NEIGHBOUR);
    await assertFails(uploadString(ref(storage, file('adult3', '31.jpg')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult3', '0.jpg')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult3', 'a.jpg')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult3', '1.png')), 'x', 'raw', { contentType: 'image/png' }));
    await assertFails(uploadString(ref(storage, file('adult3')), bytes(513 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult3', '1-thumb.jpg')), bytes(65 * 1024), 'raw', jpeg));
  });

  test('the author removes a photo, not the creator of the trip (récit 121), nobody else', async () => {
    await uploadString(ref(storageAs(NEIGHBOUR), file('adult3')), 'x', 'raw', jpeg);
    await uploadString(ref(storageAs(NEIGHBOUR), file('adult3', '2.jpg')), 'x', 'raw', jpeg);
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), file('adult3'))));
    await assertFails(deleteObject(ref(storageAs(ADULT), file('adult3', '2.jpg'))));
    await assertSucceeds(deleteObject(ref(storageAs(NEIGHBOUR), file('adult3'))));
    await assertSucceeds(deleteObject(ref(storageAs(NEIGHBOUR), file('adult3', '2.jpg'))));
  });

  test('the admin principal removes them too, so no file is left behind', async () => {
    await uploadString(ref(storageAs(NEIGHBOUR), file('adult3', '3.jpg')), 'x', 'raw', jpeg);
    await assertSucceeds(deleteObject(ref(storageAs(ADMIN), file('adult3', '3.jpg'))));
  });

  test('a participant sends two videos, places 31 and 32: an MP4 of 20 Mo at most and its thumbnail', async () => {
    const storage = storageAs(NEIGHBOUR);
    await assertSucceeds(uploadString(ref(storage, file('adult3', '31.mp4')), bytes(1024), 'raw', mp4));
    await assertSucceeds(uploadString(ref(storage, file('adult3', '31-thumb.jpg')), bytes(30 * 1024), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, file('adult3', '32.mp4')), 'x', 'raw', mp4));
    await assertSucceeds(getBytes(ref(storageAs(ADULT), file('adult3', '31.mp4'))));
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file('adult3', '31.mp4'))));
    await assertFails(uploadString(ref(storage, file('adult3', '33.mp4')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storage, file('adult3', '1.mp4')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storage, file('adult3', '31.mp4')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult3', '32.mp4')), bytes(20 * 1024 * 1024 + 1), 'raw', mp4));
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), file('adult2', '31.mp4')), 'x', 'raw', mp4));
    await assertSucceeds(deleteObject(ref(storageAs(ADMIN), file('adult3', '32.mp4'))));
  });

  test('a participant may send their own place again, never in the folder of someone else', async () => {
    // The rule reads only the trip (two documents at most in production, see storage.rules).
    await assertSucceeds(uploadString(ref(storageAs(NEIGHBOUR), file('adult3', '5.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storageAs(NEIGHBOUR), file('adult3', '5.jpg')), 'y', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult3', '5.jpg')), 'z', 'raw', jpeg));
  });
});

describe('events folder (récit 41)', () => {
  // e1 is past, e2 far in the future; adult3 said « je viens » to both, adult2 « peut-être ».
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      for (const [id, date] of [['e1', '2026-01-10'], ['e2', '2099-01-01']]) {
        await setDoc(doc(db, `events/${id}`), { title: 'Repas', date, authorId: 'adult1' });
        await setDoc(doc(db, `events/${id}/rsvps/adult3`), { status: 'yes' });
        await setDoc(doc(db, `events/${id}/rsvps/adult2`), { status: 'maybe' });
      }
    });
  });
  const file = (event, author, name = '1.jpg') => `events/${event}/${author}/${name}`;

  test('a member who said « je viens » sends photos from the day of the event, and the family sees them', async () => {
    await assertSucceeds(uploadString(ref(storageAs(NEIGHBOUR), file('e1', 'adult3')), 'x', 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storageAs(NEIGHBOUR), file('e1', 'adult3', '1-thumb.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(OTHER_ADULT), file('e1', 'adult3'))));
    await assertFails(getBytes(ref(storageAs(STRANGER), file('e1', 'adult3'))));
  });

  test('not without « je viens », not in the folder of someone else', async () => {
    // The day is checked by the record in firestore.rules: Storage may read one document only.
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), file('e1', 'adult2')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(NEIGHBOUR), file('e1', 'adult2')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(NEIGHBOUR), file('e1', 'adult3', '31.jpg')), 'x', 'raw', jpeg));
  });

  test('the author removes a photo, not the author of the event (récit 121), nobody else', async () => {
    await uploadString(ref(storageAs(NEIGHBOUR), file('e1', 'adult3')), 'x', 'raw', jpeg);
    await uploadString(ref(storageAs(NEIGHBOUR), file('e1', 'adult3', '2.jpg')), 'x', 'raw', jpeg);
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), file('e1', 'adult3'))));
    await assertFails(deleteObject(ref(storageAs(ADULT), file('e1', 'adult3', '2.jpg'))));
    await assertSucceeds(deleteObject(ref(storageAs(NEIGHBOUR), file('e1', 'adult3'))));
    await assertSucceeds(deleteObject(ref(storageAs(NEIGHBOUR), file('e1', 'adult3', '2.jpg'))));
  });

  test('a member who said « je viens » sends two videos, places 31 and 32, and the family watches them', async () => {
    await assertSucceeds(uploadString(ref(storageAs(NEIGHBOUR), file('e1', 'adult3', '31.mp4')), 'x', 'raw', mp4));
    await assertSucceeds(uploadString(ref(storageAs(NEIGHBOUR), file('e1', 'adult3', '31-thumb.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(OTHER_ADULT), file('e1', 'adult3', '31.mp4'))));
    await assertFails(uploadString(ref(storageAs(NEIGHBOUR), file('e1', 'adult3', '33.mp4')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), file('e1', 'adult2', '31.mp4')), 'x', 'raw', mp4));
    await assertFails(deleteObject(ref(storageAs(ADULT), file('e1', 'adult3', '31.mp4'))));
    await assertSucceeds(deleteObject(ref(storageAs(NEIGHBOUR), file('e1', 'adult3', '31.mp4'))));
  });

  test('the admin principal removes them too', async () => {
    await uploadString(ref(storageAs(NEIGHBOUR), file('e1', 'adult3', '3.jpg')), 'x', 'raw', jpeg);
    await assertSucceeds(deleteObject(ref(storageAs(ADMIN), file('e1', 'adult3', '3.jpg'))));
  });
});

describe('cover of an event (récit 44)', () => {
  // Each test has an event of its own, written by adult1, whose cover is the photo c1 of adult1:
  // a file left by another test never gets in the way.
  let n = 0;
  const cover = (author, name) => `events/c${n}/cover/${author}/${name}`;
  beforeEach(async () => {
    n += 1;
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `events/c${n}`), { title: 'Repas', authorId: 'adult1', coverPhoto: `events/c${n}/cover/adult1/c1` });
    });
  });

  test('a member sends a cover and its thumbnail to their own folder, and the family sees it', async () => {
    const storage = storageAs(ADULT);
    await assertSucceeds(uploadString(ref(storage, cover('adult1', 'c1.jpg')), 'x'.repeat(300 * 1024), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, cover('adult1', 'c1-thumb.jpg')), 'x'.repeat(30 * 1024), 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(OTHER_ADULT), cover('adult1', 'c1.jpg'))));
    await assertFails(getBytes(ref(storageAs(STRANGER), cover('adult1', 'c1.jpg'))));
  });

  test('never to the folder of someone else, never replaced, only a small JPEG', async () => {
    const storage = storageAs(ADULT);
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), cover('adult1', 'c2.jpg')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(STRANGER), cover('adult1', 'c2.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, cover('adult1', 'c2.jpg')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, cover('adult1', 'c2.jpg')), 'y', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, cover('adult1', 'c3.jpg')), 'x'.repeat(513 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storage, cover('adult1', 'c3-thumb.jpg')), 'x'.repeat(65 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storage, cover('adult1', 'c3.png')), 'x', 'raw', { contentType: 'image/png' }));
    await assertFails(uploadString(ref(storage, cover('adult1', 'c.3.jpg')), 'x', 'raw', jpeg));
  });

  test('its sender removes it; the others only a cover the event no longer names', async () => {
    const storage = storageAs(ADULT);
    for (const name of ['c1.jpg', 'c1-thumb.jpg', 'c0.jpg', 'c0-thumb.jpg']) {
      await uploadString(ref(storage, cover('adult1', name)), 'x', 'raw', jpeg);
    }
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), cover('adult1', 'c1.jpg'))));
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), cover('adult1', 'c1-thumb.jpg'))));
    await assertSucceeds(deleteObject(ref(storageAs(OTHER_ADULT), cover('adult1', 'c0.jpg'))));
    await assertSucceeds(deleteObject(ref(storageAs(OTHER_ADULT), cover('adult1', 'c0-thumb.jpg'))));
    await assertSucceeds(deleteObject(ref(storage, cover('adult1', 'c1.jpg'))));
    await assertFails(deleteObject(ref(storageAs(STRANGER), cover('adult1', 'c1-thumb.jpg'))));
  });
});

describe('photo of their own for the cover of a trip (récit 124 b)', () => {
  let n = 0;
  const file = (author, name) => `trips/o${n}/cover/${author}/${name}`;
  beforeEach(async () => {
    n += 1;
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `trips/o${n}`), {
        title: 'Surprise', creatorId: 'adult1', participantIds: ['adult1'], readerIds: ['adult1', 'admin1'],
      });
    });
  });

  test('sent to their own folder, small JPEG only, read by the followers of the trip only', async () => {
    const storage = storageAs(ADULT);
    await assertSucceeds(uploadString(ref(storage, file('adult1', 'p1.jpg')), 'x'.repeat(300 * 1024), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, file('adult1', 'p1-thumb.jpg')), 'x'.repeat(30 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult1', 'p1.jpg')), 'y', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), file('adult1', 'p2.jpg')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult1', 'p3.jpg')), 'x'.repeat(513 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult1', 'p3.png')), 'x', 'raw', { contentType: 'image/png' }));
    await assertSucceeds(getBytes(ref(storageAs(ADMIN), file('adult1', 'p1.jpg'))));
    // A surprise trip: adult2 does not follow it and never sees its cover.
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file('adult1', 'p1.jpg'))));
  });

  test('its sender removes it; the others only a photo the cover no longer names', async () => {
    const storage = storageAs(ADULT);
    for (const name of ['p1.jpg', 'p0.jpg']) await uploadString(ref(storage, file('adult1', name)), 'x', 'raw', jpeg);
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `trips/o${n}/covers/_own`), { photo: `trips/o${n}/cover/adult1/p1` });
    });
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), file('adult1', 'p1.jpg'))));
    await assertSucceeds(deleteObject(ref(storageAs(OTHER_ADULT), file('adult1', 'p0.jpg'))));
    await assertSucceeds(deleteObject(ref(storage, file('adult1', 'p1.jpg'))));
  });

  test('once the photo of their own is removed, anyone of the family removes its files', async () => {
    await uploadString(ref(storageAs(ADULT), file('adult1', 'p1.jpg')), 'x', 'raw', jpeg);
    await assertSucceeds(deleteObject(ref(storageAs(ADMIN), file('adult1', 'p1.jpg'))));
    await assertFails(deleteObject(ref(storageAs(STRANGER), file('adult1', 'p1.jpg'))));
  });
});

describe('photo of their own for a step of a trip (récit 140)', () => {
  let n = 0;
  const file = (author, name) => `trips/q${n}/stepcover/s1/${author}/${name}`;
  beforeEach(async () => {
    n += 1;
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `trips/q${n}`), {
        title: 'Escales', creatorId: 'adult1', participantIds: ['adult1', 'adult3'], readerIds: ['adult1', 'adult3', 'admin1'],
      });
    });
  });

  test('a participant sends it to their own folder, small JPEG only; the followers read it', async () => {
    await assertSucceeds(uploadString(ref(storageAs(NEIGHBOUR), file('adult3', 'p1.jpg')), 'x'.repeat(300 * 1024), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storageAs(NEIGHBOUR), file('adult3', 'p1-thumb.jpg')), 'x'.repeat(30 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(NEIGHBOUR), file('adult3', 'p1.jpg')), 'y', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(NEIGHBOUR), file('adult1', 'p2.jpg')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(NEIGHBOUR), file('adult3', 'p3.jpg')), 'x'.repeat(513 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(NEIGHBOUR), file('adult3', 'p3.png')), 'x', 'raw', { contentType: 'image/png' }));
    // A follower who does not go sends none.
    await assertFails(uploadString(ref(storageAs(ADMIN), file('admin1', 'p4.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(ADMIN), file('adult3', 'p1.jpg'))));
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file('adult3', 'p1.jpg'))));
  });

  test('its sender removes it; the others only a photo the step no longer names', async () => {
    for (const name of ['p1.jpg', 'p0.jpg']) await uploadString(ref(storageAs(NEIGHBOUR), file('adult3', name)), 'x', 'raw', jpeg);
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `trips/q${n}/covers/s1`), { photo: `trips/q${n}/stepcover/s1/adult3/p1` });
    });
    await assertFails(deleteObject(ref(storageAs(ADULT), file('adult3', 'p1.jpg'))));
    await assertSucceeds(deleteObject(ref(storageAs(ADULT), file('adult3', 'p0.jpg'))));
    await assertSucceeds(deleteObject(ref(storageAs(NEIGHBOUR), file('adult3', 'p1.jpg'))));
    await assertFails(deleteObject(ref(storageAs(STRANGER), file('adult3', 'p1-thumb.jpg'))));
  });
});

describe('photos of the gift lists (récit 44)', () => {
  // Each test has its own lists, so a file left by another test never gets in the way.
  let n = 0;
  const file = (list, folder, author, name = 'p1.jpg') => `giftLists/${list}${n}/${folder}/${author}/${name}`;
  beforeEach(async () => {
    n += 1;
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      const list = { beneficiaryId: 'adult1', viewerIds: [], revealed: false };
      await setDoc(doc(db, `giftLists/wishes${n}`), { ...list, kind: 'wishes' });
      await setDoc(doc(db, `giftLists/ideas${n}`), { ...list, kind: 'ideas' });
      await setDoc(doc(db, `giftLists/surprise${n}`), { ...list, kind: 'surprise', viewerIds: ['adult2', 'adult3'] });
    });
  });

  test('a wish: its author sends the photo, the family and the person read it', async () => {
    await assertSucceeds(uploadString(ref(storageAs(ADULT), file('wishes', 'shared', 'adult1')), 'x'.repeat(300 * 1024), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storageAs(ADULT), file('wishes', 'shared', 'adult1', 'p1-thumb.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(ADULT), file('wishes', 'shared', 'adult1'))));
    await assertSucceeds(getBytes(ref(storageAs(OTHER_ADULT), file('wishes', 'shared', 'adult1'))));
    await assertFails(getBytes(ref(storageAs(STRANGER), file('wishes', 'shared', 'adult1'))));
  });

  test('« Idées de la famille »: the person, signed in, can neither read nor download the photo', async () => {
    await assertSucceeds(uploadString(ref(storageAs(NEIGHBOUR), file('ideas', 'hidden', 'adult3')), 'x', 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(OTHER_ADULT), file('ideas', 'hidden', 'adult3'))));
    await assertFails(getBytes(ref(storageAs(ADULT), file('ideas', 'hidden', 'adult3'))));
    // Not even by sending one there themselves.
    await assertFails(uploadString(ref(storageAs(ADULT), file('ideas', 'hidden', 'adult1')), 'x', 'raw', jpeg));
  });

  test('a hidden idea on a wish list stays hidden from the person until the reveal', async () => {
    await assertSucceeds(uploadString(ref(storageAs(OTHER_ADULT), file('wishes', 'hidden', 'adult2')), 'x', 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(NEIGHBOUR), file('wishes', 'hidden', 'adult2'))));
    await assertFails(getBytes(ref(storageAs(ADULT), file('wishes', 'hidden', 'adult2'))));
  });

  test('a surprise list: only its viewers send and read', async () => {
    await assertSucceeds(uploadString(ref(storageAs(OTHER_ADULT), file('surprise', 'hidden', 'adult2')), 'x', 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(NEIGHBOUR), file('surprise', 'hidden', 'adult2'))));
    await assertFails(getBytes(ref(storageAs(ADULT), file('surprise', 'hidden', 'adult2'))));
  });

  test('« On m\'a offert »: the photo copied by the server is read by the family, written by nobody (rév. 237)', async () => {
    const received = `giftLists/wishes${n}/received/book/photo.jpg`;
    await env.withSecurityRulesDisabled(async (ctx) => {
      await uploadString(ref(ctx.storage(), received), 'x', 'raw', jpeg);
    });
    await assertSucceeds(getBytes(ref(storageAs(ADULT), received)));
    await assertSucceeds(getBytes(ref(storageAs(OTHER_ADULT), received)));
    await assertFails(getBytes(ref(storageAs(STRANGER), received)));
    await assertFails(uploadString(ref(storageAs(ADULT), `giftLists/wishes${n}/received/lamp/photo.jpg`), 'x', 'raw', jpeg));
    await assertFails(deleteObject(ref(storageAs(ADULT), received)));
    // Only under « Mes envies ».
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), `giftLists/ideas${n}/received/book/photo.jpg`)));
  });

  test('only in my folder, a known folder, a small JPEG, never replaced; only its author removes it', async () => {
    const storage = storageAs(ADULT);
    await assertFails(uploadString(ref(storage, file('wishes', 'shared', 'adult2')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('wishes', 'other', 'adult1')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('wishes', 'shared', 'adult1')), 'x'.repeat(513 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storage, `giftLists/none${n}/shared/adult1/p1.jpg`), 'x', 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, file('wishes', 'shared', 'adult1')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('wishes', 'shared', 'adult1')), 'y', 'raw', jpeg));
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), file('wishes', 'shared', 'adult1'))));
    await assertSucceeds(deleteObject(ref(storage, file('wishes', 'shared', 'adult1'))));
  });
});

describe('recipes folder (récit 38)', () => {
  // r1 is written by adult1.
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'recipes/r1'), { title: 'Gâteau', authorId: 'adult1' });
    });
  });
  const file = (author, name = '1.jpg') => `recipes/r1/${author}/${name}`;

  test('the author sends up to 3 photos, and the family sees them', async () => {
    await assertSucceeds(uploadString(ref(storageAs(ADULT), file('adult1')), 'x', 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storageAs(ADULT), file('adult1', '3-thumb.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(NEIGHBOUR), file('adult1'))));
    await assertFails(getBytes(ref(storageAs(STRANGER), file('adult1'))));
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult1', '4.jpg')), 'x', 'raw', jpeg));
  });

  test('nobody else sends or removes photos, not even the admin principal (récit 114)', async () => {
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), file('adult2')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), file('adult1')), 'x', 'raw', jpeg));
    await uploadString(ref(storageAs(ADULT), file('adult1', '2.jpg')), 'x', 'raw', jpeg);
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), file('adult1', '2.jpg'))));
    await assertFails(deleteObject(ref(storageAs(ADMIN), file('adult1', '2.jpg'))));
    await assertFails(uploadString(ref(storageAs(ADMIN), file('admin1')), 'x', 'raw', jpeg));
    await assertSucceeds(deleteObject(ref(storageAs(ADULT), file('adult1', '2.jpg'))));
  });
});

describe('« Qui est-ce ? » folder (récit 43)', () => {
  const file = (author, post, name = 'photo.jpg') => `whoIsIt/${author}/${post}/${name}`;

  test('the author sends the photo and its thumbnail before the post, the family reads them', async () => {
    const storage = storageAs(ADULT);
    await assertSucceeds(uploadString(ref(storage, file('adult1', 'w1')), 'x'.repeat(300 * 1024), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, file('adult1', 'w1', 'photo-thumb.jpg')), 'x'.repeat(30 * 1024), 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(NEIGHBOUR), file('adult1', 'w1'))));
    await assertFails(uploadString(ref(storage, file('adult1', 'w2', 'other.jpg')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult1', 'w3')), 'x'.repeat(600 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), file('adult1', 'w4')), 'x', 'raw', jpeg));
  });

  test('never into the post of someone else, and only its author or the admin removes', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'whoIsIt/w1'), { authorId: 'adult2' });
    });
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult1', 'w1')), 'x', 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storageAs(OTHER_ADULT), file('adult2', 'w1')), 'x', 'raw', jpeg));
    await assertFails(deleteObject(ref(storageAs(ADULT), file('adult2', 'w1'))));
    await assertSucceeds(deleteObject(ref(storageAs(ADMIN), file('adult2', 'w1'))));
  });
});

describe('capsules folder (récit 39)', () => {
  const file = (author, capsule, name = '1.jpg') => `capsules/${author}/${capsule}/${name}`;

  test('the author sends up to 3 photos and reads them; nobody else before the opening', async () => {
    await assertSucceeds(uploadString(ref(storageAs(ADULT), file('adult1', 'c1')), 'x', 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storageAs(ADULT), file('adult1', 'c1', '3-thumb.jpg')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult1', 'c1', '4.jpg')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), file('adult1', 'c1', '2.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(ADULT), file('adult1', 'c1'))));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'capsules/c1'), { authorId: 'adult1', openedFor: [] });
    });
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file('adult1', 'c1'))));
  });

  test('once opened, the recipients see the photos; the author removes them', async () => {
    await uploadString(ref(storageAs(ADULT), file('adult1', 'c2')), 'x', 'raw', jpeg);
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'capsules/c2'), { authorId: 'adult1', openedFor: ['adult2'] });
    });
    await assertSucceeds(getBytes(ref(storageAs(OTHER_ADULT), file('adult1', 'c2'))));
    await assertFails(getBytes(ref(storageAs(NEIGHBOUR), file('adult1', 'c2'))));
    // A folder of another author never borrows the opening of capsule c2.
    await assertSucceeds(uploadString(ref(storageAs(NEIGHBOUR), file(NEIGHBOUR.memberId, 'c2')), 'x', 'raw', jpeg));
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file(NEIGHBOUR.memberId, 'c2'))));
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), file('adult1', 'c2'))));
    await assertSucceeds(deleteObject(ref(storageAs(ADULT), file('adult1', 'c2'))));
  });
});

describe('feedback folder (récit 6 sexies)', () => {
  const file = (author, name = 'f1.jpg') => `feedback/${author}/${name}`;
  const bytes = (n) => 'x'.repeat(n);

  test('the author sends one screenshot of at most 150 KB in their own folder', async () => {
    await assertSucceeds(uploadString(ref(storageAs(ADULT), file('adult1')), bytes(150 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult1', 'f2.jpg')), bytes(150 * 1024 + 1), 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult1', 'f3.png')), 'x', 'raw', { contentType: 'image/png' }));
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), file('adult1', 'f4.jpg')), 'x', 'raw', jpeg));
    // Never replaced.
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult1')), 'y', 'raw', jpeg));
  });

  test('only the author and the admin principal see it, and either removes it', async () => {
    await uploadString(ref(storageAs(ADULT), file('adult1', 'g1.jpg')), 'x', 'raw', jpeg);
    await uploadString(ref(storageAs(ADULT), file('adult1', 'g2.jpg')), 'x', 'raw', jpeg);
    await assertSucceeds(getBytes(ref(storageAs(ADULT), file('adult1', 'g1.jpg'))));
    await assertSucceeds(getBytes(ref(storageAs(ADMIN), file('adult1', 'g1.jpg'))));
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file('adult1', 'g1.jpg'))));
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), file('adult1', 'g1.jpg'))));
    await assertSucceeds(deleteObject(ref(storageAs(ADMIN), file('adult1', 'g1.jpg'))));
    await assertSucceeds(deleteObject(ref(storageAs(ADULT), file('adult1', 'g2.jpg'))));
  });
});

describe('photo of an idea of the notebook (correctif E11)', () => {
  const photo = (member, name) => `notebooks/${member}/photos/${name}`;

  test('its author sends it and its thumbnail, reads and removes them; nobody else sees them', async () => {
    const storage = storageAs(ADULT);
    await assertSucceeds(uploadString(ref(storage, photo('adult1', 'p1.jpg')), 'x'.repeat(300 * 1024), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, photo('adult1', 'p1-thumb.jpg')), 'x'.repeat(30 * 1024), 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storage, photo('adult1', 'p1.jpg'))));
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), photo('adult1', 'p1.jpg'))));
    await assertFails(getBytes(ref(storageAs(ADMIN), photo('adult1', 'p1-thumb.jpg'))));
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), photo('adult1', 'p1.jpg'))));
    await assertSucceeds(deleteObject(ref(storage, photo('adult1', 'p1.jpg'))));
  });

  test('never in the folder of another, never replaced, only a small JPEG', async () => {
    const storage = storageAs(ADULT);
    await assertFails(uploadString(ref(storageAs(OTHER_ADULT), photo('adult1', 'p2.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, photo('adult1', 'p2.jpg')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, photo('adult1', 'p2.jpg')), 'y', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, photo('adult1', 'p3.jpg')), 'x'.repeat(513 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storage, photo('adult1', 'p3-thumb.jpg')), 'x'.repeat(65 * 1024), 'raw', jpeg));
    await assertFails(uploadString(ref(storage, photo('adult1', 'p3.png')), 'x', 'raw', { contentType: 'image/png' }));
  });
});

describe('trip documents folder (récit 105, règle 41)', () => {
  // ADULT created the trip and takes part with adult3; admin1 follows it without going.
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'trips/t1'), {
        title: 'Corse', startDate: '2027-07-10', endDate: '2027-07-20',
        participantIds: ['adult1', 'adult3'], readerIds: ['admin1', 'adult1', 'adult3'],
        creatorId: 'adult1', creatorName: 'adult1', createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0),
      });
    });
  });
  const file = (owner, name = 'abc123.pdf') => `trips/t1/documents/${owner}/${name}`;
  const pdf = { contentType: 'application/pdf' };

  // The Firestore document that names a file, shared with [sharedWith] (DESIGN-105).
  async function named(docId, owner, sharedWith) {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `trips/t1/documents/${docId}`), {
        ownerId: owner, ownerName: owner, title: 'Billet', kind: 'ticket', file: `${docId}.pdf`,
        contentType: 'application/pdf', size: 1, sharedWith, createdAt: Timestamp.fromMillis(0),
      });
    });
  }

  test('a participant sends a PDF, a JPEG or a PNG in their folder; only those it is shared with read it', async () => {
    const storage = storageAs(NEIGHBOUR);
    await assertSucceeds(uploadString(ref(storage, file('adult3')), 'x'.repeat(1024 * 1024), 'raw', pdf));
    await assertSucceeds(uploadString(ref(storage, file('adult3', 'abc124.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storage, file('adult3', 'abc125.png')), 'x', 'raw', { contentType: 'image/png' }));
    // Private: its owner reads it, ADULT (who goes too) does not.
    await named('abc123', 'adult3', ['adult3']);
    await assertSucceeds(getBytes(ref(storage, file('adult3'))));
    await assertFails(getBytes(ref(storageAs(ADULT), file('adult3'))));
    // Shared with ADULT: they read it; a follower or someone else never does.
    await named('abc123', 'adult3', ['adult3', 'adult1']);
    await assertSucceeds(getBytes(ref(storageAs(ADULT), file('adult3'))));
    await assertFails(getBytes(ref(storageAs(ADMIN), file('adult3'))));
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file('adult3'))));
    // No document names the file: nobody reads it.
    await assertFails(getBytes(ref(storageAs(ADULT), file('adult3', 'abc124.jpg'))));
  });

  test('a document of another owner with the same name never opens the file', async () => {
    // Relecture de la 598: ADULT names a document like the file of adult3 and shares it with themselves.
    await uploadString(ref(storageAs(NEIGHBOUR), file('adult3', 'abc300.pdf')), 'x', 'raw', pdf);
    await named('abc300', 'adult1', ['adult1']);
    await assertFails(getBytes(ref(storageAs(ADULT), file('adult3', 'abc300.pdf'))));
    await named('abc300', 'adult3', ['adult3', 'adult1']);
    await assertSucceeds(getBytes(ref(storageAs(ADULT), file('adult3', 'abc300.pdf'))));
  });

  test('never in someone else\'s folder, never by a follower, never too big, never another type', async () => {
    await assertFails(uploadString(ref(storageAs(NEIGHBOUR), file('adult1')), 'x', 'raw', pdf));
    await assertFails(uploadString(ref(storageAs(ADMIN), file('admin1')), 'x', 'raw', pdf));
    const storage = storageAs(NEIGHBOUR);
    await assertFails(uploadString(ref(storage, file('adult3', 'big.pdf')), 'x'.repeat(5 * 1024 * 1024 + 1), 'raw', pdf));
    await assertFails(uploadString(ref(storage, file('adult3', 'abc.pdf')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult3', 'abc.exe')), 'x', 'raw', { contentType: 'application/octet-stream' }));
    await assertFails(uploadString(ref(storage, file('adult3', 'a-b.pdf')), 'x', 'raw', pdf));
  });

  test('a file is never replaced; its owner or the creator of the trip removes it', async () => {
    // Names of their own: the emulator may keep a file of an earlier test.
    const storage = storageAs(NEIGHBOUR);
    await uploadString(ref(storage, file('adult3', 'abc200.pdf')), 'x', 'raw', pdf);
    await assertFails(uploadString(ref(storage, file('adult3', 'abc200.pdf')), 'y', 'raw', pdf));
    await uploadString(ref(storage, file('adult3', 'abc201.pdf')), 'x', 'raw', pdf);
    await assertFails(deleteObject(ref(storageAs(OTHER_ADULT), file('adult3', 'abc200.pdf'))));
    await assertSucceeds(deleteObject(ref(storage, file('adult3', 'abc200.pdf'))));
    await assertSucceeds(deleteObject(ref(storageAs(ADULT), file('adult3', 'abc201.pdf'))));
  });
});

describe('trip voice notes folder (récit 104, règle 35)', () => {
  // ADULT created the trip and takes part with adult3; admin1 follows it without going.
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'trips/t1'), {
        title: 'Corse', startDate: '2027-07-10', endDate: '2027-07-20',
        participantIds: ['adult1', 'adult3'], readerIds: ['admin1', 'adult1', 'adult3'],
        creatorId: 'adult1', creatorName: 'adult1', createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0),
      });
    });
  });
  const file = (author, name) => `trips/t1/voice/${author}/${name}`;
  const m4a = { contentType: 'audio/mp4' };

  test('a participant sends a note of 2 MB at most in their folder, and the followers listen', async () => {
    const storage = storageAs(NEIGHBOUR);
    await assertSucceeds(uploadString(ref(storage, file('adult3', 'v100.m4a')), 'x'.repeat(2 * 1024 * 1024), 'raw', m4a));
    await assertSucceeds(getBytes(ref(storageAs(ADMIN), file('adult3', 'v100.m4a'))));
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file('adult3', 'v100.m4a'))));
  });

  test('never too big, never another type or name, never for someone else, never by a follower, never replaced', async () => {
    const storage = storageAs(NEIGHBOUR);
    await assertFails(uploadString(ref(storage, file('adult3', 'v101.m4a')), 'x'.repeat(2 * 1024 * 1024 + 1), 'raw', m4a));
    await assertFails(uploadString(ref(storage, file('adult3', 'v102.m4a')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult3', 'v-103.m4a')), 'x', 'raw', m4a));
    await assertFails(uploadString(ref(storage, file('adult3', 'v104.mp3')), 'x', 'raw', m4a));
    await assertFails(uploadString(ref(storage, file('adult1', 'v105.m4a')), 'x', 'raw', m4a));
    await assertFails(uploadString(ref(storageAs(ADMIN), file('admin1', 'v106.m4a')), 'x', 'raw', m4a));
    await uploadString(ref(storage, file('adult3', 'v107.m4a')), 'x', 'raw', m4a);
    await assertFails(uploadString(ref(storage, file('adult3', 'v107.m4a')), 'y', 'raw', m4a));
    await assertFails(deleteObject(ref(storageAs(ADULT), file('adult3', 'v107.m4a'))));
    await assertSucceeds(deleteObject(ref(storage, file('adult3', 'v107.m4a'))));
  });
});

describe('trip films folder (récit 108, règle 32)', () => {
  // ADULT created the trip and takes part with adult3; admin1 follows it without going.
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'trips/t1'), {
        title: 'Corse', startDate: '2027-07-10', endDate: '2027-07-20',
        participantIds: ['adult1', 'adult3'], readerIds: ['admin1', 'adult1', 'adult3'],
        creatorId: 'adult1', creatorName: 'adult1', createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0),
      });
    });
  });
  const file = (author, name) => `trips/t1/films/${author}/${name}`;
  const mp4 = { contentType: 'video/mp4' };

  test('a participant sends a film of 10 MB at most in their folder, and the followers watch', async () => {
    const storage = storageAs(NEIGHBOUR);
    await assertSucceeds(uploadString(ref(storage, file('adult3', 's1_20270712.mp4')), 'x'.repeat(10 * 1024 * 1024), 'raw', mp4));
    await assertSucceeds(getBytes(ref(storageAs(ADMIN), file('adult3', 's1_20270712.mp4'))));
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file('adult3', 's1_20270712.mp4'))));
  });

  test('never too big, never another type or name, never for someone else, never by a follower, never replaced', async () => {
    const storage = storageAs(NEIGHBOUR);
    await assertFails(uploadString(ref(storage, file('adult3', 's1_20270713.mp4')), 'x'.repeat(10 * 1024 * 1024 + 1), 'raw', mp4));
    await assertFails(uploadString(ref(storage, file('adult3', 's1_20270714.mp4')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storage, file('adult3', 's1.mp4')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storage, file('adult3', 's1_20270715.mov')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storage, file('adult1', 's1_20270716.mp4')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storageAs(ADMIN), file('admin1', 's1_20270717.mp4')), 'x', 'raw', mp4));
    await uploadString(ref(storage, file('adult3', 's1_20270718.mp4')), 'x', 'raw', mp4);
    await assertFails(uploadString(ref(storage, file('adult3', 's1_20270718.mp4')), 'y', 'raw', mp4));
    await assertFails(deleteObject(ref(storageAs(ADULT), file('adult3', 's1_20270718.mp4'))));
    await assertSucceeds(deleteObject(ref(storage, file('adult3', 's1_20270718.mp4'))));
  });
});

describe('trip stories folder (récit 142)', () => {
  // ADULT created the trip and takes part with adult3; admin1 follows it without going.
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'trips/t1'), {
        title: 'Clairval', startDate: '2027-07-10', endDate: '2027-07-20',
        participantIds: ['adult1', 'adult3'], readerIds: ['admin1', 'adult1', 'adult3'],
        creatorId: 'adult1', creatorName: 'adult1', createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0),
      });
    });
  });
  const file = (author, name) => `trips/t1/stories/${author}/${name}`;
  const mp4 = { contentType: 'video/mp4' };

  test('a participant sends a video of 20 MB at most and its thumbnail, and the followers watch', async () => {
    const storage = storageAs(NEIGHBOUR);
    await assertSucceeds(uploadString(ref(storage, file('adult3', 'v1.mp4')), 'x'.repeat(20 * 1024 * 1024), 'raw', mp4));
    await assertSucceeds(uploadString(ref(storage, file('adult3', 'v1-thumb.jpg')), 'x', 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(ADMIN), file('adult3', 'v1.mp4'))));
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file('adult3', 'v1.mp4'))));
  });

  test('never too big, never another name, never for someone else, never by a follower, never replaced', async () => {
    const storage = storageAs(NEIGHBOUR);
    await assertFails(uploadString(ref(storage, file('adult3', 'v2.mp4')), 'x'.repeat(20 * 1024 * 1024 + 1), 'raw', mp4));
    await assertFails(uploadString(ref(storage, file('adult3', 'v_3.mp4')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storage, file('adult1', 'v4.mp4')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storageAs(ADMIN), file('admin1', 'v5.mp4')), 'x', 'raw', mp4));
    await uploadString(ref(storage, file('adult3', 'v6.mp4')), 'x', 'raw', mp4);
    await assertFails(uploadString(ref(storage, file('adult3', 'v6.mp4')), 'y', 'raw', mp4));
    await assertFails(deleteObject(ref(storageAs(ADULT), file('adult3', 'v6.mp4'))));
    await assertSucceeds(deleteObject(ref(storage, file('adult3', 'v6.mp4'))));
  });
});

describe('trip film folder (récit 142, fin de voyage)', () => {
  // ADULT created the trip and takes part with adult3; admin1 (admin principal) follows; adult2 does not.
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'trips/t1'), {
        title: 'Clairval', startDate: '2027-07-10', endDate: '2027-07-20',
        participantIds: ['adult1', 'adult3'], readerIds: ['admin1', 'adult1', 'adult3'],
        creatorId: 'adult1', creatorName: 'adult1', createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0),
      });
    });
  });
  const file = (author, name = 'voyage.mp4') => `trips/t1/tripfilm/${author}/${name}`;
  const mp4 = { contentType: 'video/mp4' };

  test('the creator sends the film of 20 MB at most, the followers watch', async () => {
    await assertSucceeds(uploadString(ref(storageAs(ADULT), file('adult1')), 'x'.repeat(20 * 1024 * 1024), 'raw', mp4));
    await assertSucceeds(getBytes(ref(storageAs(NEIGHBOUR), file('adult1'))));
    await assertSucceeds(getBytes(ref(storageAs(ADMIN), file('adult1'))));
    await assertFails(getBytes(ref(storageAs(OTHER_ADULT), file('adult1'))));
    await assertSucceeds(deleteObject(ref(storageAs(ADULT), file('adult1'))));
  });

  test('never too big, never another name or type, never by another participant, never replaced', async () => {
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult1')), 'x'.repeat(20 * 1024 * 1024 + 1), 'raw', mp4));
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult1', 'autre.mp4')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult1')), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(NEIGHBOUR), file('adult3')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult3')), 'x', 'raw', mp4));
    await assertFails(uploadString(ref(storageAs(ADMIN), file('admin1')), 'x', 'raw', mp4));
    await uploadString(ref(storageAs(ADULT), file('adult1')), 'x', 'raw', mp4);
    await assertFails(uploadString(ref(storageAs(ADULT), file('adult1')), 'y', 'raw', mp4));
    await assertFails(deleteObject(ref(storageAs(NEIGHBOUR), file('adult1'))));
    await assertSucceeds(deleteObject(ref(storageAs(ADULT), file('adult1'))));
  });
});

// Plusieurs familles (récit 145): the files of another family live under families/{fid}/, with a
// block of their own (the folders of the family of today are unchanged). Only a member of that
// family reads or sends there; non-fuite both ways.
describe('files of another family', () => {
  const ONLY_F2 = { memberId: 'adult9', email: 'adult9@example.com', uid: 'uid-adult9' };
  const OTHER_F2 = { memberId: 'adult8', email: 'adult8@example.com', uid: 'uid-adult8' };
  const photo = (folder, n) => `${folder}gazettePosts/${folder ? 'adult9' : 'adult1'}/q${n}/a.jpg`;
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      for (const who of [ONLY_F2, OTHER_F2]) {
        await setDoc(doc(db, `families/f2/memberEmails/${who.email}`), { memberId: who.memberId });
        await setDoc(doc(db, `families/f2/members/${who.memberId}`), { firstName: who.memberId, householdId: 'h9', profile: 'adult' });
      }
    });
  });

  test('a member of family f2 sends and reads in its folder, a member of the root family does not read it', async () => {
    // Before sending, the app asks whether the file is already there (a new try). Here a missing
    // file answers « not allowed » (the rule reads resource, null for a missing file), not « not
    // found » as at the root: FirebasePhotoStorage.exists takes both as « not there » (prod 12/12).
    await assert.rejects(getMetadata(ref(storageAs(ONLY_F2), photo('families/f2/', 1))), (e) => e.code === 'storage/unauthorized');
    await assertSucceeds(uploadString(ref(storageAs(ONLY_F2), photo('families/f2/', 1)), 'x'.repeat(1000), 'raw', jpeg));
    await assertSucceeds(getBytes(ref(storageAs(ONLY_F2), photo('families/f2/', 1))));
    await assertSucceeds(getBytes(ref(storageAs(OTHER_F2), photo('families/f2/', 1))));
    await assertFails(getBytes(ref(storageAs(ADULT), photo('families/f2/', 1))));
    await assertFails(uploadString(ref(storageAs(ADULT), 'families/f2/gazettePosts/adult1/q2/a.jpg'), 'x', 'raw', jpeg));
  });

  test('in family f2: only in one\'s own folder, never replaced, removed by its sender only', async () => {
    await assertFails(uploadString(ref(storageAs(OTHER_F2), photo('families/f2/', 5)), 'x'.repeat(1000), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storageAs(ONLY_F2), photo('families/f2/', 5)), 'x'.repeat(1000), 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(ONLY_F2), photo('families/f2/', 5)), 'x'.repeat(1000), 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(ONLY_F2), 'families/f2/gazettePosts/adult9/q6/a.gif'), 'x', 'raw', { contentType: 'image/gif' }));
    await assertFails(deleteObject(ref(storageAs(OTHER_F2), photo('families/f2/', 5))));
    await assertSucceeds(deleteObject(ref(storageAs(ONLY_F2), photo('families/f2/', 5))));
  });

  test('in family f2: the author is at their place in the path, not anywhere', async () => {
    await assertFails(uploadString(ref(storageAs(OTHER_F2), 'families/f2/gazettePosts/adult9/q7/adult8.jpg'), 'x'.repeat(1000), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storageAs(OTHER_F2), 'families/f2/events/e1/adult8/1.jpg'), 'x'.repeat(1000), 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(OTHER_F2), 'families/f2/events/e1/adult9/1.jpg'), 'x'.repeat(1000), 'raw', jpeg));
  });

  test('in family f2: the private folders stay closed for now', async () => {
    for (const path of [
      'families/f2/feedback/adult9/fb1.jpg',
      'families/f2/notebooks/adult9/photos/n1.jpg',
      'families/f2/giftLists/l1/photos/adult9/g1.jpg',
      'families/f2/capsules/adult9/c1/1.jpg',
      'families/f2/trips/t1/documents/adult9/d1.jpg',
    ]) {
      await assertFails(uploadString(ref(storageAs(ONLY_F2), path), 'x'.repeat(1000), 'raw', jpeg));
      await env.withSecurityRulesDisabled(async (ctx) => {
        await ctx.storage().ref(path).putString('x'.repeat(1000), 'raw', { contentType: 'image/jpeg' });
      });
      await assertFails(getBytes(ref(storageAs(ONLY_F2), path)));
    }
  });

  test('in family f2: the media of a trip, for its followers only', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'families/f2/trips/t1'), { readerIds: ['adult9'], participantIds: ['adult9'] });
    });
    await assertSucceeds(uploadString(ref(storageAs(ONLY_F2), 'families/f2/trips/t1/adult9/1.jpg'), 'x'.repeat(1000), 'raw', jpeg));
    await assertSucceeds(uploadString(ref(storageAs(ONLY_F2), 'families/f2/trips/t1/stories/adult9/s1.mp4'), 'x'.repeat(1000), 'raw', { contentType: 'video/mp4' }));
    await assertSucceeds(getBytes(ref(storageAs(ONLY_F2), 'families/f2/trips/t1/adult9/1.jpg')));
    await assertFails(getBytes(ref(storageAs(OTHER_F2), 'families/f2/trips/t1/adult9/1.jpg')));
    await assertFails(uploadString(ref(storageAs(OTHER_F2), 'families/f2/trips/t1/adult8/1.jpg'), 'x'.repeat(1000), 'raw', jpeg));
  });

  test('a member of family f2 only neither sends nor reads in the root family', async () => {
    await assertSucceeds(uploadString(ref(storageAs(ADULT), photo('', 3)), 'x'.repeat(1000), 'raw', jpeg));
    await assertFails(getBytes(ref(storageAs(ONLY_F2), photo('', 3))));
    await assertFails(uploadString(ref(storageAs(ONLY_F2), 'gazettePosts/adult9/q4/a.jpg'), 'x', 'raw', jpeg));
  });
});

describe('releases folder (mise à jour sans Drive, CADRAGE-1)', () => {
  const apk = { contentType: 'application/vnd.android.package-archive' };
  const unverified = (account) =>
    env.authenticatedContext(account.uid, { email: account.email, email_verified: false }).storage();

  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await ctx.storage().ref('releases/familia-120.apk').putString('x'.repeat(1000), 'raw', apk);
    });
  });

  test('anyone signed in with a verified address downloads the APK by its path', async () => {
    await assertSucceeds(getBytes(ref(storageAs(ADULT), 'releases/familia-120.apk')));
    await assertSucceeds(getBytes(ref(storageAs(STRANGER), 'releases/familia-120.apk')));
  });

  test('a signed-out visitor or an unverified address is refused', async () => {
    await assertFails(getBytes(ref(env.unauthenticatedContext().storage(), 'releases/familia-120.apk')));
    await assertFails(getBytes(ref(unverified(ADULT), 'releases/familia-120.apk')));
  });

  test('nobody sends, replaces or removes an APK from the app, the admin included', async () => {
    await assertFails(uploadString(ref(storageAs(ADMIN), 'releases/familia-121.apk'), 'x', 'raw', apk));
    await assertFails(uploadString(ref(storageAs(ADMIN), 'releases/familia-120.apk'), 'x', 'raw', apk));
    await assertFails(deleteObject(ref(storageAs(ADMIN), 'releases/familia-120.apk')));
  });

  test('only an APK of the folder is readable, nothing else in it', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await ctx.storage().ref('releases/notes.txt').putString('x', 'raw', { contentType: 'text/plain' });
    });
    await assertFails(getBytes(ref(storageAs(ADULT), 'releases/notes.txt')));
  });
});

describe('secret song of the Accueil (surprises cachées)', () => {
  const song = 'secrets/song';
  const mp3 = { contentType: 'audio/mpeg' };
  const unverified = (account) =>
    env.authenticatedContext(account.uid, { email: account.email, email_verified: false }).storage();

  test('only the admin principal sends or replaces the song, a sound of at most 15 Mo', async () => {
    await assertSucceeds(uploadString(ref(storageAs(ADMIN), song), 'x'.repeat(1000), 'raw', mp3));
    await assertSucceeds(uploadString(ref(storageAs(ADMIN), song), 'y'.repeat(1000), 'raw', { contentType: 'audio/mp4' }));
    await assertFails(uploadString(ref(storageAs(ADULT), song), 'x', 'raw', mp3));
    await assertFails(uploadString(ref(storageAs(STRANGER), song), 'x', 'raw', mp3));
    await assertFails(uploadString(ref(storageAs(ADMIN), song), 'x', 'raw', jpeg));
    await assertFails(uploadString(ref(storageAs(ADMIN), song), 'x'.repeat(15 * 1024 * 1024 + 1), 'raw', mp3));
    await assertFails(uploadString(ref(storageAs(ADMIN), 'secrets/other'), 'x', 'raw', mp3));
  });

  test('a member of the family fetches it, a stranger does not, nobody removes it', async () => {
    await uploadString(ref(storageAs(ADMIN), song), 'x', 'raw', mp3);
    await assertSucceeds(getBytes(ref(storageAs(ADULT), song)));
    await assertSucceeds(getMetadata(ref(storageAs(NEIGHBOUR), song)));
    await assertFails(getBytes(ref(storageAs(STRANGER), song)));
    await assertFails(getMetadata(ref(storageAs(STRANGER), song)));
    await assertFails(getBytes(ref(env.unauthenticatedContext().storage(), song)));
    await assertFails(getBytes(ref(unverified(ADULT), song)));
    await assertFails(deleteObject(ref(storageAs(ADMIN), song)));
  });

  test('a member of another family fetches it too, but never sends it', async () => {
    const onlyF2 = { uid: 'uid-song-f2', email: 'song-f2@example.com' };
    const left = { uid: 'uid-song-left', email: 'song-left@example.com' };
    const access = (account, families) => env.withSecurityRulesDisabled((ctx) =>
      setDoc(doc(ctx.firestore(), `familyAccess/${account.email}`), { families }));
    await access(onlyF2, ['f2']);
    await access(left, []);
    await uploadString(ref(storageAs(ADMIN), song), 'x', 'raw', mp3);
    await assertSucceeds(getMetadata(ref(storageAs(onlyF2), song)));
    await assertSucceeds(getBytes(ref(storageAs(onlyF2), song)));
    await assertFails(uploadString(ref(storageAs(onlyF2), song), 'y', 'raw', mp3));
    await assertFails(getBytes(ref(unverified(onlyF2), song)));
    // Taken out of their last other family: a stranger again.
    await assertFails(getMetadata(ref(storageAs(left), song)));
    await assertFails(getBytes(ref(storageAs(left), song)));
  });
});
