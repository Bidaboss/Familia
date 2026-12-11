// AUDIT-15 (11/12/2026): one trigger per path and type, each part tried even if another fails.
// No emulator needed. Fictional data only.
import { describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { runParts } from '../src/triggerParts';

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
});
