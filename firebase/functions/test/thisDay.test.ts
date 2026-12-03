// « Image du jour » et « Ce jour-là » (récit 139): the feed of the French Wikipedia read once a day,
// one document per date. Runs against the Firestore emulator. Fictional data only, no network.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { createServer } from 'node:http';
import type { AddressInfo } from 'node:net';
import {
  eventsPageUrl, feedUrl, fetchFeed, fileTitle, isSad, MAX_FEED_BYTES, pickEvents, plain, purgeOldDays, readThisDay, THIS_DAY, thisDayFrom, thumbnailAt, wikimediaUrl, type FeedFetcher,
} from '../src/thisDay';

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');

const app = initializeApp({ projectId: 'demo-familia' }, 'this-day-test');
const db = getFirestore(app);
after(() => deleteApp(app));

// 2 December 2026, 7 h 30 in Paris (6 h 30 UTC).
const MORNING = new Date('2026-12-02T06:30:00Z');

/** A feed shaped like the featured feed of Wikipedia (fields kept short). */
function feed(overrides: Record<string, unknown> = {}) {
  return {
    tfa: { title: 'Article' },
    image: {
      title: 'Fichier:Lac de montagne.jpg',
      thumbnail: { source: 'https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Lac_de_montagne.jpg/640px-Lac_de_montagne.jpg', width: 640, height: 427 },
      image: { source: 'https://upload.wikimedia.org/wikipedia/commons/a/ab/Lac_de_montagne.jpg', width: 4000, height: 2667 },
      file_page: 'https://commons.wikimedia.org/wiki/File:Lac_de_montagne.jpg',
      artist: { html: '<a href="//commons.wikimedia.org/wiki/User:Exemple">Jean&nbsp;Exemple</a>', text: 'Jean Exemple' },
      credit: { html: 'Travail personnel', text: 'Travail personnel' },
      license: { type: 'CC BY-SA 4.0', code: 'cc-by-sa-4.0', url: 'https://creativecommons.org/licenses/by-sa/4.0' },
      description: { html: 'Un <b>lac</b> au lever du jour.', text: 'Un lac au lever du jour.', lang: 'fr' },
    },
    onthisday: [
      { text: 'Fin de la guerre.', year: 1918, pages: [] },
      { text: 'Sacre de Napoléon.', year: 1804, pages: [] },
      { text: 'Lancement d’une sonde.', year: 1995, pages: [] },
      { text: 'Bataille d’Austerlitz.', year: 1805, pages: [] },
      { text: 'Premier vol.', year: 1942, pages: [] },
    ],
    ...overrides,
  };
}

beforeEach(async () => {
  await db.recursiveDelete(db.collection(THIS_DAY));
});

describe('the feed made into a card', () => {
  test('the address of the feed and of the page of the date', () => {
    assert.equal(feedUrl('2026-12-02'), 'https://fr.wikipedia.org/api/rest_v1/feed/featured/2026/12/02');
    assert.equal(eventsPageUrl('2026-12-02'), 'https://fr.wikipedia.org/wiki/2_d%C3%A9cembre');
    assert.equal(eventsPageUrl('2026-05-01'), 'https://fr.wikipedia.org/wiki/1er_mai');
  });

  test('the image at 1 280 px, its caption, its credit and its page', () => {
    const day = thisDayFrom(feed(), '2026-12-02');
    assert.ok(day);
    assert.equal(day.imageUrl, 'https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Lac_de_montagne.jpg/1280px-Lac_de_montagne.jpg');
    assert.equal(day.caption, 'Un lac au lever du jour.');
    assert.equal(day.imageWidth, 4000);
    assert.equal(day.imageHeight, 2667);
    assert.equal(day.author, 'Jean Exemple');
    assert.equal(day.license, 'CC BY-SA 4.0');
    assert.equal(day.licenseUrl, 'https://creativecommons.org/licenses/by-sa/4.0');
    assert.equal(day.pageUrl, 'https://commons.wikimedia.org/wiki/File:Lac_de_montagne.jpg');
    assert.equal(day.source, 'wikipedia-fr');
  });

  test('three events spread from the oldest to the most recent', () => {
    const day = thisDayFrom(feed(), '2026-12-02');
    assert.deepEqual(day?.events, [
      { year: 1804, text: 'Sacre de Napoléon.' },
      { year: 1942, text: 'Premier vol.' },
      { year: 1995, text: 'Lancement d’une sonde.' },
    ]);
    assert.deepEqual(pickEvents([{ text: 'Seul', year: 2000 }, { text: '', year: 2001 }, { year: 2002 }, 'x'], 3), [{ year: 2000, text: 'Seul' }]);
  });

  test('a war, an attack, a disaster or deaths are left out: the children see the card', () => {
    for (const sad of ['Fin de la guerre.', 'Bataille d’Austerlitz.', 'Un attentat à Paris.', 'Séisme au Japon.', 'Les émeutes de 1968.', 'Trois morts dans un naufrage.']) {
      assert.equal(isSad(sad), true, sad);
    }
    for (const fine of ['Sacre de Napoléon.', 'Premier vol.', 'Ouverture du musée du Louvre.', 'Naissance de Mozart.']) {
      assert.equal(isSad(fine), false, fine);
    }
  });

  test('a small image is taken whole, never enlarged', () => {
    const small = 'https://upload.wikimedia.org/wikipedia/commons/a/ab/Petit.png';
    assert.equal(thumbnailAt('https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Petit.png/640px-Petit.png', small, 900, 1280), small);
  });

  test('a caption in another language gives way to the caption of the file in French', () => {
    const f = feed();
    f.image.description = { html: 'A lake.', text: 'A lake.', lang: 'en' };
    (f.image as Record<string, unknown>).structured = { captions: { fr: 'Un lac de montagne', en: 'A lake' } };
    assert.equal(thisDayFrom(f, '2026-12-02')?.caption, 'Un lac de montagne');
  });

  test('without a caption in French, the name of the file, never an empty text', () => {
    const f = feed();
    f.image.description = { html: 'A lake.', text: 'A lake.', lang: 'en' };
    assert.equal(thisDayFrom(f, '2026-12-02')?.caption, 'Lac de montagne');
    assert.equal(fileTitle('File:Vue_du_port.de.Marseille.JPEG'), 'Vue du port.de.Marseille');
    assert.equal(fileTitle('Fichier:.jpg'), null);
  });

  test('an address outside Wikimedia is never kept', () => {
    const f = feed();
    f.image.thumbnail.source = 'https://example.com/640px-x.jpg';
    f.image.image.source = 'http://upload.wikimedia.org/x.jpg';
    f.image.file_page = 'https://example.com/page';
    const day = thisDayFrom(f, '2026-12-02');
    assert.equal(day?.imageUrl, null);
    assert.equal(day?.pageUrl, null);
    assert.equal(day?.author, null);
    assert.equal(wikimediaUrl('//upload.wikimedia.org/a.jpg', ['upload.wikimedia.org']), 'https://upload.wikimedia.org/a.jpg');
  });

  test('no image and no event: no card', () => {
    assert.equal(thisDayFrom(feed({ image: undefined, onthisday: [] }), '2026-12-02'), null);
    assert.equal(thisDayFrom('oops', '2026-12-02'), null);
  });

  test('the texts lose their tags and are cut', () => {
    assert.equal(plain('<b>Un</b>&nbsp;lac  &amp; un\nmont', 100), 'Un lac & un mont');
    assert.equal(plain('abcdef', 4), 'abc…');
    assert.equal(plain('   ', 10), null);
  });
});

describe('once a day, in arrivalReminder', () => {
  test('from 6 h, the day is written once, then only read', async () => {
    let calls = 0;
    const fetcher: FeedFetcher = async (url) => { calls++; assert.equal(url, feedUrl('2026-12-02')); return feed(); };
    const written = await readThisDay(db, fetcher, MORNING);
    assert.equal(written?.day, '2026-12-02');
    const doc = await db.collection(THIS_DAY).doc('2026-12-02').get();
    assert.equal(doc.get('imageUrl'), written?.imageUrl);
    assert.equal(doc.get('events').length, 3);
    assert.ok(doc.get('createdAt'));
    assert.equal(await readThisDay(db, fetcher, new Date('2026-12-02T07:00:00Z')), null);
    assert.equal(calls, 1);
  });

  test('before 6 h in Paris, nothing is read', async () => {
    let calls = 0;
    assert.equal(await readThisDay(db, async () => { calls++; return feed(); }, new Date('2026-12-02T04:30:00Z')), null);
    assert.equal(calls, 0);
  });

  test('Wikimedia does not answer: nothing written, tried again at the next run', async () => {
    assert.equal(await readThisDay(db, async () => { throw new Error('feed 503'); }, MORNING), null);
    assert.equal((await db.collection(THIS_DAY).doc('2026-12-02').get()).exists, false);
    assert.equal((await readThisDay(db, async () => feed(), new Date('2026-12-02T07:00:00Z')))?.day, '2026-12-02');
  });

  test('a day without answer leaves no card, and the day before is never written again', async () => {
    await readThisDay(db, async () => feed(), new Date('2026-12-01T08:00:00Z'));
    assert.equal(await readThisDay(db, async () => { throw new Error('down'); }, MORNING), null);
    const days = (await db.collection(THIS_DAY).get()).docs.map((d) => d.id);
    assert.deepEqual(days, ['2026-12-01']);
  });

  test('a day older than 30 days goes with the next day written, the 30 last stay', async () => {
    for (const day of ['2026-10-01', '2026-11-01', '2026-11-02', '2026-11-30']) {
      await db.collection(THIS_DAY).doc(day).set({ day, imageUrl: null, events: [] });
    }
    await readThisDay(db, async () => feed(), MORNING);
    const days = (await db.collection(THIS_DAY).get()).docs.map((d) => d.id);
    assert.deepEqual(days, ['2026-11-02', '2026-11-30', '2026-12-02']);
    assert.equal(await purgeOldDays(db, '2026-12-02'), 0);
  });

  test('the old days go even while Wikimedia does not answer', async () => {
    await db.collection(THIS_DAY).doc('2026-10-31').set({ day: '2026-10-31', imageUrl: null, events: [] });
    await readThisDay(db, async () => { throw new Error('down'); }, MORNING);
    assert.equal((await db.collection(THIS_DAY).get()).size, 0);
  });
});

describe('the request', () => {
  test('a feed past 3 Mo without its size is cut while it comes', async () => {
    const server = createServer((_, res) => {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      const piece = 'x'.repeat(64 * 1024);
      for (let sent = 0; sent <= MAX_FEED_BYTES; sent += piece.length) res.write(piece);
      res.end();
    });
    await new Promise<void>((done) => server.listen(0, '127.0.0.1', done));
    try {
      const { port } = server.address() as AddressInfo;
      await assert.rejects(fetchFeed(`http://127.0.0.1:${port}/feed`), /feed too big/);
    } finally {
      server.close();
    }
  });
});
