// Chaque tuile de la gazette prévient la famille (l'admin, 18/12): who hears each tile, once, and
// the résumé of 18 h for « Une fois par jour ». Against the Firestore emulator. Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
import {
  announceDefi, announceEventPhotos, announceRecipe, announceStepWord, announceThisDay, announceWhoIsIt, announceWish,
  announceYearTile, purgeOldTileNotices, tileNotice, TILE_NOTICES,
} from '../src/gazetteTiles';
import { gazetteDigestNotice, sendGazetteDigest } from '../src/gazetteNotices';
import { cappable } from '../src/prefs';
import type { Notice } from '../src/logic';
import type { Sender } from '../src/store';

const NOON = new Date('2026-12-18T11:00:00Z');
const NIGHT = new Date('2026-12-18T22:30:00Z');

describe('the notice of a tile', () => {
  test('rings like a new publication: never capped, follows « Nouvelles publications »', () => {
    const notice = tileNotice({ threadId: 'recipe:r1', title: 'Inès a ajouté une recette', body: 'Tarte' });
    assert.equal(notice.channel, 'comments');
    assert.equal(notice.gazetteThreadId, 'recipe:r1');
    assert.equal(notice.tag, 'gazette:recipe:r1');
    assert.equal(notice.newPost, true);
    assert.equal(notice.direct, undefined);
    assert.equal(cappable(notice), false);
  });

  test('the résumé counts the tiles told to the member, after the publications', () => {
    const tiles = [
      { threadId: 'recipe:r1', title: 'Inès a ajouté une recette', body: 'Tarte', recipientIds: ['noe', 'lou'] },
      { threadId: 'defi:2026-12', title: 'Nouveau défi du mois', body: '', recipientIds: ['noe'] },
    ];
    const posts = [{ id: 'p1', authorId: 'camille', authorName: 'Camille', text: 'Au parc' }];
    assert.equal(gazetteDigestNotice('noe', posts, tiles)?.body, 'Une publication de Camille et 2 autres nouveautés');
    assert.equal(gazetteDigestNotice('lou', posts, tiles)?.body, 'Une publication de Camille et une autre nouveauté');
    const one = gazetteDigestNotice('lou', [], tiles);
    assert.equal(one?.title, 'Inès a ajouté une recette');
    assert.equal(one?.gazetteThreadId, 'recipe:r1');
    assert.equal(one?.postDigest, true);
    assert.equal(gazetteDigestNotice('noe', [], tiles)?.body, '2 nouveautés : Inès a ajouté une recette · Nouveau défi du mois');
    assert.equal(gazetteDigestNotice('camille', [], tiles), null);
  });
});

describe('each tile against the emulator', () => {
  const app = initializeApp({ projectId: 'demo-familia' }, 'gazetteTiles');
  const db = getFirestore(app);
  after(async () => {
    await db.recursiveDelete(db.collection(TILE_NOTICES));
    await deleteApp(app);
  });

  const people = ['camille', 'ines', 'noe', 'jules'];

  function fakeSender() {
    const sent: [string, Notice][] = [];
    const send: Sender = async (token, notice) => {
      sent.push([token, notice]);
      return 'ok';
    };
    return { sent, send };
  }
  const tokens = (sent: [string, Notice][]) => sent.map(([token]) => token).sort();

  beforeEach(async () => {
    for (const c of ['members', 'giftLists', 'events', 'trips', 'defis', 'gazettePosts', 'quietQueue', 'notifyLog', 'burstQueue', TILE_NOTICES]) await db.recursiveDelete(db.collection(c));
    for (const id of people) {
      await db.doc(`members/${id}`).set({ firstName: id === 'ines' ? 'Inès' : id, profile: 'adult', householdId: id === 'jules' ? 'h2' : 'h1', parentIds: [] });
      await db.doc(`members/${id}/devices/phone-${id}`).set({});
    }
    await db.doc('members/nina').set({ firstName: 'Nina', profile: 'childWithoutApp', householdId: 'h1', parentIds: ['camille'] });
    await db.doc('members/nina/devices/phone-nina').set({});
  });

  test('a wish shown to its person rings once a day, never for them nor for an idea', async () => {
    const { sent, send } = fakeSender();
    await db.doc('giftLists/l1').set({ kind: 'wishes', beneficiaryId: 'ines' });
    await db.doc('giftLists/s1').set({ kind: 'surprise', beneficiaryId: 'ines' });
    await announceWish(db, send, 'l1', { title: 'Un vélo', authorId: 'ines', visibleToBeneficiary: true }, NOON);
    assert.deepEqual(tokens(sent), ['phone-camille', 'phone-jules', 'phone-noe']);
    assert.equal(sent[0][1].title, 'Inès a ajouté une envie');
    assert.equal(sent[0][1].body, 'Un vélo');
    assert.equal(sent[0][1].gazetteThreadId, 'wishes:ines:2026-12-18');
    sent.length = 0;
    await announceWish(db, send, 'l1', { title: 'Un livre', authorId: 'ines', visibleToBeneficiary: true }, NOON);
    await announceWish(db, send, 'l1', { title: 'Une idée', authorId: 'camille', visibleToBeneficiary: false }, NOON);
    await announceWish(db, send, 's1', { title: 'Surprise', authorId: 'camille', visibleToBeneficiary: true }, NOON);
    assert.equal(sent.length, 0);
    // The next day, a new tile.
    await announceWish(db, send, 'l1', { title: 'Un livre', authorId: 'camille', visibleToBeneficiary: true }, new Date('2026-12-19T11:00:00Z'));
    assert.deepEqual(tokens(sent), ['phone-jules', 'phone-noe']);
  });

  test('a recipe and a « Qui est-ce ? »: everyone with the app but the author', async () => {
    const { sent, send } = fakeSender();
    await announceRecipe(db, send, 'r1', { title: 'Tarte aux pommes', authorId: 'ines', authorName: 'Inès' }, NOON);
    assert.deepEqual(tokens(sent), ['phone-camille', 'phone-jules', 'phone-noe']);
    assert.equal(sent[0][1].title, 'Inès a ajouté une recette');
    sent.length = 0;
    await announceRecipe(db, send, 'r1', { title: 'Tarte aux pommes', authorId: 'ines', authorName: 'Inès' }, NOON);
    assert.equal(sent.length, 0);
    await announceWhoIsIt(db, send, 'w1', { authorId: 'noe', authorName: 'Noé' }, NOON);
    assert.deepEqual(tokens(sent), ['phone-camille', 'phone-ines', 'phone-jules']);
    assert.equal(sent[0][1].title, 'Noé lance un « Qui est-ce ? »');
    assert.equal(sent[0][1].gazetteThreadId, 'whoisit:w1');
  });

  test('photos of an event: who it concerns, once an album and a day', async () => {
    const { sent, send } = fakeSender();
    await db.doc('events/e1').set({ title: 'Raclette', date: '2026-12-20', targetType: 'household', householdId: 'h1', authorId: 'camille' });
    await announceEventPhotos(db, send, 'e1', 'ines', NOON);
    // Jules is of another household: the event is not his.
    assert.deepEqual(tokens(sent), ['phone-camille', 'phone-noe']);
    assert.equal(sent[0][1].title, 'Inès a ajouté des photos');
    assert.equal(sent[0][1].body, 'Album : Raclette');
    assert.equal(sent[0][1].gazetteThreadId, 'album:events:e1:2026-12-18');
    sent.length = 0;
    await announceEventPhotos(db, send, 'e1', 'noe', NOON);
    assert.equal(sent.length, 0);
  });

  test('the word of a step: those who read the trip only', async () => {
    const { sent, send } = fakeSender();
    await db.doc('trips/t1').set({ title: 'Lisbonne', readerIds: ['camille', 'jules', 'nina'] });
    await announceStepWord(db, send, 't1', 's1', { text: 'Quelle vue !', authorId: 'camille', authorName: 'Camille' }, NOON);
    assert.deepEqual(tokens(sent), ['phone-jules']);
    assert.equal(sent[0][1].title, 'Lisbonne : le mot de l\'étape');
    assert.equal(sent[0][1].body, 'Camille : Quelle vue !');
  });

  test('the défi, « Notre année » and « Image du jour »: the whole family, the night waits for 8 h', async () => {
    const { sent, send } = fakeSender();
    await db.doc('defis/2026-12').set({ title: 'Le mois de Noël', emoji: '🎄', sentence: 'Montrez Noël chez vous.' });
    await announceDefi(db, send, '2026-12', NOON);
    assert.deepEqual(tokens(sent), people.map((id) => `phone-${id}`).sort());
    assert.equal(sent[0][1].title, 'Nouveau défi du mois : Le mois de Noël 🎄');
    sent.length = 0;
    await announceYearTile(db, send, 2026, NOON);
    assert.equal(sent.length, 4);
    assert.equal(sent[0][1].gazetteThreadId, 'year:2026');
    sent.length = 0;
    await announceThisDay(db, send, '2026-12-19', 'Un phare en Bretagne', NIGHT);
    assert.equal(sent.length, 0);
    const held = await db.doc('quietQueue/camille').get();
    assert.equal((held.get('items') as Notice[])[0].title, 'L\'image du jour');
  });

  test('« Une fois par jour »: no ring, the tile comes in the résumé of 18 h; old tiles go', async () => {
    const { sent, send } = fakeSender();
    await db.doc('members/noe/settings/notifications').set({ newPosts: 'daily' });
    await announceRecipe(db, send, 'r1', { title: 'Tarte', authorId: 'ines', authorName: 'Inès' }, NOON);
    assert.deepEqual(tokens(sent), ['phone-camille', 'phone-jules']);
    sent.length = 0;
    await sendGazetteDigest(db, send, new Date('2026-12-18T17:00:20Z'));
    assert.deepEqual(sent.map(([token, n]) => [token, n.title, n.gazetteThreadId]), [['phone-noe', 'Inès a ajouté une recette', 'recipe:r1']]);
    await db.collection(TILE_NOTICES).doc('old').set({ at: Timestamp.fromDate(new Date('2026-12-10T10:00:00Z')), threadId: 'x', title: 'x', body: '', recipientIds: [] });
    assert.equal(await purgeOldTileNotices(db, NOON), 1);
    assert.equal((await db.collection(TILE_NOTICES).get()).size, 1);
  });
});
