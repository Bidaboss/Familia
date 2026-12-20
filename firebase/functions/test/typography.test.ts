// Fictional family only: no real names or dates.
// French typography of the texts written by the server (notifications, tiles, good news): no ordinary
// space before « ? ! : ; », which could send the sign alone to the next line, and no thin space U+202F,
// that the fonts of the app cannot draw. The space to use is U+00A0, as in strings.xml (TypographyTest).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import ts from 'typescript';

const SRC = join(__dirname, '..', '..', 'src');
const WRONG = /(?: |\u202F)+[?!:;](?=$|[\s'"`)\]»….,]|\$\{)/;

/** Every piece of text written between quotes or backquotes (outside ${…}), with its file and line. */
function texts(): Array<{ where: string; text: string }> {
  const found: Array<{ where: string; text: string }> = [];
  for (const name of readdirSync(SRC).filter((f) => f.endsWith('.ts'))) {
    const code = readFileSync(join(SRC, name), 'utf8');
    const file = ts.createSourceFile(name, code, ts.ScriptTarget.Latest, true);
    const visit = (node: ts.Node): void => {
      if (ts.isStringLiteral(node) || ts.isNoSubstitutionTemplateLiteral(node) || ts.isTemplateHead(node)
        || ts.isTemplateMiddle(node) || ts.isTemplateTail(node)) {
        const line = file.getLineAndCharacterOfPosition(node.getStart(file)).line + 1;
        found.push({ where: `${name}:${line}`, text: node.getText(file) });
      }
      ts.forEachChild(node, visit);
    };
    visit(file);
  }
  return found;
}

test('the server texts are found', () => {
  assert.ok(texts().length > 1000);
});

test('no ordinary or thin space before « ? ! : ; » in the server texts', () => {
  // The first character is the opening quote, or } for a piece after ${…}: a space there follows code.
  const wrong = texts().filter(({ text }) => WRONG.test(text.slice(1)));
  assert.deepEqual(wrong.map((w) => w.where), [], 'Mets une espace insécable U+00A0 avant le signe');
});
