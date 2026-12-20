// Voyage partagé (DEV-9): the followers of a trip from another family are told in THEIR family,
// with the family of the trip (tripFamilyId) so the app opens it there. Non-fuite: nothing is told
// to anyone else of their family, and nothing is written there.
import assert from 'node:assert/strict';
import { after, beforeEach, describe, test } from 'node:test';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore as adminFirestore } from 'firebase-admin/firestore';
import { asFamily, inFamilyOf, servedFamily } from '../src/familyScope';
import type { Notice } from '../src/logic';
import { adoptIfSignedIn, adoptPendingGuest, dropGuests, GUESTS, guestsByFamily, guestsChanged, guestsToDrop, moveOldGuestFields, notifyTripGuests, pendingGuestAllowed, pendingMemberId } from '../src/tripGuests';
import { guestName, guestThreadTrip } from '../src/gazetteNotices';

describe('tripGuests, without the emulator', () => {
  test('the guests to tell, by family: the author, the family of the trip and broken entries left out', () => {
    const trip = { guestUids: ['u1', 'u2', 'u3', 'u4', 'u5'], guestFamilies: { u1: 'f2', u2: 'f2', u3: 'racine', u4: 'f3', u5: 7 } };
    assert.deepEqual([...guestsByFamily(trip, 'f3', 'u2')], [['f2', ['u1']], ['racine', ['u3']]]);
    assert.deepEqual([...guestsByFamily({}, 'racine', null)], []);
  });

  test('the trip of a thread a guest may write in', () => {
    assert.equal(guestThreadTrip('album:trips:t1:2027-07-11'), 't1');
    assert.equal(guestThreadTrip('story:t1:2027-07-11'), 't1');
    assert.equal(guestThreadTrip('film:t1:f1'), 't1');
    assert.equal(guestThreadTrip('album:events:e1:2027-07-11'), null);
    assert.equal(guestThreadTrip('post:p1'), null);
  });
});

describe('tripGuests against the emulator', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  const app = initializeApp({ projectId: 'demo-familia' });
  const db = adminFirestore(app);
  after(() => deleteApp(app));
  const notice: Notice = { channel: 'trips', title: 'Arrivée à Oslo', body: 'Norvège : Lou a signalé son arrivée.', tripId: 't1' };

  beforeEach(async () => {
    for (const c of ['families', 'members', 'familyAccess', 'memberEmails', 'trips']) await db.recursiveDelete(db.collection(c));
    await db.doc('families/racine').set({ name: 'Famille 1' });
    await db.doc('families/f2').set({ name: 'Famille 2' });
    await db.doc('members/sam').set({ firstName: 'Sam', uid: 'uid-sam', profile: 'adult' });
    await db.doc('members/sam/devices/phone-sam').set({});
    await db.doc('members/noe').set({ firstName: 'Noé', uid: 'uid-noe', profile: 'adult' });
    await db.doc('members/noe/devices/phone-noe').set({});
    await db.doc('families/f2/members/ali').set({ firstName: 'Ali', uid: 'uid-ali', profile: 'adult' });
    await db.doc('families/f2/members/ali/devices/phone-ali').set({});
  });

  test('a trip of family f2 tells its guest of the family of today there, with tripFamilyId', async () => {
    const sent: [string, Notice][] = [];
    const send = async (token: string, n: Notice) => { sent.push([token, n]); return 'ok' as const; };
    const trip = { guestUids: ['uid-sam'], guestFamilies: { 'uid-sam': 'racine' } };
    const told = await asFamily('f2', () => notifyTripGuests(send, 't1', trip, notice, null, new Date('2026-12-07T12:00:00Z')));
    assert.equal(told, 1);
    assert.deepEqual(sent.map(([t, n]) => [t, n.tripId, n.tripFamilyId]), [['phone-sam', 't1', 'f2']]);
  });

  test('a trip of the family of today tells its guest of f2 in f2; the author is never told', async () => {
    const sent: [string, Notice][] = [];
    const seen: (string | null)[] = [];
    const send = async (token: string, n: Notice) => { sent.push([token, n]); seen.push(servedFamily()?.fid ?? null); return 'ok' as const; };
    const trip = { guestUids: ['uid-ali'], guestFamilies: { 'uid-ali': 'f2' } };
    assert.equal(await notifyTripGuests(send, 't1', trip, notice, 'uid-ali', new Date('2026-12-07T12:00:00Z')), 0);
    assert.equal(await notifyTripGuests(send, 't1', trip, notice, null, new Date('2026-12-07T12:00:00Z')), 1);
    assert.deepEqual(sent.map(([t, n]) => [t, n.tripFamilyId]), [['phone-ali', 'racine']]);
    // Sent inside the scope of f2: the app prefixes « Famille 2 · » and opens f2 first.
    assert.deepEqual(seen, ['f2']);
  });

  test('a guest comment is signed with the name the trip gives, never the one typed', async () => {
    await db.doc('trips/t1').set({ guestNames: { 'uid-ali': 'Ali' } });
    assert.equal(await guestName(db, 'story:t1:2027-07-11', 'guest:uid-ali'), 'Ali');
    assert.equal(await guestName(db, 'story:t1:2027-07-11', 'guest:uid-x'), 'Un suiveur du voyage');
    assert.equal(await guestName(db, 'post:p1', 'guest:uid-ali'), 'Un suiveur du voyage');
    await db.recursiveDelete(db.collection('trips'));
  });

  test('audit M1: only the guests of a family the creator is in, and members there, stay', async () => {
    assert.equal(guestsChanged({ guestUids: ['a'] }, { guestUids: ['a'] }), false);
    assert.equal(guestsChanged({}, { guestUids: ['a'] }), true);
    // Sam (family of today) is also in f2; Noé is in the family of today only.
    await db.doc('members/sam').set({ email: 'sam@example.com' }, { merge: true });
    await db.doc('members/noe').set({ email: 'noe@example.com' }, { merge: true });
    await db.doc('memberEmails/sam@example.com').set({ memberId: 'sam' });
    await db.doc('memberEmails/noe@example.com').set({ memberId: 'noe' });
    await db.doc('familyAccess/sam@example.com').set({ families: ['f2'] });
    const guests = { guestUids: ['uid-ali', 'uid-x'], guestNames: { 'uid-ali': 'Ali', 'uid-x': 'X' }, guestFamilies: { 'uid-ali': 'f2', 'uid-x': 'f2' } };
    assert.deepEqual(await guestsToDrop(db.doc('trips/none'), { creatorId: 'sam', ...guests }), ['uid-x']);
    assert.deepEqual(await guestsToDrop(db.doc('trips/none'), { creatorId: 'noe', ...guests }), ['uid-ali', 'uid-x']);
    // A member of f2 only names someone of the family of today: refused.
    await db.doc('families/f2/members/ali').set({ email: 'ali@example.com' }, { merge: true });
    await db.doc('familyAccess/ali@example.com').set({ families: ['f2'] });
    const toRoot = { guestUids: ['uid-noe'], guestNames: { 'uid-noe': 'Noé' }, guestFamilies: { 'uid-noe': 'racine' } };
    assert.deepEqual(await asFamily('f2', () => guestsToDrop(db.doc('families/f2/trips/none'), { creatorId: 'ali', ...toRoot })), ['uid-noe']);
    await db.doc('trips/t1').set({ creatorId: 'noe', ...guests });
    await dropGuests(db.doc('trips/t1'), ['uid-x']);
    const left = (await db.doc('trips/t1').get()).data();
    assert.deepEqual([left?.guestUids, left?.guestNames, left?.guestFamilies], [['uid-ali'], { 'uid-ali': 'Ali' }, { 'uid-ali': 'f2' }]);
  });

  test('audit F1: the guests of a trip from trips/{t}/guests, the old fields moved there', async () => {
    await db.doc('trips/t2').set({ creatorId: 'sam', guestUids: ['uid-ali'], guestNames: { 'uid-ali': 'Ali' }, guestFamilies: { 'uid-ali': 'f2' } });
    await moveOldGuestFields(db.doc('trips/t2'), (await db.doc('trips/t2').get()).data() ?? {});
    const moved = (await db.doc('trips/t2').get()).data();
    assert.deepEqual([moved?.guestNames, moved?.guestFamilies, moved?.guestUids], [undefined, undefined, ['uid-ali']]);
    assert.deepEqual((await db.doc(`trips/t2/${GUESTS}/uid-ali`).get()).data(), { name: 'Ali', familyId: 'f2' });
    assert.equal(await guestName(db, 'album:trips:t2:2027-07-11', 'guest:uid-ali'), 'Ali');
    // A guest is told from the subcollection alone.
    const sent: [string, Notice][] = [];
    const send = async (token: string, n: Notice) => { sent.push([token, n]); return 'ok' as const; };
    assert.equal(await notifyTripGuests(send, 't2', moved ?? {}, notice, null, new Date('2026-12-07T12:00:00Z')), 1);
    await dropGuests(db.doc('trips/t2'), ['uid-ali']);
    assert.equal((await db.doc(`trips/t2/${GUESTS}/uid-ali`).get()).exists, false);
  });

  test('a member of another family without the app waits, then follows at their first sign-in', async () => {
    assert.equal(pendingMemberId('m-lou'), 'lou');
    assert.equal(pendingMemberId('uid-lou'), null);
    assert.equal(pendingMemberId('m-'), null);
    // Sam (family of today) is also in f2, where Lou has no account yet.
    await db.doc('members/sam').set({ email: 'sam@example.com' }, { merge: true });
    await db.doc('memberEmails/sam@example.com').set({ memberId: 'sam' });
    await db.doc('familyAccess/sam@example.com').set({ families: ['f2'] });
    await db.doc('families/f2/members/lou').set({ firstName: 'Lou', profile: 'adult' });
    assert.equal(await pendingGuestAllowed({ creatorId: 'sam' }, 'lou', 'f2'), true);
    assert.equal(await pendingGuestAllowed({ creatorId: 'sam' }, 'nobody', 'f2'), false);
    assert.equal(await pendingGuestAllowed({ creatorId: 'sam' }, 'lou', 'racine'), false);
    assert.equal(await pendingGuestAllowed({ creatorId: 'noe' }, 'lou', 'f2'), false);
    await db.doc('trips/t3').set({ creatorId: 'sam', guestUids: ['uid-ali'] });
    await db.doc(`trips/t3/${GUESTS}/m-lou`).set({ name: 'Lou', familyId: 'f2' });
    // Signed in in the family of today: not the family Lou waits in, nothing moves.
    assert.equal(await adoptPendingGuest(db, 'lou', 'uid-lou'), 0);
    assert.equal(await asFamily('f2', () => adoptPendingGuest(db, 'lou', 'uid-lou')), 1);
    assert.deepEqual((await db.doc('trips/t3').get()).get('guestUids'), ['uid-ali', 'uid-lou']);
    assert.deepEqual((await db.doc(`trips/t3/${GUESTS}/uid-lou`).get()).data(), { name: 'Lou', familyId: 'f2' });
    assert.equal((await db.doc(`trips/t3/${GUESTS}/m-lou`).get()).exists, false);
  });

  test('bug 13/12: a waiting line for a member who already has the app there follows at once', async () => {
    await db.doc('families/f2/members/lou').set({ firstName: 'Lou', profile: 'adult', uid: 'uid-lou' });
    await db.doc('families/f2/members/zoe').set({ firstName: 'Zoé', profile: 'adult', uid: null });
    await db.doc('trips/t4').set({ creatorId: 'sam', guestUids: ['uid-ali'] });
    await db.doc(`trips/t4/${GUESTS}/m-lou`).set({ name: 'Lou', familyId: 'f2' });
    await db.doc(`trips/t4/${GUESTS}/m-zoe`).set({ name: 'Zoé', familyId: 'f2' });
    assert.equal(await adoptIfSignedIn(db, db.doc(`trips/t4/${GUESTS}/m-lou`), 'lou', 'f2'), true);
    // Zoé has no account yet: she keeps waiting for her first sign-in.
    assert.equal(await adoptIfSignedIn(db, db.doc(`trips/t4/${GUESTS}/m-zoe`), 'zoe', 'f2'), false);
    assert.deepEqual((await db.doc('trips/t4').get()).get('guestUids'), ['uid-ali', 'uid-lou']);
    assert.deepEqual((await db.doc(`trips/t4/${GUESTS}/uid-lou`).get()).data(), { name: 'Lou', familyId: 'f2' });
    assert.equal((await db.doc(`trips/t4/${GUESTS}/m-lou`).get()).exists, false);
    assert.equal((await db.doc(`trips/t4/${GUESTS}/m-zoe`).get()).exists, true);
    // The same from inside another family (the twin of a trip of f2), for someone of today's family.
    await db.doc('families/f2/trips/t5').set({ creatorId: 'ali', guestUids: [] });
    await db.doc(`families/f2/trips/t5/${GUESTS}/m-noe`).set({ name: 'Noé', familyId: 'racine' });
    assert.equal(await asFamily('f2', () => adoptIfSignedIn(db, db.doc(`families/f2/trips/t5/${GUESTS}/m-noe`), 'noe', 'racine')), true);
    assert.deepEqual((await db.doc('families/f2/trips/t5').get()).get('guestUids'), ['uid-noe']);
  });

  test('inFamilyOf racine leaves the scope of another family', async () => {
    await asFamily('f2', () => inFamilyOf('racine', async () => assert.equal(servedFamily(), null)));
  });
});

describe('audit F4, without the emulator', () => {
  test('the members of a list are read in its own family', async () => {
    const { membersOf } = await import('../src/singleList');
    const app = initializeApp({ projectId: 'demo-familia' }, 'f4');
    const db = adminFirestore(app);
    assert.equal(membersOf(db.doc('giftLists/l1')).path, 'members');
    assert.equal(membersOf(db.doc('families/f2/giftLists/l1')).path, 'families/f2/members');
    await deleteApp(app);
  });
});
