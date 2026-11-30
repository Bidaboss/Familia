// Où est l'admin (récit 135): the days of the calendar of custody, and what custody/days says.
// Runs against the Firestore emulator (npm run test:functions in firebase/). Fictional data only.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteApp, initializeApp } from 'firebase-admin/app';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
import { createServer } from 'node:http';
import type { AddressInfo } from 'node:net';
import {
  CUSTODY_CONFIG, CUSTODY_DAYS, CUSTODY_SECRET, CustodyReadError, custodyDays, custodyNeedsRead, fetchIcs, isCustodyUrl, isGoogleHost, MAX_ICS_BYTES, occurrences, readCustody,
} from '../src/custody';

const TITLE = 'Enfants Noé';
const URL = 'https://calendar.google.com/calendar/ical/abc%40group.calendar.google.com/private-0123456789abcdef/basic.ics';

const ics = (...events: string[]) => ['BEGIN:VCALENDAR', 'VERSION:2.0', ...events, 'END:VCALENDAR'].join('\r\n');
const allDay = (uid: string, summary: string, start: string, end: string, ...extra: string[]) => [
  'BEGIN:VEVENT', `UID:${uid}`, `DTSTART;VALUE=DATE:${start}`, `DTEND;VALUE=DATE:${end}`, `SUMMARY:${summary}`, ...extra, 'END:VEVENT',
].join('\r\n');

describe('custodyDays', () => {
  test('an all-day event of several days counts each day, its end day excluded', () => {
    const text = ics(allDay('a', TITLE, '20261202', '20261205'));
    assert.deepEqual(custodyDays(text, TITLE, '2026-11-01', '2027-01-01'), ['2026-12-02', '2026-12-03', '2026-12-04']);
  });

  test('another title, an event at a time or a cancelled one never counts', () => {
    const text = ics(
      allDay('a', 'Judo', '20261202', '20261203'),
      ['BEGIN:VEVENT', 'UID:b', 'DTSTART:20261203T080000Z', 'DTEND:20261203T090000Z', `SUMMARY:${TITLE}`, 'END:VEVENT'].join('\r\n'),
      allDay('c', TITLE, '20261204', '20261205', 'STATUS:CANCELLED'),
    );
    assert.deepEqual(custodyDays(text, TITLE, '2026-11-01', '2027-01-01'), []);
  });

  test('the title matches whatever the case, the spaces or the way the accent is written', () => {
    const text = ics(allDay('a', '  enfants   NOÉ ', '20261202', '20261203'), allDay('b', 'Enfants Noé', '20261203', '20261204'));
    assert.deepEqual(custodyDays(text, 'Enfants Noé', '2026-11-01', '2027-01-01'), ['2026-12-02', '2026-12-03']);
  });

  test('a folded line and escaped characters are read back', () => {
    const text = ics(['BEGIN:VEVENT', 'UID:a', 'DTSTART;VALUE=DATE:20261202', 'DTEND;VALUE=DATE:20261203', 'SUMMARY:Enfants', '  Noé', 'END:VEVENT'].join('\r\n'),
      allDay('b', 'Enfants\\, Noé', '20261203', '20261204'));
    assert.deepEqual(custodyDays(text, 'Enfants Noé', '2026-11-01', '2027-01-01'), ['2026-12-02']);
    assert.deepEqual(custodyDays(text, 'Enfants, Noé', '2026-11-01', '2027-01-01'), ['2026-12-03']);
  });

  test('a repetition one week out of two, less a date taken away and a date moved', () => {
    // Wednesday to Friday, every other week, from 2 December 2026.
    const text = ics(
      allDay('r', TITLE, '20261202', '20261205', 'RRULE:FREQ=WEEKLY;INTERVAL=2;COUNT=4', 'EXDATE;VALUE=DATE:20261216'),
      allDay('r', TITLE, '20261231', '20270102', 'RECURRENCE-ID;VALUE=DATE:20261230'),
      // An alarm inside an event is not an event.
      allDay('x', 'Judo', '20261210', '20261211', 'BEGIN:VALARM', `SUMMARY:${TITLE}`, 'END:VALARM'),
    );
    assert.deepEqual(custodyDays(text, TITLE, '2026-11-01', '2027-02-01'), [
      '2026-12-02', '2026-12-03', '2026-12-04',
      '2026-12-31', '2027-01-01',
      '2027-01-13', '2027-01-14', '2027-01-15',
    ]);
  });

  test('only the days between from and to are kept', () => {
    const text = ics(allDay('r', TITLE, '20261202', '20261203', 'RRULE:FREQ=DAILY'));
    const days = custodyDays(text, TITLE, '2026-12-10', '2026-12-12');
    assert.deepEqual(days, ['2026-12-10', '2026-12-11', '2026-12-12']);
  });
});

describe('occurrences', () => {
  test('weekly on given days, until a date', () => {
    assert.deepEqual(occurrences('2026-12-04', 'FREQ=WEEKLY;BYDAY=FR,SA;UNTIL=20261212', '2027-12-31'), [
      '2026-12-04', '2026-12-05', '2026-12-11', '2026-12-12',
    ]);
  });

  test('every other week counts its weeks from the week start (Sunday here)', () => {
    // Starts Saturday 5 Dec. With WKST=SU, Sun 6 Dec opens the next week, skipped.
    assert.deepEqual(occurrences('2026-12-05', 'FREQ=WEEKLY;INTERVAL=2;BYDAY=SA,SU;WKST=SU;COUNT=3', '2027-12-31'), [
      '2026-12-05', '2026-12-13', '2026-12-19',
    ]);
  });

  test('monthly skips a month without that day', () => {
    assert.deepEqual(occurrences('2027-01-31', 'FREQ=MONTHLY;COUNT=3', '2027-12-31'), ['2027-01-31', '2027-03-31', '2027-05-31']);
  });
});

test('the address must be a secret address of Google Agenda', () => {
  assert.equal(isCustodyUrl(URL), true);
  assert.equal(isCustodyUrl('http://calendar.google.com/calendar/ical/a/basic.ics'), false);
  assert.equal(isCustodyUrl('https://evil.example/calendar/ical/a/basic.ics'), false);
  assert.equal(isCustodyUrl('https://calendar.google.com/calendar/ical/a b/basic.ics'), false);
});

test('a redirection is followed only towards Google', () => {
  assert.equal(isGoogleHost(new globalThis.URL('https://calendar.google.com/x.ics')), true);
  assert.equal(isGoogleHost(new globalThis.URL('https://doc-0s-calendar.googleusercontent.com/x')), true);
  assert.equal(isGoogleHost(new globalThis.URL('http://calendar.google.com/x.ics')), false);
  assert.equal(isGoogleHost(new globalThis.URL('https://google.com.evil.example/x')), false);
  assert.equal(isGoogleHost(new globalThis.URL('https://evilgoogle.com/x')), false);
});

test('a new address, a new title or « Lire maintenant » reads again; nothing else does', () => {
  const t1 = Timestamp.fromMillis(1), t2 = Timestamp.fromMillis(2);
  assert.equal(custodyNeedsRead('secret', undefined, { url: URL }), true);
  assert.equal(custodyNeedsRead('secret', { url: URL }, undefined), true);
  assert.equal(custodyNeedsRead('secret', { url: URL }, { url: URL }), false);
  assert.equal(custodyNeedsRead('config', { title: 'A', requestedAt: t1 }, { title: 'A', requestedAt: Timestamp.fromMillis(1) }), false);
  assert.equal(custodyNeedsRead('config', { title: 'A', requestedAt: t1 }, { title: 'A', requestedAt: t2 }), true);
  assert.equal(custodyNeedsRead('config', { title: 'A', word: 'x' }, { title: 'B', word: 'x' }), true);
  assert.equal(custodyNeedsRead('config', { title: 'A', word: 'x' }, { title: 'A', word: 'y' }), false);
  assert.equal(custodyNeedsRead('days', undefined, { days: [] }), false);
  assert.equal(custodyNeedsRead('override', undefined, { place: 'with' }), false);
});

test('the calendar is read up to 2 Mo, never more, even without a size announced', async () => {
  const server = createServer((req, res) => {
    if (req.url === '/big') {
      // No content-length: sent in pieces past the limit.
      res.writeHead(200, { 'Content-Type': 'text/calendar' });
      const piece = 'X'.repeat(100_000);
      for (let i = 0; i * 100_000 <= MAX_ICS_BYTES; i++) res.write(piece);
      res.end();
    } else if (req.url === '/away') {
      res.writeHead(302, { Location: 'https://evil.example/basic.ics' }).end();
    } else if (req.url === '/gone') {
      res.writeHead(404).end();
    } else {
      res.writeHead(200, { 'Content-Type': 'text/calendar' }).end('BEGIN:VCALENDAR\r\nEND:VCALENDAR');
    }
  });
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const base = `http://127.0.0.1:${(server.address() as AddressInfo).port}`;
  try {
    assert.equal(await fetchIcs(`${base}/small`), 'BEGIN:VCALENDAR\r\nEND:VCALENDAR');
    await assert.rejects(fetchIcs(`${base}/big`), (e: Error) => e instanceof CustodyReadError && /trop gros/.test(e.message));
    await assert.rejects(fetchIcs(`${base}/away`), (e: Error) => e instanceof CustodyReadError && /ailleurs/.test(e.message));
    await assert.rejects(fetchIcs(`${base}/gone`), (e: Error) => e instanceof CustodyReadError && /ne trouve pas/.test(e.message));
  } finally {
    server.close();
  }
});

describe('readCustody', () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'Start these tests with the emulator: npm run test:functions');
  const app = initializeApp({ projectId: 'demo-familia' }, 'custody-test');
  const db = getFirestore(app);
  after(() => deleteApp(app));

  // 1 December 2026 at 9 h in Paris.
  const NOW = new Date('2026-12-01T08:00:00Z');
  const CALENDAR = ics(allDay('a', TITLE, '20261125', '20261127'), allDay('b', TITLE, '20261202', '20261205'), allDay('c', 'Judo', '20261203', '20261204'));

  beforeEach(async () => {
    await db.recursiveDelete(db.collection('custody'));
    await db.doc(CUSTODY_CONFIG).set({ title: TITLE, placeWith: 'Village', placeWithout: 'Ville', word: 'papa', householdId: 'h1', memberId: 'm1' });
  });

  test('the days of the title are written, the address and the other events never', async () => {
    await db.doc(CUSTODY_SECRET).set({ url: URL });
    const asked: string[] = [];
    const out = await readCustody(db, async (url) => { asked.push(url); return CALENDAR; }, NOW);
    assert.deepEqual(asked, [URL]);
    const saved = (await db.doc(CUSTODY_DAYS).get()).data()!;
    assert.deepEqual(saved.days, ['2026-11-25', '2026-11-26', '2026-12-02', '2026-12-03', '2026-12-04']);
    assert.equal(saved.found, 3);
    assert.equal(saved.hasUrl, true);
    assert.equal(saved.error, null);
    assert.equal(saved.readAt.toDate().getTime(), NOW.getTime());
    assert.deepEqual(Object.keys(saved).sort(), ['days', 'error', 'found', 'hasUrl', 'readAt']);
    assert.equal(out.found, 3);
  });

  test('a failure keeps the days already read and says why', async () => {
    await db.doc(CUSTODY_SECRET).set({ url: URL });
    await readCustody(db, async () => CALENDAR, NOW);
    const later = new Date('2026-12-01T08:30:00Z');
    await readCustody(db, async () => { throw new CustodyReadError('Google ne trouve pas cet agenda.'); }, later);
    let saved = (await db.doc(CUSTODY_DAYS).get()).data()!;
    assert.equal(saved.days.length, 5);
    assert.equal(saved.error, 'Google ne trouve pas cet agenda.');
    assert.equal(saved.readAt.toDate().getTime(), NOW.getTime());
    await readCustody(db, async () => '<html>Connexion</html>', later);
    saved = (await db.doc(CUSTODY_DAYS).get()).data()!;
    assert.match(saved.error, /ne donne pas un agenda/);
    await readCustody(db, async () => { throw new Error('ECONNRESET'); }, later);
    assert.match((await db.doc(CUSTODY_DAYS).get()).get('error'), /ne répond pas/);
  });

  test('without an address nothing is read, and the days go once « Retirer l\'adresse » is done', async () => {
    await db.doc(CUSTODY_SECRET).set({ url: URL });
    await readCustody(db, async () => CALENDAR, NOW);
    await db.doc(CUSTODY_SECRET).delete();
    let called = false;
    const out = await readCustody(db, async () => { called = true; return CALENDAR; }, NOW);
    assert.equal(called, false);
    assert.deepEqual(out, { days: [], hasUrl: false, readAt: null, found: 0, error: null });
    assert.deepEqual((await db.doc(CUSTODY_DAYS).get()).data(), { days: [], hasUrl: false, readAt: null, found: 0, error: null });
  });

  test('without a title, the address is not read and the screen says so', async () => {
    await db.doc(CUSTODY_SECRET).set({ url: URL });
    await db.doc(CUSTODY_CONFIG).set({ title: '' }, { merge: true });
    let called = false;
    await readCustody(db, async () => { called = true; return CALENDAR; }, NOW);
    assert.equal(called, false);
    assert.match((await db.doc(CUSTODY_DAYS).get()).get('error'), /titre/);
  });
});
