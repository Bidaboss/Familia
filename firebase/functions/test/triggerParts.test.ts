// AUDIT-15 (11/12/2026): one trigger per path and type, each part tried even if another fails.
// No emulator needed. Fictional data only.
import { describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { runParts, runWritten, type Written } from '../src/triggerParts';

describe('runParts', () => {
  test('every part runs with the event, even after another one failed, then the first failure is raised', async () => {
    const seen: string[] = [];
    const quiet = console.error;
    const logged: unknown[] = [];
    console.error = (...args: unknown[]) => { logged.push(args[0]); };
    try {
      await assert.rejects(
        runParts({ id: 'm1' }, {
          first: async (e) => { seen.push(`first:${e.id}`); throw new Error('premier'); },
          second: async (e) => { seen.push(`second:${e.id}`); },
          third: async () => { throw new Error('troisième'); },
        }),
        /premier/,
      );
    } finally {
      console.error = quiet;
    }
    assert.deepEqual(seen.sort(), ['first:m1', 'second:m1']);
    assert.deepEqual(logged, ['first', 'third']);
  });

  test('a part that throws before its first await does not stop the others', async () => {
    let ran = false;
    const quiet = console.error;
    console.error = () => {};
    try {
      await assert.rejects(runParts(1, {
        broken: (() => { throw new Error('tout de suite'); }) as unknown as (e: number) => Promise<void>,
        fine: async () => { ran = true; },
      }), /tout de suite/);
    } finally {
      console.error = quiet;
    }
    assert.equal(ran, true);
  });

  test('nothing is raised when every part succeeds', async () => {
    await runParts('e', { a: async () => 1, b: async () => 'x' });
  });
});

describe('index.ts', () => {
  test('no two triggers listen to the same path with the same type', () => {
    const source = readFileSync(join(__dirname, '../../src/index.ts'), 'utf8');
    const found = [...source.matchAll(/^export const (\w+) = onDocument(Created|Updated|Deleted|Written)(?:WithAuthContext)?\((?:'([^']+)'|\{ document: '([^']+)')/gm)];
    assert.ok(found.length > 50, 'the triggers of index.ts are found');
    const seen = new Map<string, string>();
    for (const [, name, kind, path, optionPath] of found) {
      const key = `${kind} ${path ?? optionPath}`;
      assert.equal(seen.get(key), undefined, `${name} and ${seen.get(key)} both listen to ${key}`);
      seen.set(key, name);
    }
  });

  test('a path with a « written » trigger has no « updated » or « deleted » beside it (AUDIT-1)', () => {
    const source = readFileSync(join(__dirname, '../../src/index.ts'), 'utf8');
    const found = [...source.matchAll(/^export const (\w+) = onDocument(Created|Updated|Deleted|Written)(?:WithAuthContext)?\((?:'([^']+)'|\{ document: '([^']+)')/gm)];
    const written = new Set(found.filter((f) => f[2] === 'Written').map((f) => f[3] ?? f[4]));
    for (const [, name, kind, path, optionPath] of found) {
      if (kind !== 'Updated' && kind !== 'Deleted') continue;
      assert.ok(!written.has(path ?? optionPath), `${name} doubles the « written » trigger of ${path ?? optionPath}`);
    }
  });
});

// AUDIT-1 (21/12/2026): one « written » per path sends each write to the parts that apply.
describe('runWritten', () => {
  const snap = (data: Record<string, unknown> | undefined) => ({ exists: data !== undefined, data: () => data, id: 'm1' });
  const write = (before?: Record<string, unknown>, after?: Record<string, unknown>) =>
    ({ params: { memberId: 'm1' }, data: { before: snap(before), after: snap(after) } }) as unknown as Written<{ memberId: string }>;

  const run = async (event: Written<{ memberId: string }>) => {
    const seen: string[] = [];
    await runWritten(event, {
      written: { w: async (e) => { seen.push(`written:${e.params.memberId}`); } },
      updated: { u: async (e) => { seen.push(`updated:${String(e.data?.before.data()?.n)}>${String(e.data?.after.data()?.n)}`); } },
      deleted: { d: async (e) => { seen.push(`deleted:${String(e.data?.data()?.n)}:${e.params.memberId}`); } },
    });
    return seen.sort();
  };

  test('a creation runs only the written parts', async () => {
    assert.deepEqual(await run(write(undefined, { n: 1 })), ['written:m1']);
  });

  test('an update runs the written and updated parts, with both sides', async () => {
    assert.deepEqual(await run(write({ n: 1 }, { n: 2 })), ['updated:1>2', 'written:m1']);
  });

  test('a deletion runs the written and deleted parts, the deleted ones with the document as it was', async () => {
    assert.deepEqual(await run(write({ n: 3 }, undefined)), ['deleted:3:m1', 'written:m1']);
  });

  test('a failing part never stops the others, then its failure is raised', async () => {
    let ran = false;
    const quiet = console.error;
    console.error = () => {};
    try {
      await assert.rejects(runWritten(write({ n: 1 }, undefined), {
        written: { w: async () => { throw new Error('carnet'); } },
        deleted: { d: async () => { ran = true; } },
      }), /carnet/);
    } finally {
      console.error = quiet;
    }
    assert.equal(ran, true);
  });
});

// AUDIT-1 (21/12/2026): a sixth of a processor for all, a whole one for what comes by the hundred.
describe('the processor of each function', () => {
  const BURST = [
    'onEventPhotoCreated', 'onEventPhotoDeleted', 'onTripPhotoCreated', 'onTripPhotoDeleted',
    'onAlbumPhotoWritten', 'onEventCommentRemoved', 'onGoodNewsCommentRemoved', 'onGazetteCommentRemoved',
    'onRecipeCommentWritten', 'onTravelPlaceWritten', 'onStepDeleted', 'onTripDocumentDeleted',
    'onTripVoiceNoteDeleted', 'onGiftItemWritten', 'onRecipeWritten', 'onGoodNewsDeleted',
    'onGazettePostDeleted',
  ];

  test('only the triggers of a burst, their twins and the sign-up have a whole processor', () => {
    process.env.GCLOUD_PROJECT ??= 'demo-familia';
    const functions = require('../src/index') as Record<string, { __endpoint?: { cpu?: unknown; concurrency?: unknown; maxInstances?: unknown } }>;
    const whole = new Set([...BURST.flatMap((name) => [name, `${name}Fam`]), 'beforeFamilySignUp']);
    for (const name of whole) assert.ok(functions[name]?.__endpoint, `${name} exists`);
    for (const [name, fn] of Object.entries(functions)) {
      const e = fn.__endpoint;
      if (!e) continue;
      assert.equal(e.cpu, whole.has(name) ? 1 : 'gcf_gen1', name);
      assert.equal(e.maxInstances, whole.has(name) ? 1 : 3, name);
      if (whole.has(name) && name !== 'beforeFamilySignUp') assert.equal(e.concurrency, 80, name);
    }
  });
});
