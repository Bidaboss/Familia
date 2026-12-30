// Plusieurs familles (récit 145): the family of today stays at the root, every other family keeps
// the same collections under families/{fid}. Règle de l'admin (06/12): what a member publishes stays
// in the family where it was published. These tests check that nothing crosses from one family to
// the other, in either direction, and that a member of both reads each in its own place.
// Fictional families of helpers.mjs at the root; family f2: adult2 (also at the root), adult9 and
// kid9 (only in f2), household h9.
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { Bytes, collection, collectionGroup, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, writeBatch } from 'firebase/firestore';
import { ADMIN, ADULT, OTHER_ADULT, SECOND_ADMIN, STRANGER, adultDoc, as, createEnv, seed } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });

const F2 = 'families/f2';
// Only in family f2.
const ONLY_F2 = { memberId: 'adult9', email: 'adult9@example.com', uid: 'uid-adult9' };

function post(by, overrides = {}) {
  return { authorId: by.memberId, authorName: by.memberId, text: 'Bonjour', photoIds: [], mentionIds: [], createdAt: serverTimestamp(), ...overrides };
}

function event(by, overrides = {}) {
  return {
    title: 'Repas', date: '2027-01-10', time: null, place: null, note: null,
    targetType: 'family', targetMemberId: null, householdId: null,
    authorId: by.memberId, authorName: by.memberId, createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    ...overrides,
  };
}

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env);
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'families/racine'), { name: 'Famille 1', colorIndex: 0 });
    await setDoc(doc(db, 'families/f2'), { name: 'Famille 2', colorIndex: 5 });
    await setDoc(doc(db, `${F2}/households/h9`), { name: 'Foyer 9' });
    for (const m of [OTHER_ADULT, ONLY_F2]) {
      await setDoc(doc(db, `${F2}/memberEmails/${m.email}`), { memberId: m.memberId });
      await setDoc(doc(db, `${F2}/members/${m.memberId}`), adultDoc(m, { householdId: 'h9' }));
      await setDoc(doc(db, `familyAccess/${m.email}`), { families: ['f2'] });
    }
    await setDoc(doc(db, 'gazettePosts/root1'), { ...post(ADULT), createdAt: new Date(0) });
    await setDoc(doc(db, `${F2}/gazettePosts/f2p1`), { ...post(ONLY_F2), createdAt: new Date(0) });
    await setDoc(doc(db, 'events/e1'), { ...event(ADULT), createdAt: new Date(0), updatedAt: new Date(0) });
    await setDoc(doc(db, `${F2}/events/e9`), { ...event(ONLY_F2), createdAt: new Date(0), updatedAt: new Date(0) });
  });
});

describe('a member of one family never reads the other (non-fuite)', () => {
  test('a member of the root family reads nothing of family f2', async () => {
    const db = as(env, ADULT);
    await assertSucceeds(getDocs(collection(db, 'gazettePosts')));
    await assertFails(getDocs(collection(db, `${F2}/gazettePosts`)));
    await assertFails(getDoc(doc(db, `${F2}/gazettePosts/f2p1`)));
    await assertFails(getDocs(collection(db, `${F2}/members`)));
    await assertFails(getDocs(collection(db, `${F2}/events`)));
    await assertFails(getDoc(doc(db, `${F2}/events/e9`)));
    await assertFails(getDoc(doc(db, 'families/f2')));
    await assertFails(getDoc(doc(db, `familyAccess/${ONLY_F2.email}`)));
  });

  test('« Qui est-ce ? » with faces: the author of one family reads nothing of the other, even with the same id', async () => {
    const inThreeDays = new Date(Date.now() + 3 * 24 * 60 * 60 * 1000);
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      for (const [root, author, guesser] of [['', ADULT, OTHER_ADULT], [`${F2}/`, ONLY_F2, OTHER_ADULT]]) {
        const photo = `${root}whoIsIt/w1`;
        await setDoc(doc(db, photo), {
          authorId: author.memberId, authorName: author.memberId, hint: '', createdAt: new Date(0),
          revealAt: inThreeDays, revealEarly: true, faces: [{ x: 0.5, y: 0.5 }],
        });
        await setDoc(doc(db, `${photo}/answer/main`), { who: 'Mamie Jeanne', year: null, names: ['Mamie Jeanne'], people: [''] });
        await setDoc(doc(db, `${photo}/answer/verdicts`), { verdicts: {} });
        await setDoc(doc(db, `${photo}/guesses/${guesser.memberId}`), {
          who: 'Papi', year: null, name: guesser.memberId, names: ['Papi'], people: [''], createdAt: new Date(0),
        });
      }
    });
    for (const [mine, other, who] of [['', `${F2}/`, ADULT], [`${F2}/`, '', ONLY_F2]]) {
      const db = as(env, who);
      for (const path of ['answer/main', 'answer/verdicts', 'guesses/adult2']) {
        await assertSucceeds(getDoc(doc(db, `${mine}whoIsIt/w1/${path}`)));
        await assertFails(getDoc(doc(db, `${other}whoIsIt/w1/${path}`)));
      }
      await assertFails(getDocs(collection(db, `${other}whoIsIt/w1/guesses`)));
      await assertFails(setDoc(doc(db, `${other}whoIsIt/w1/answer/verdicts`), { verdicts: {} }));
    }
  });

  test('a member of family f2 only reads nothing of the root family', async () => {
    const db = as(env, ONLY_F2);
    await assertSucceeds(getDocs(collection(db, `${F2}/gazettePosts`)));
    await assertSucceeds(getDocs(collection(db, `${F2}/members`)));
    await assertSucceeds(getDoc(doc(db, `${F2}/events/e9`)));
    await assertSucceeds(getDoc(doc(db, 'families/f2')));
    await assertFails(getDocs(collection(db, 'gazettePosts')));
    await assertFails(getDoc(doc(db, 'gazettePosts/root1')));
    await assertFails(getDocs(collection(db, 'members')));
    await assertFails(getDocs(collection(db, 'events')));
    await assertFails(getDoc(doc(db, 'families/racine')));
  });

  test('a member of family f2 only writes nothing in the root family', async () => {
    const db = as(env, ONLY_F2);
    await assertFails(setDoc(doc(db, 'gazettePosts/x'), post(ONLY_F2)));
    await assertFails(setDoc(doc(db, 'events/x'), event(ONLY_F2)));
    await assertSucceeds(setDoc(doc(db, `${F2}/gazettePosts/x`), post(ONLY_F2)));
    await assertSucceeds(setDoc(doc(db, `${F2}/events/x`), event(ONLY_F2)));
  });

  test('a member of the root family writes nothing in family f2', async () => {
    const db = as(env, ADULT);
    await assertFails(setDoc(doc(db, `${F2}/gazettePosts/x`), post(ADULT)));
    await assertFails(setDoc(doc(db, `${F2}/events/x`), event(ADULT)));
  });

  test('no group query reaches into another family, whoever asks', async () => {
    // A future rule must never open a collectionGroup query across the families by mistake.
    for (const who of [ADULT, ONLY_F2]) {
      const db = as(env, who);
      for (const name of ['gazettePosts', 'events', 'members', 'steps', 'reminders', 'votes', 'bring', 'rsvps']) {
        await assertFails(getDocs(collectionGroup(db, name)));
      }
    }
  });

  test('the list « À apporter » of an event stays in its family (récit 155)', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      await setDoc(doc(db, `${F2}/bringLists/e9`), { date: '2027-01-10', lines: 1, taken: 0, firstAt: new Date(0) });
      await setDoc(doc(db, `${F2}/events/e9/bring/b9`), {
        label: 'Le pain', authorId: ONLY_F2.memberId, takerId: null, takerName: null, createdAt: new Date(0), updatedAt: new Date(0),
      });
      await setDoc(doc(db, 'bringLists/e1'), { date: '2027-01-10', lines: 1, taken: 0, firstAt: new Date(0) });
    });
    await assertFails(getDoc(doc(as(env, ADULT), `${F2}/bringLists/e9`)));
    await assertFails(getDocs(collection(as(env, ADULT), `${F2}/bringLists`)));
    await assertFails(getDoc(doc(as(env, ADULT), `${F2}/events/e9/bring/b9`)));
    await assertFails(getDoc(doc(as(env, ONLY_F2), 'bringLists/e1')));
    await assertFails(getDocs(collection(as(env, ONLY_F2), 'bringLists')));
    await assertSucceeds(getDoc(doc(as(env, ONLY_F2), `${F2}/bringLists/e9`)));
    await assertSucceeds(getDocs(collection(as(env, OTHER_ADULT), `${F2}/bringLists`)));
    await assertFails(getDocs(collectionGroup(as(env, ONLY_F2), 'bringLists')));
  });

  test("« L'histoire sans fin » stays in its family (récit 158)", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      await setDoc(doc(db, `${F2}/tales/t9`), { status: 'open', count: 1, last: 'Il était une fois', startedAt: new Date(0), revealAt: new Date(0) });
      await setDoc(doc(db, `${F2}/tales/t9/mine/${ONLY_F2.memberId}`), { started: true, lastAt: 1, skipped: false });
      await setDoc(doc(db, 'tales/t1'), { status: 'open', count: 1, last: 'Un matin', startedAt: new Date(0), revealAt: new Date(0) });
    });
    await assertFails(getDoc(doc(as(env, ADULT), `${F2}/tales/t9`)));
    await assertFails(getDocs(collection(as(env, ADULT), `${F2}/tales`)));
    await assertFails(getDoc(doc(as(env, ONLY_F2), 'tales/t1')));
    await assertFails(getDocs(collection(as(env, ONLY_F2), 'tales')));
    await assertSucceeds(getDoc(doc(as(env, ONLY_F2), `${F2}/tales/t9`)));
    await assertSucceeds(getDoc(doc(as(env, ONLY_F2), `${F2}/tales/t9/mine/${ONLY_F2.memberId}`)));
    await assertFails(getDoc(doc(as(env, OTHER_ADULT), `${F2}/tales/t9/mine/${ONLY_F2.memberId}`)));
    await assertFails(getDocs(collectionGroup(as(env, ONLY_F2), 'tales')));
    await assertFails(getDocs(collectionGroup(as(env, ONLY_F2), 'mine')));
  });

  test('a stranger reads neither family', async () => {
    const db = as(env, STRANGER);
    await assertFails(getDocs(collection(db, 'gazettePosts')));
    await assertFails(getDocs(collection(db, `${F2}/gazettePosts`)));
  });
});

describe('a member of both families', () => {
  test('reads each family in its own place, and publishes in the one they choose', async () => {
    const db = as(env, OTHER_ADULT);
    await assertSucceeds(getDocs(collection(db, 'gazettePosts')));
    await assertSucceeds(getDocs(collection(db, `${F2}/gazettePosts`)));
    await assertSucceeds(setDoc(doc(db, 'gazettePosts/a'), post(OTHER_ADULT)));
    await assertSucceeds(setDoc(doc(db, `${F2}/gazettePosts/b`), post(OTHER_ADULT)));
    await assertSucceeds(getDoc(doc(db, 'families/racine')));
    await assertSucceeds(getDoc(doc(db, 'families/f2')));
    await assertSucceeds(getDoc(doc(db, `familyAccess/${OTHER_ADULT.email}`)));
  });

  test('what they publish in family f2 stays there: a member of the root family only does not see it', async () => {
    await assertSucceeds(setDoc(doc(as(env, OTHER_ADULT), `${F2}/gazettePosts/b`), post(OTHER_ADULT)));
    await assertFails(getDoc(doc(as(env, ADULT), `${F2}/gazettePosts/b`)));
    await assertSucceeds(getDoc(doc(as(env, ONLY_F2), `${F2}/gazettePosts/b`)));
  });

  test('an event of family f2 names a household of family f2 only', async () => {
    const db = as(env, OTHER_ADULT);
    await assertSucceeds(setDoc(doc(db, `${F2}/events/h`), event(OTHER_ADULT, { targetType: 'household', householdId: 'h9' })));
    // h1 is a household of the root family, unknown in f2.
    await assertFails(setDoc(doc(db, `${F2}/events/h2`), event(OTHER_ADULT, { targetType: 'household', householdId: 'h1' })));
  });
});

describe('what every family shares', () => {
  test('a member of any family reads the version of the app, a stranger does not', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => { await setDoc(doc(ctx.firestore(), 'config/app'), { latestVersionCode: 1 }); });
    await assertSucceeds(getDoc(doc(as(env, ONLY_F2), 'config/app')));
    await assertSucceeds(getDoc(doc(as(env, ADULT), 'config/app')));
    await assertFails(getDoc(doc(as(env, STRANGER), 'config/app')));
  });

  test('a member of family f2 only finds their families at sign-in, and nobody else\'s', async () => {
    await assertSucceeds(getDoc(doc(as(env, ONLY_F2), `familyAccess/${ONLY_F2.email}`)));
    await assertFails(getDoc(doc(as(env, ONLY_F2), `familyAccess/${OTHER_ADULT.email}`)));
    await assertSucceeds(getDoc(doc(as(env, ONLY_F2), `memberEmails/${ONLY_F2.email}`)));
  });
});

describe('only the admin principal administers the families (carte 169)', () => {
  test('lists the families and names the family of today (écran Familles)', async () => {
    const db = as(env, ADMIN);
    await assertSucceeds(getDocs(collection(db, 'families')));
    await assertSucceeds(setDoc(doc(db, 'families/racine'), { name: 'Famille 1 bis', colorIndex: 3 }, { merge: true }));
    await assertFails(getDocs(collection(as(env, ADULT), 'families')));
    await assertFails(getDocs(collection(as(env, ONLY_F2), 'families')));
  });

  test('the admin principal creates a family with their own card, phone, surname and photo (as the app)', async () => {
    const db = as(env, ADMIN);
    await assertSucceeds(setDoc(doc(db, 'families/f4'), { name: 'Famille 4', colorIndex: 1, createdAt: serverTimestamp() }));
    await assertSucceeds(setDoc(doc(db, 'families/f4/households/h1'), { name: 'Foyer' }));
    const batch = writeBatch(db);
    batch.set(doc(db, `families/f4/members/${ADMIN.memberId}`), adultDoc(ADMIN, { householdId: 'h1', isAdmin: true, phone: '0600000000', nickname: 'Papa' }));
    batch.set(doc(db, `families/f4/memberEmails/${ADMIN.email}`), { memberId: ADMIN.memberId });
    batch.set(doc(db, `familyAccess/${ADMIN.email}`), { families: ['f4'] }, { merge: true });
    await assertSucceeds(batch.commit());
    await assertSucceeds(setDoc(doc(db, `families/f4/memberPhotos/${ADMIN.memberId}`), { jpeg: Bytes.fromUint8Array(new Uint8Array([1, 2, 3])), updatedAt: serverTimestamp() }));
    await assertSucceeds(getDoc(doc(db, `families/f4/memberPhotos/${ADMIN.memberId}`)));
    await assertFails(getDoc(doc(as(env, ADULT), `families/f4/memberPhotos/${ADMIN.memberId}`)));
  });

  test('an empty family is deleted by the admin principal: its card and the access (carte 168)', async () => {
    const db = as(env, ADMIN);
    await assertSucceeds(setDoc(doc(db, 'families/f5'), { name: 'Famille 5', colorIndex: 1, createdAt: serverTimestamp() }));
    await assertSucceeds(setDoc(doc(db, 'families/f5/households/h1'), { name: 'Foyer' }));
    const create = writeBatch(db);
    create.set(doc(db, `families/f5/members/${ADMIN.memberId}`), adultDoc(ADMIN, { householdId: 'h1', isAdmin: true }));
    create.set(doc(db, `families/f5/memberEmails/${ADMIN.email}`), { memberId: ADMIN.memberId });
    create.set(doc(db, `familyAccess/${ADMIN.email}`), { families: ['f5'] }, { merge: true });
    await assertSucceeds(create.commit());
    // Only its card and the access go: what is left inside is out of reach, and comes back if the card is made again.
    await assertFails(deleteDoc(doc(as(env, ADULT), 'families/f5')));
    await assertSucceeds(setDoc(doc(db, `familyAccess/${ADMIN.email}`), { families: [] }, { merge: true }));
    await assertSucceeds(deleteDoc(doc(db, 'families/f5')));
  });

  test('creates a family, its household, a member and their access in one batch', async () => {
    const db = as(env, ADMIN);
    await assertSucceeds(setDoc(doc(db, 'families/f3'), { name: 'Famille 3', colorIndex: 2 }));
    await assertSucceeds(setDoc(doc(db, 'families/f3/households/h1'), { name: 'Foyer' }));
    const batch = writeBatch(db);
    batch.set(doc(db, 'families/f3/members/new1'), adultDoc({ memberId: 'new1', email: 'new1@example.com' }));
    batch.set(doc(db, 'families/f3/memberEmails/new1@example.com'), { memberId: 'new1' });
    batch.set(doc(db, 'familyAccess/new1@example.com'), { families: ['f3'] });
    await assertSucceeds(batch.commit());
    // Its member then reads family f3, and only family f3.
    const newcomer = as(env, { uid: 'uid-new1', email: 'new1@example.com' });
    await assertSucceeds(getDoc(doc(newcomer, 'families/f3')));
    await assertSucceeds(getDocs(collection(newcomer, 'families/f3/members')));
    await assertFails(getDocs(collection(newcomer, 'members')));
    await assertFails(getDocs(collection(newcomer, `${F2}/members`)));
  });

  test('nobody else creates a family, a member of a family or an access', async () => {
    for (const who of [ADULT, OTHER_ADULT, ONLY_F2]) {
      const db = as(env, who);
      await assertFails(setDoc(doc(db, 'families/f4'), { name: 'Famille 4', colorIndex: 2 }));
      await assertFails(setDoc(doc(db, `${F2}/households/h8`), { name: 'Foyer' }));
      await assertFails(setDoc(doc(db, `${F2}/members/zz`), adultDoc({ memberId: 'zz', email: null }, { householdId: 'h9' })));
      await assertFails(setDoc(doc(db, `familyAccess/${who.email}`), { families: ['f2', 'f4'] }));
    }
  });

  test('the family of today is never deleted, another one only by the admin principal', async () => {
    await assertFails(deleteDoc(doc(as(env, ADMIN), 'families/racine')));
    await assertFails(deleteDoc(doc(as(env, OTHER_ADULT), 'families/f2')));
    await assertSucceeds(deleteDoc(doc(as(env, ADMIN), 'families/f2')));
  });
});

describe('deeper paths never borrow the rules of a family', () => {
  test('a members folder under another document is not a family member list', async () => {
    const db = as(env, ADULT);
    await assertFails(getDoc(doc(db, 'gazettePosts/root1/members/adult1')));
    await assertFails(setDoc(doc(db, 'events/e1/members/adult1'), adultDoc(ADULT)));
  });
});

// DEV-1 (17/12): every chef de famille edits the whole tree, but only the tree of their own family.
describe('the family tree of each family stays in it (DEV-1)', () => {
  const kin = (by, householdId) => ({ firstName: 'Jeanne', living: true, householdId, updatedBy: by.memberId, updatedAt: serverTimestamp() });

  test('a chef of family f2 edits its tree, never the root one; a root chef never edits f2', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `${F2}/members/adult9`), adultDoc(ONLY_F2, { householdId: 'h9', isAdmin: true }));
    });
    const chefF2 = as(env, ONLY_F2);
    await assertSucceeds(setDoc(doc(chefF2, `${F2}/kin/k9`), kin(ONLY_F2, 'h9')));
    await assertFails(setDoc(doc(chefF2, 'kin/k9'), kin(ONLY_F2, 'h1')));
    const rootChef = as(env, SECOND_ADMIN);
    await assertSucceeds(setDoc(doc(rootChef, 'kin/k1'), kin(SECOND_ADMIN, 'h2')));
    await assertFails(setDoc(doc(rootChef, `${F2}/kin/k2`), kin(SECOND_ADMIN, 'h9')));
    await assertFails(setDoc(doc(rootChef, 'kin/k3'), kin(SECOND_ADMIN, 'h9')));
    await assertFails(deleteDoc(doc(rootChef, `${F2}/kin/k9`)));
    // A member of both families, chef nowhere, edits neither tree.
    const both = as(env, OTHER_ADULT);
    await assertFails(setDoc(doc(both, `${F2}/kin/k4`), kin(OTHER_ADULT, 'h9')));
    await assertFails(setDoc(doc(both, 'kin/k4'), kin(OTHER_ADULT, 'h2')));
  });
});
