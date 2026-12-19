// Plusieurs familles (récit 145): the same functions serve another family under families/{fid}/
// (familyScope.ts). Non-fuite: inside a twin, every path, query, file and notification stays in
// THAT family; outside, nothing changes for the family of today.
import assert from 'node:assert/strict';
import { after, beforeEach, describe, test } from 'node:test';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore as adminFirestore } from 'firebase-admin/firestore';
import { getStorage as adminStorage } from 'firebase-admin/storage';
import { onDocumentCreated } from 'firebase-functions/v2/firestore';
import {
  asFamily, familyMessage, getFirestore, inFamily, inRootFamily, otherFamilies, scopedBucket, scopedFirestore, twinOf,
  onDocumentCreated as scopedOnDocumentCreated, onDocumentUpdated as scopedOnDocumentUpdated,
} from '../src/familyScope';
import { sendMyReminders, type ReminderNotice } from '../src/reminders';
import { onBirthdayCardLiked } from '../src/birthdayWishes';
import type { Notice } from '../src/logic';

describe('familyScope, without the emulator', () => {
  test('the paths of another family, the shared collections at the root', () => {
    assert.equal(inFamily('f2', 'events/e1'), 'families/f2/events/e1');
    assert.equal(inFamily('f2', '/members'), 'families/f2/members');
    for (const shared of ['config/family', 'consumption/x', 'families/f2', 'familyAccess/a@b.c']) assert.equal(inFamily('f2', shared), shared);
  });

  test('a notification of another family names it and carries its id; the family of today unchanged', () => {
    const message = { token: 't', notification: { title: 'Repas', body: 'Dimanche' }, data: { eventId: 'e1' } };
    assert.deepEqual(familyMessage(message, null), message);
    const other = familyMessage(message, { fid: 'f2', name: 'Famille 2' });
    assert.equal(other.notification?.title, 'Famille 2 · Repas');
    assert.deepEqual(other.data, { eventId: 'e1', familyId: 'f2' });
  });

  test('a notification with buttons (AUDIT-2) carries its title in data: it names the family too', () => {
    const message = { token: 't', data: { eventId: 'e1', title: 'Nouvel événement', body: 'Dimanche' } };
    assert.deepEqual(familyMessage(message, null), message);
    const other = familyMessage(message, { fid: 'f2', name: 'Famille 2' });
    assert.equal(other.data.title, 'Famille 2 · Nouvel événement');
    assert.equal((other.data as Record<string, string>).familyId, 'f2');
    // With a `notification`, its own title is the one marked, data unchanged.
    const both = familyMessage({ token: 't', notification: { title: 'Repas' }, data: { title: 'x' } }, { fid: 'f2', name: 'Famille 2' });
    assert.equal(both.data.title, 'x');
  });

  test('a file of another family is in its folder', () => {
    const app = initializeApp({ projectId: 'demo-familia', storageBucket: 'demo-familia.appspot.com' }, 'scope-bucket');
    const bucket = scopedBucket(adminStorage(app).bucket(), 'f2');
    assert.equal(bucket.file('events/e1/a/1.jpg').name, 'families/f2/events/e1/a/1.jpg');
    return deleteApp(app);
  });

  test('each trigger gets its twin on families/{fid}/<same path>; a plain one does not', () => {
    const fn = scopedOnDocumentCreated('events/{eventId}', async () => {});
    const twin = twinOf(fn) as { __endpoint: { eventTrigger: { eventFilterPathPatterns: { document: string } } } };
    assert.equal(twin.__endpoint.eventTrigger.eventFilterPathPatterns.document, 'families/{fid}/events/{eventId}');
    assert.equal(twinOf(onDocumentCreated('events/{eventId}', async () => {})), null);
    // Récit 149: the heart on a card of vœux has its twin too.
    const liked = twinOf(scopedOnDocumentUpdated('birthdayCards/{cardId}', async () => {})) as typeof twin;
    assert.equal(liked.__endpoint.eventTrigger.eventFilterPathPatterns.document, 'families/{fid}/birthdayCards/{cardId}');
  });
});

describe('familyScope against the emulator', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  // asFamily and getFirestore() use the default app, as the deployed functions do.
  const app = initializeApp({ projectId: 'demo-familia' });
  const db = adminFirestore(app);
  after(() => deleteApp(app));

  beforeEach(async () => {
    for (const c of ['families', 'members', 'events', 'remindersSent']) await db.recursiveDelete(db.collection(c));
    await db.doc('families/racine').set({ name: 'Famille 1' });
    await db.doc('families/f2').set({ name: 'Famille 2' });
  });

  test('the other families, today\'s left out', async () => {
    assert.deepEqual(await otherFamilies(db), ['f2']);
  });

  test('inside a twin: paths and group queries stay in that family', async () => {
    const scoped = scopedFirestore(db, 'f2');
    assert.equal(scoped.collection('members').path, 'families/f2/members');
    assert.equal(scoped.doc('config/family').path, 'config/family');
    await asFamily('f2', async () => {
      assert.equal(getFirestore().collection('events').path, 'families/f2/events');
      assert.equal(inRootFamily(db.doc('families/f2/trips/t1/steps/s1')), true);
      assert.equal(inRootFamily(db.doc('trips/t1/steps/s1')), false);
      assert.equal(inRootFamily(db.doc('families/f3/trips/t1/steps/s1')), false);
    });
    assert.equal(getFirestore().collection('events').path, 'events');
    assert.equal(inRootFamily(db.doc('trips/t1/steps/s1')), true);
  });

  test('a reminder of family f2 goes to its member only, never to the family of today', async () => {
    const piscine = { title: 'Piscine', date: '2026-11-21', time: '15:00', place: null, note: null, targetType: 'family', targetMemberId: null, householdId: null };
    for (const prefix of ['', 'families/f2/']) {
      await db.doc(`${prefix}members/camille`).set({ firstName: 'camille' });
      await db.doc(`${prefix}members/camille/devices/phone-${prefix ? 'f2' : 'root'}`).set({});
    }
    await db.doc('families/f2/events/e1').set(piscine);
    await db.doc('families/f2/members/camille/reminders/e1').set({ eventId: 'e1', offsets: ['h1'] });
    const sent: [string, ReminderNotice][] = [];
    const send = async (token: string, notice: ReminderNotice) => { sent.push([token, notice]); return 'ok' as const; };
    const at14 = new Date('2026-11-21T13:00:00Z');
    // The family of today has no such event: nothing.
    assert.equal(await sendMyReminders(db, send, at14), 0);
    // Family f2, as its scheduled run does.
    assert.equal(await asFamily('f2', () => sendMyReminders(getFirestore(), send, at14)), 1);
    assert.deepEqual(sent.map(([t]) => t), ['phone-f2']);
    assert.equal((await db.collection('remindersSent').get()).size, 0);
  });

  test('a heart on a card of family f2 tells its author in f2, never in the family of today', async () => {
    await db.recursiveDelete(db.collection('birthdayCards'));
    for (const prefix of ['', 'families/f2/']) {
      await db.doc(`${prefix}members/camille`).set({ firstName: 'camille', profile: 'adult' });
      await db.doc(`${prefix}members/ines`).set({ firstName: 'ines', profile: 'adult' });
      await db.doc(`${prefix}members/ines/devices/phone-${prefix ? 'f2' : 'root'}`).set({});
    }
    const card = { forMemberId: 'camille', authorId: 'ines', authorName: 'ines', text: 'Bravo', year: 2026 };
    await db.doc('families/f2/birthdayCards/2026-camille-ines').set({ ...card, likedBy: 'camille' });
    const sent: [string, Notice][] = [];
    const send = async (token: string, notice: Notice) => { sent.push([token, notice]); return 'ok' as const; };
    assert.equal(await asFamily('f2', () => onBirthdayCardLiked(getFirestore(), send, '2026-camille-ines', card, { ...card, likedBy: 'camille' })), true);
    assert.deepEqual(sent.map(([t]) => t), ['phone-f2']);
    assert.equal((await db.doc('families/f2/birthdayCards/2026-camille-ines').get()).get('likeNoticed'), true);
    assert.equal((await db.collection('birthdayCards').get()).size, 0);
  });
});
