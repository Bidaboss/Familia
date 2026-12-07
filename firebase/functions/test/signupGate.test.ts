// « Verrouiller les inscriptions » (AUDIT-7): who may create an account, against the Firestore
// emulator. Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { familyKey, mayCreateAccount } from '../src/signupGate';

describe('the key of an address', () => {
  test('lower-case and trimmed, as the rules store it', () => {
    assert.equal(familyKey(' Ines.Martin@Example.COM '), 'ines.martin@example.com');
  });

  test('no address, or one that cannot be a document id, has no key', () => {
    assert.equal(familyKey(null), null);
    assert.equal(familyKey(undefined), null);
    assert.equal(familyKey('  '), null);
    assert.equal(familyKey('a/b@example.com'), null);
    assert.equal(familyKey('..'), null);
  });
});

describe('against the emulator', () => {
  const app = initializeApp({ projectId: 'demo-familia' }, 'signup-gate-test');
  const db = getFirestore(app);
  after(() => deleteApp(app));

  beforeEach(async () => {
    await db.recursiveDelete(db.collection('memberEmails'));
    await db.recursiveDelete(db.collection('familyAccess'));
    await db.collection('memberEmails').doc('ines@example.com').set({ memberId: 'ines' });
  });

  test('an invited member creates their account, whatever the casing Google returns', async () => {
    assert.equal(await mayCreateAccount(db, 'ines@example.com', true), true);
    assert.equal(await mayCreateAccount(db, 'Ines@Example.com', true), true);
  });

  test('an address outside the family list is refused', async () => {
    assert.equal(await mayCreateAccount(db, 'stranger@example.com', true), false);
  });

  test('an address not verified by Google is refused, even in the list', async () => {
    assert.equal(await mayCreateAccount(db, 'ines@example.com', false), false);
    assert.equal(await mayCreateAccount(db, 'ines@example.com', undefined), false);
  });

  test('a member of another family only creates their account (plusieurs familles)', async () => {
    await db.collection('familyAccess').doc('nina@example.com').set({ families: ['f2'] });
    await db.collection('familyAccess').doc('gone@example.com').set({ families: [] });
    assert.equal(await mayCreateAccount(db, 'Nina@Example.com', true), true);
    assert.equal(await mayCreateAccount(db, 'nina@example.com', false), false);
    assert.equal(await mayCreateAccount(db, 'gone@example.com', true), false);
  });

  test('no address at all is refused', async () => {
    assert.equal(await mayCreateAccount(db, undefined, true), false);
    assert.equal(await mayCreateAccount(db, '', true), false);
  });

  test('a member removed from the list can no longer create an account', async () => {
    await db.collection('memberEmails').doc('ines@example.com').delete();
    assert.equal(await mayCreateAccount(db, 'ines@example.com', true), false);
  });
});
