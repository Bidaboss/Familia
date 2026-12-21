// « Quoi de neuf ? » (PRD, récit 6 septies): the texts of docs/whats-new and how the "APK de
// publication" workflow numbers them. No emulator needed; it runs with the other tests.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtempSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { checkFile, correctionsRelease, correctionTitles, CORRECTIONS_KEPT, dueFiles, isMilestone, majorOf, mergeWhatsNew, parisToday, readWhatsNew } from '../functions/scripts/whats-new.mjs';

const card = (id, more = {}) => ({ id, title: `Titre ${id}`, body: `Une phrase pour ${id}.`, ...more });

test('the files of the repository are all good', () => {
  // Throws with the list of problems: the pull request fails before the workflow does.
  readWhatsNew(new URL('../../docs/whats-new/', import.meta.url));
});

test('a file holds 1 to 3 cards, each with an id, a title and a sentence', () => {
  assert.deepEqual(checkFile('a.json', { cards: [card('un')] }), []);
  assert.equal(checkFile('a.json', { cards: [] }).length, 1);
  assert.equal(checkFile('a.json', { cards: [card('a'), card('b'), card('c'), card('d')] }).length, 1);
  assert.ok(checkFile('a.json', { cards: [{ id: 'sans-texte' }] }).length >= 2);
  assert.ok(checkFile('a.json', { cards: [card('Majuscule')] }).length >= 1);
  assert.ok(checkFile('a.json', { cards: [card('long', { body: 'x'.repeat(141) })] }).length >= 1);
  assert.ok(checkFile('a.json', { cards: [card('faute', { adultOnly: true })] }).length >= 1);
  assert.ok(checkFile('a.json', { cards: [card('enfant', { adultsOnly: 'oui' })] }).length >= 1);
  assert.deepEqual(checkFile('a.json', { cards: [card('ok', { childBody: 'Pour toi.', feature: 'recipes', open: 'recipes', adultsOnly: false })] }), []);
});

test('a non-breaking space before « ? ! ; : » and inside « », never an ordinary or thin one', () => {
  const NBSP = '\u00A0';
  assert.deepEqual(checkFile('a.json', { cards: [card('ok', { title: `Quoi de neuf${NBSP}?`, body: `Ouvre «${NBSP}Recettes${NBSP}»${NBSP}: c'est prêt${NBSP}!` })] }), []);
  for (const bad of ['Quoi de neuf ?', 'Enfin !', 'Un ; deux.', 'Ouvre : ici.', 'Le menu « Recettes».', 'Le menu «Recettes ».', `Fin\u202F!`]) {
    assert.equal(checkFile('a.json', { cards: [card('bad', { body: bad })] }).length, 1, bad);
  }
  assert.equal(checkFile('a.json', { cards: [card('bad', { childTitle: 'À toi !' })] }).length, 1);
});

test('two cards with the same id are refused, even in two files', () => {
  const dir = mkdtempSync(join(tmpdir(), 'whats-new-'));
  writeFileSync(join(dir, '2026-11-28.json'), JSON.stringify({ cards: [card('recettes')] }));
  writeFileSync(join(dir, '2026-12-05.json'), JSON.stringify({ cards: [card('recettes')] }));
  writeFileSync(join(dir, 'README.md'), 'pas lu');
  assert.throws(() => readWhatsNew(dir), /déjà pris/);
});

test('a new file takes the version published, an old one keeps its number, a removed one leaves', () => {
  const history = [
    { id: '2026-11-28', versionCode: 210, versionName: '1.210', cards: [card('a')] },
    { id: 'retire', versionCode: 205, versionName: '1.205', cards: [card('z')] },
  ];
  const files = [
    { id: '2026-11-28', cards: [card('a', { body: 'Texte corrigé.' })] },
    { id: '2026-12-05', cards: [card('b')] },
  ];
  const merged = mergeWhatsNew(history, files, 230, '1.230');
  assert.deepEqual(merged.map((r) => [r.id, r.versionCode]), [['2026-11-28', 210], ['2026-12-05', 230]]);
  assert.equal(merged[0].cards[0].body, 'Texte corrigé.');
  assert.deepEqual(mergeWhatsNew(undefined, files, 230, '1.230').map((r) => r.versionCode), [230, 230]);
});

test('a file dated later waits for its own publication, and leaves a history it entered too early', () => {
  const files = [
    { id: '2026-11-20', cards: [card('a')] },
    { id: '2026-11-23', cards: [card('b')] },
    { id: 'sans-date', cards: [card('c')] },
  ];
  assert.deepEqual(dueFiles(files, '2026-11-20').map((f) => f.id), ['2026-11-20', 'sans-date']);
  assert.deepEqual(dueFiles(files, '2026-11-23').map((f) => f.id), ['2026-11-20', '2026-11-23', 'sans-date']);
  // Published too early with the same number: the next publication takes it out, a later one gives it its own.
  const tooEarly = [{ id: '2026-11-23', versionCode: 200, versionName: '1.200', cards: [card('b')] }];
  assert.deepEqual(mergeWhatsNew(tooEarly, dueFiles(files, '2026-11-20'), 210, '1.210').map((r) => r.id), ['2026-11-20', 'sans-date']);
});

test("today is read in Paris", () => {
  assert.equal(parisToday(new Date('2026-11-20T23:30:00Z')), '2026-11-21');
  assert.equal(parisToday(new Date('2026-11-20T12:00:00Z')), '2026-11-20');
});

test('the corrections are the titles of the merged pull requests, without number nor reference', () => {
  const titles = correctionTitles([
    'Tout Familia : « Le fil » ouvre bien l\'Accueil sur le fil (#425)',
    'Supprimer « À qui le tour ? » (récit 58) (#424)',
    'Thèmes revus : 7 thèmes (DESIGN-43, 45, 46) (#409)',
    'Merge remote-tracking branch \'origin/main\' into a-branch',
    '',
  ]);
  const n = (text) => text.replace(/ ([?!;:»])/g, '\u00A0$1').replace(/« /g, '«\u00A0');
  assert.deepEqual(titles, [n('Tout Familia : « Le fil » ouvre bien l\'Accueil sur le fil'), n('Supprimer « À qui le tour ? »'), n('Thèmes revus : 7 thèmes')]);
  assert.equal(titles[2], 'Thèmes revus\u00A0: 7 thèmes');
});

test('a card of corrections per version, six lines at most, none when nothing was merged', () => {
  assert.equal(correctionsRelease([], 60, '1.60'), null);
  const release = correctionsRelease(['a', 'b', 'c', 'd', 'e', 'f', 'g', 'h'], 60, '1.60');
  assert.equal(release.id, 'corrections-60');
  assert.equal(release.fixes, true);
  const card = release.cards[0];
  assert.equal(card.kind, 'fixes');
  assert.ok(card.title.length <= 40);
  assert.deepEqual(card.body.split('\n'), ['• a', '• b', '• c', '• d', '• e', '• f', '• et 2 autres retouches']);
});

test('the corrections of the earlier versions stay in the history, beside the files', () => {
  const files = [{ id: '2026-11-18', cards: [{ id: 'x', title: 'X', body: 'x' }] }];
  const first = mergeWhatsNew([], files, 50, '1.50', correctionsRelease(['a'], 50, '1.50'));
  const second = mergeWhatsNew(first, files, 51, '1.51', correctionsRelease(['b'], 51, '1.51'));
  assert.deepEqual(second.map((entry) => [entry.id, entry.versionCode]), [['2026-11-18', 50], ['corrections-50', 50], ['corrections-51', 51]]);
  const third = mergeWhatsNew(second, files, 52, '1.52', null);
  assert.deepEqual(third.map((entry) => entry.id), ['2026-11-18', 'corrections-50', 'corrections-51']);
  let history = [];
  for (let code = 1; code <= CORRECTIONS_KEPT + 5; code++) history = mergeWhatsNew(history, [], code, `1.${code}`, correctionsRelease(['a'], code, `1.${code}`));
  assert.equal(history.length, CORRECTIONS_KEPT);
  assert.equal(history.at(-1).id, `corrections-${CORRECTIONS_KEPT + 5}`);
});

test('a title about gifts or surprises never reaches the card', () => {
  const titles = correctionTitles([
    'Cadeaux s\'ouvre tout en haut quand une surprise arrive après le reste (#420)',
    'Cadeau commun avec un membre du foyer (récit 73) (#413)',
    'Fiche : « Lui souhaiter » seulement le jour de l\'anniversaire (#415)',
    'Mes envies : réserver une idée (#500)',
    'Coup de main : jamais « Dire merci » à soi-même (#423)',
  ]);
  assert.deepEqual(titles, ['Coup de main\u00A0: jamais «\u00A0Dire merci\u00A0» à soi-même']);
});

test('a new major version starts a clean history: the corrections of the old one leave', () => {
  const history = [
    { id: '2026-12-02', versionCode: 930, versionName: '0.2.930', cards: [card('ancienne')] },
    { id: 'corrections-930', versionCode: 930, versionName: '0.2.930', fixes: true, cards: [card('corrections-930')] },
    { id: 'corrections-12', versionCode: 12, versionName: '', fixes: true, cards: [card('corrections-12')] },
  ];
  const files = [{ id: 'v1', cards: [card('familia-v1')] }];
  const v1 = mergeWhatsNew(history, files, 950, '1.0.0', null);
  assert.deepEqual(v1.map((entry) => [entry.id, entry.versionName]), [['v1', '1.0.0']]);
  const next = mergeWhatsNew(v1, files, 952, '1.0.2', correctionsRelease(['a'], 952, '1.0.2'));
  assert.deepEqual(next.map((entry) => entry.id), ['v1', 'corrections-952']);
});

test('the first version of a milestone has no card of corrections', () => {
  assert.equal(majorOf('1.0.12'), '1');
  assert.equal(majorOf(undefined), '');
  assert.ok(isMilestone('1.0.0'));
  assert.ok(isMilestone('1.1.0'));
  assert.ok(!isMilestone('1.0.3'));
  assert.ok(!isMilestone('0.2.940'));
});
