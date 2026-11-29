// Compacts a Firebase rules file before publication: removes the comments, the indentation and
// the empty lines, never what is inside a string. Google caps the size of the rules it activates
// (« Publier Firebase » failed with a misleading 409 on 29/11/2026 once firestore.rules reached 236 KB).
// Usage: node scripts/compacter-regles.mjs <in> <out>
import { readFileSync, writeFileSync } from 'node:fs';

export function compact(source) {
  const out = [];
  for (const line of source.split('\n')) {
    let code = '';
    let quote = null;
    for (let i = 0; i < line.length; i++) {
      const c = line[i];
      if (quote) {
        code += c;
        if (c === '\\') { code += line[++i] ?? ''; continue; }
        if (c === quote) quote = null;
      } else if (c === "'" || c === '"') {
        quote = c;
        code += c;
      } else if (c === '/' && line[i + 1] === '/') {
        break;
      } else if (c === '/' && line[i + 1] === '*') {
        throw new Error('Commentaire /* */ non géré : ' + line);
      } else {
        code += c;
      }
    }
    if (quote) throw new Error('Chaîne non fermée : ' + line);
    const trimmed = code.trim();
    if (trimmed) out.push(trimmed);
  }
  return out.join('\n') + '\n';
}

if (process.argv[1] && import.meta.url.endsWith(process.argv[1].split('/').pop())) {
  const [input, output] = process.argv.slice(2);
  const before = readFileSync(input, 'utf8');
  const after = compact(before);
  writeFileSync(output, after);
  console.log(`${input} : ${Buffer.byteLength(before)} -> ${Buffer.byteLength(after)} octets`);
}
