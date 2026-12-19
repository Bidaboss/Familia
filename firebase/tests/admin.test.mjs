// Lot 3 rules: admins add, edit and remove members and households. The email index always
// moves in the same batch as the member, so a removed member loses access immediately.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, setDoc, updateDoc, writeBatch } from 'firebase/firestore';
import { ADMIN, ADULT, OTHER_ADULT, SECOND_ADMIN, adultDoc, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); await seed(env); });

const NEW = { memberId: 'new1', email: 'new1@example.com', uid: 'uid-new1' };

function addMember(db, m, data = adultDoc(m)) {
  const batch = writeBatch(db);
  batch.set(doc(db, `members/${m.memberId}`), data);
  if (data.email) batch.set(doc(db, `memberEmails/${data.email}`), { memberId: m.memberId });
  return batch.commit();
}

describe('adding a member', () => {
  test('an admin adds an adult with their email entry in one batch', async () => {
    await assertSucceeds(addMember(as(env, ADMIN), NEW));
    // The new member can now read the family.
    await assertSucceeds(getDoc(doc(as(env, NEW), 'members/admin1')));
  });

  test('a member who is not admin cannot add anyone', async () => {
    await assertFails(addMember(as(env, ADULT), NEW));
  });

  test('a member without its email entry is refused', async () => {
    await assertFails(setDoc(doc(as(env, ADMIN), `members/${NEW.memberId}`), adultDoc(NEW)));
  });

  test('an email entry pointing to another member is refused', async () => {
    const db = as(env, ADMIN);
    const batch = writeBatch(db);
    batch.set(doc(db, `members/${NEW.memberId}`), adultDoc(NEW));
    batch.set(doc(db, `memberEmails/${NEW.email}`), { memberId: 'adult1' });
    await assertFails(batch.commit());
  });

  test('an email entry alone cannot open access to a stranger', async () => {
    await assertFails(setDoc(doc(as(env, ADMIN), 'memberEmails/stranger@example.com'), { memberId: 'adult1' }));
  });

  test('an adult or a child with the app can be prepared without an address, added later', async () => {
    const db = as(env, ADMIN);
    const later = { memberId: 'later1', email: 'later1@example.com', uid: 'uid-later1' };
    await assertSucceeds(addMember(db, later, adultDoc(later, { email: null })));
    // Without an address, nobody can sign in as them.
    await assertFails(getDoc(doc(as(env, later), 'members/admin1')));
    const kid = { memberId: 'kid3' };
    await assertSucceeds(addMember(db, kid, adultDoc(kid, { email: null, profile: 'childWithApp', parentIds: ['adult1'] })));
    // The address is added with its entry, in the same batch, and opens access.
    const batch = writeBatch(db);
    batch.update(doc(db, 'members/later1'), { email: later.email });
    batch.set(doc(db, `memberEmails/${later.email}`), { memberId: 'later1' });
    await assertSucceeds(batch.commit());
    await assertSucceeds(getDoc(doc(as(env, later), 'members/admin1')));
  });

  test('a member who already signed in cannot lose their address', async () => {
    const db = as(env, ADMIN);
    await env.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), `members/${ADULT.memberId}`), { uid: ADULT.uid });
    });
    const batch = writeBatch(db);
    batch.update(doc(db, `members/${ADULT.memberId}`), { email: null });
    batch.delete(doc(db, `memberEmails/${ADULT.email}`));
    await assertFails(batch.commit());
  });

  test('an address added without its entry is refused', async () => {
    const db = as(env, ADMIN);
    const later = { memberId: 'later2' };
    await assertSucceeds(addMember(db, later, adultDoc(later, { email: null })));
    await assertFails(updateDoc(doc(db, 'members/later2'), { email: 'later2@example.com' }));
  });

  test('a child without the app has no email and at least one responsible adult', async () => {
    const db = as(env, ADMIN);
    const child = { memberId: 'kid1' };
    await assertSucceeds(addMember(db, child, adultDoc(child, {
      email: null, profile: 'childWithoutApp', parentIds: ['adult1', 'adult2', 'admin1'],
    })));
    await assertFails(addMember(db, { memberId: 'kid2' }, adultDoc({ memberId: 'kid2' }, {
      email: null, profile: 'childWithoutApp', parentIds: [],
    })));
  });

  test('a child cannot be made admin', async () => {
    const child = { memberId: 'kid3', email: 'kid3@example.com' };
    await assertFails(addMember(as(env, ADMIN), child, adultDoc(child, {
      profile: 'childWithApp', parentIds: ['adult1'], isAdmin: true,
    })));
  });

  test('a new member cannot arrive with a linked account', async () => {
    await assertFails(addMember(as(env, ADMIN), NEW, adultDoc(NEW, { uid: 'someone' })));
  });

  test('an address with capitals is refused, it must be stored lower-case', async () => {
    const m = { memberId: 'new2', email: 'New2@Example.com' };
    await assertFails(addMember(as(env, ADMIN), m));
  });

  test('the household must exist', async () => {
    await assertFails(addMember(as(env, ADMIN), NEW, adultDoc(NEW, { householdId: 'nowhere' })));
  });
});

describe('admins', () => {
  test('an admin names another adult admin', async () => {
    await assertSucceeds(updateDoc(doc(as(env, ADMIN), 'members/adult1'), { isAdmin: true }));
  });

  test('an admin removes the other admin', async () => {
    await assertSucceeds(updateDoc(doc(as(env, ADMIN), 'members/admin2'), { isAdmin: false }));
  });

  test('a chef cannot change their own chef flag, and nobody names the admin principal from the app', async () => {
    await assertFails(updateDoc(doc(as(env, SECOND_ADMIN), 'members/admin2'), { isAdmin: false }));
    await assertFails(setDoc(doc(as(env, ADMIN), 'config/family'), { ownerMemberId: 'adult1' }));
    await assertFails(setDoc(doc(as(env, SECOND_ADMIN), 'config/family'), { ownerMemberId: 'admin2' }));
  });

  test('an admin edits a member but cannot change their linked account', async () => {
    const db = as(env, ADMIN);
    await assertSucceeds(updateDoc(doc(db, 'members/adult1'), { firstName: 'Nouveau prénom' }));
    await assertFails(updateDoc(doc(db, 'members/adult1'), { uid: 'someone' }));
  });
});

describe('removing a member', () => {
  function removeMember(db, m) {
    const batch = writeBatch(db);
    batch.delete(doc(db, `members/${m.memberId}`));
    batch.delete(doc(db, `memberEmails/${m.email}`));
    // The app also removes the photo in the same batch (récit 3 bis).
    batch.delete(doc(db, `memberPhotos/${m.memberId}`));
    return batch.commit();
  }

  test('an admin removes a member and their email entry together, and the person loses access', async () => {
    await assertSucceeds(removeMember(as(env, ADMIN), ADULT));
    await assertFails(getDoc(doc(as(env, ADULT), 'members/admin1')));
  });

  test('removing the member but keeping the email entry is refused', async () => {
    await assertFails(deleteDoc(doc(as(env, ADMIN), 'members/adult1')));
  });

  test('removing the email entry alone is refused while the member still has that address', async () => {
    await assertFails(deleteDoc(doc(as(env, ADMIN), `memberEmails/${ADULT.email}`)));
  });

  test('an admin cannot remove themselves', async () => {
    await assertFails(removeMember(as(env, ADMIN), ADMIN));
  });

  test('a member who is not admin cannot remove anyone', async () => {
    await assertFails(removeMember(as(env, ADULT), OTHER_ADULT));
  });
});

describe('changing an address', () => {
  test('an admin moves the email entry with the address, and the old address loses access', async () => {
    const db = as(env, ADMIN);
    const batch = writeBatch(db);
    batch.update(doc(db, 'members/adult1'), { email: 'adult1.new@example.com' });
    batch.delete(doc(db, `memberEmails/${ADULT.email}`));
    batch.set(doc(db, 'memberEmails/adult1.new@example.com'), { memberId: 'adult1' });
    await assertSucceeds(batch.commit());
    await assertFails(getDoc(doc(as(env, ADULT), 'members/admin1')));
  });

  test('changing the address while keeping the old entry is refused', async () => {
    const db = as(env, ADMIN);
    const batch = writeBatch(db);
    batch.update(doc(db, 'members/adult1'), { email: 'adult1.new@example.com' });
    batch.set(doc(db, 'memberEmails/adult1.new@example.com'), { memberId: 'adult1' });
    await assertFails(batch.commit());
  });
});

describe('households', () => {
  test('the admin principal creates, renames and deletes a household', async () => {
    const db = as(env, ADMIN);
    await assertSucceeds(setDoc(doc(db, 'households/h3'), { name: 'Foyer 3' }));
    await assertSucceeds(updateDoc(doc(db, 'households/h3'), { name: 'Foyer trois' }));
    await assertSucceeds(deleteDoc(doc(db, 'households/h3')));
  });

  test('a member who is not chef cannot create, rename or delete a household', async () => {
    await assertFails(setDoc(doc(as(env, ADULT), 'households/h3'), { name: 'Foyer 3' }));
    await assertFails(updateDoc(doc(as(env, ADULT), 'households/h1'), { name: 'Autre' }));
    await assertFails(deleteDoc(doc(as(env, ADULT), 'households/h1')));
  });
});

// Retour d'essai du 19/12: the admin principal saves the whole member, as the app does. A child
// with several responsible adults, a birth date, a color and a surnom spent the limit of 1000
// expressions, and adding its Google address (or any change) was refused.
describe('a full child saved by the admin principal', () => {
  const KID = { memberId: 'kid5' };
  const kidDoc = (overrides = {}) => adultDoc(KID, {
    email: null, profile: 'childWithApp', birthDate: '2015-03-02', colorIndex: 3, nickname: 'Titi',
    parentIds: ['adult1', 'adult2', 'adult3', 'admin2'], ...overrides,
  });

  async function put(path, data) {
    await env.withSecurityRulesDisabled(async (ctx) => { await setDoc(doc(ctx.firestore(), path), data); });
  }

  test('adding its Google address, with its entry, is accepted', async () => {
    await put('members/kid5', kidDoc());
    const db = as(env, ADMIN);
    const batch = writeBatch(db);
    batch.set(doc(db, 'members/kid5'), kidDoc({ email: 'kid5@example.com' }));
    batch.set(doc(db, 'memberEmails/kid5@example.com'), { memberId: 'kid5' });
    await assertSucceeds(batch.commit());
  });

  test('changing its first name, or its address, is accepted', async () => {
    await put('members/kid5', kidDoc({ email: 'old5@example.com' }));
    await put('memberEmails/old5@example.com', { memberId: 'kid5' });
    const db = as(env, ADMIN);
    await assertSucceeds(setDoc(doc(db, 'members/kid5'), kidDoc({ email: 'old5@example.com', firstName: 'Autre' })));
    const batch = writeBatch(db);
    batch.set(doc(db, 'members/kid5'), kidDoc({ email: 'kid5@example.com' }));
    batch.delete(doc(db, 'memberEmails/old5@example.com'));
    batch.set(doc(db, 'memberEmails/kid5@example.com'), { memberId: 'kid5' });
    await assertSucceeds(batch.commit());
  });

  test('in another family, the address also goes in familyAccess', async () => {
    const F2 = 'families/f2';
    await put('families/f2', { name: 'Famille 2', colorIndex: 5 });
    await put(`${F2}/households/h1`, { name: 'Foyer' });
    for (const m of [ADULT, OTHER_ADULT]) await put(`${F2}/members/${m.memberId}`, adultDoc(m));
    await put(`${F2}/members/kid5`, kidDoc({ parentIds: ['adult1', 'adult2'] }));
    const db = as(env, ADMIN);
    const batch = writeBatch(db);
    batch.set(doc(db, `${F2}/members/kid5`), kidDoc({ parentIds: ['adult1', 'adult2'], email: 'kid5@example.com' }));
    batch.set(doc(db, `${F2}/memberEmails/kid5@example.com`), { memberId: 'kid5' });
    batch.set(doc(db, 'familyAccess/kid5@example.com'), { families: ['f2'] });
    await assertSucceeds(batch.commit());
  });

  test('a responsible adult still only changes its surnom', async () => {
    await put('members/kid5', kidDoc());
    const db = as(env, ADULT);
    await assertSucceeds(updateDoc(doc(db, 'members/kid5'), { nickname: 'Loulou' }));
    await assertFails(updateDoc(doc(db, 'members/kid5'), { firstName: 'Autre' }));
    await assertFails(updateDoc(doc(db, 'members/kid5'), { nickname: 'Loulou2', birthDate: '2015-03-03' }));
  });
});

// SECOND_ADMIN is seeded so the "remove the other admin" case has someone to remove.
void SECOND_ADMIN;
