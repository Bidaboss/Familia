// Récit 135 rules: custody/config (set by the admin principal, read by every member), custody/secret
// (the iCal address: written by the admin principal, read by nobody), custody/days (the server
// only) and custody/override (« Je suis à… », the member concerned only).
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, serverTimestamp, setDoc, updateDoc } from 'firebase/firestore';
import { ADMIN, ADULT, OTHER_ADULT, SECOND_ADMIN, STRANGER, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

const URL = 'https://calendar.google.com/calendar/ical/abc%40group.calendar.google.com/private-0123456789abcdef/basic.ics';
const config = (over = {}) => ({
  title: 'Enfants Noé', placeWith: 'Village', placeWithout: 'Ville', word: 'papa',
  householdId: 'h1', memberId: ADULT.memberId, updatedAt: serverTimestamp(), ...over,
});
const secret = (url = URL) => ({ url, updatedAt: serverTimestamp() });
const override = (over = {}) => ({ place: 'with', day: '2026-12-01', updatedAt: serverTimestamp(), ...over });

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
});

const withConfig = async () => env.withSecurityRulesDisabled(async (ctx) => {
  const db = ctx.firestore();
  await setDoc(doc(db, 'custody/config'), { ...config(), updatedAt: new Date() });
  await setDoc(doc(db, 'custody/secret'), { url: URL, updatedAt: new Date() });
  await setDoc(doc(db, 'custody/days'), { days: ['2026-12-02'], hasUrl: true, readAt: new Date(), found: 1, error: null });
});

describe('custody/config', () => {
  test('the admin principal sets it, and asks for a read with requestedAt', async () => {
    const ref = doc(as(env, ADMIN), 'custody/config');
    await assertSucceeds(setDoc(ref, config()));
    await assertSucceeds(updateDoc(ref, { requestedAt: serverTimestamp(), updatedAt: serverTimestamp() }));
    await assertSucceeds(updateDoc(ref, { word: 'Noé', updatedAt: serverTimestamp() }));
  });

  test('every member reads it; nobody else writes it', async () => {
    await withConfig();
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), 'custody/config')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'custody/config')));
    for (const who of [ADULT, SECOND_ADMIN]) {
      await assertFails(setDoc(doc(as(env, who), 'custody/config'), config()));
      await assertFails(deleteDoc(doc(as(env, who), 'custody/config')));
    }
  });

  test('its fields are checked', async () => {
    const ref = doc(as(env, ADMIN), 'custody/config');
    await assertFails(setDoc(ref, config({ title: ' ' })));
    await assertFails(setDoc(ref, config({ title: 'x'.repeat(81) })));
    await assertFails(setDoc(ref, config({ word: 'x'.repeat(31) })));
    await assertFails(setDoc(ref, config({ placeWith: '' })));
    await assertFails(setDoc(ref, config({ householdId: 'nope' })));
    await assertFails(setDoc(ref, config({ memberId: 'nope' })));
    await assertFails(setDoc(ref, config({ url: URL })));
    await assertFails(setDoc(ref, config({ requestedAt: new Date('2026-01-01') })));
    await assertFails(setDoc(ref, config({ updatedAt: new Date('2026-01-01') })));
  });
});

describe('custody/secret', () => {
  test('the admin principal writes and removes the address but cannot read it back', async () => {
    const ref = doc(as(env, ADMIN), 'custody/secret');
    await assertSucceeds(setDoc(ref, secret()));
    await assertFails(getDoc(ref));
    await assertSucceeds(deleteDoc(ref));
  });

  test('only a secret address of Google Agenda, and nothing else', async () => {
    const ref = doc(as(env, ADMIN), 'custody/secret');
    await assertFails(setDoc(ref, secret('http://calendar.google.com/calendar/ical/a/basic.ics')));
    await assertFails(setDoc(ref, secret('https://evil.example/calendar/ical/a/basic.ics')));
    await assertFails(setDoc(ref, secret(`https://calendar.google.com/calendar/ical/${'a'.repeat(600)}.ics`)));
    await assertFails(setDoc(ref, { ...secret(), title: 'x' }));
  });

  test('no other member reads, writes or removes it', async () => {
    await withConfig();
    for (const who of [ADULT, OTHER_ADULT, SECOND_ADMIN]) {
      const ref = doc(as(env, who), 'custody/secret');
      await assertFails(getDoc(ref));
      await assertFails(setDoc(ref, secret()));
      await assertFails(deleteDoc(ref));
    }
  });
});

describe('custody/days', () => {
  test('members read what the server wrote; nobody writes it', async () => {
    await withConfig();
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), 'custody/days')));
    for (const who of [ADMIN, ADULT]) {
      await assertFails(setDoc(doc(as(env, who), 'custody/days'), { days: [], hasUrl: false, readAt: null, found: 0, error: null }));
    }
  });
});

describe('custody/override', () => {
  test('the member concerned says where they are, and goes back to the calendar', async () => {
    await withConfig();
    const ref = doc(as(env, ADULT), 'custody/override');
    await assertSucceeds(setDoc(ref, override()));
    await assertSucceeds(setDoc(ref, override({ place: 'without' })));
    await assertSucceeds(getDoc(doc(as(env, OTHER_ADULT), 'custody/override')));
    await assertSucceeds(deleteDoc(ref));
  });

  test('nobody else says it for them; the admin principal may only remove it', async () => {
    await withConfig();
    await assertFails(setDoc(doc(as(env, OTHER_ADULT), 'custody/override'), override()));
    await assertFails(setDoc(doc(as(env, ADMIN), 'custody/override'), override()));
    await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), 'custody/override'), { place: 'with', day: '2026-12-01', updatedAt: new Date() }));
    await assertFails(deleteDoc(doc(as(env, OTHER_ADULT), 'custody/override')));
    await assertSucceeds(deleteDoc(doc(as(env, ADMIN), 'custody/override')));
  });

  test('a place among the two, a real day, and nothing else', async () => {
    await withConfig();
    const ref = doc(as(env, ADULT), 'custody/override');
    await assertFails(setDoc(ref, override({ place: 'Paris' })));
    await assertFails(setDoc(ref, override({ day: '2026-13-01' })));
    await assertFails(setDoc(ref, { ...override(), note: 'x' }));
    await assertFails(setDoc(ref, override({ updatedAt: new Date('2026-01-01') })));
  });

  test('without a configuration nobody writes it', async () => {
    await assertFails(setDoc(doc(as(env, ADULT), 'custody/override'), override()));
  });
});
