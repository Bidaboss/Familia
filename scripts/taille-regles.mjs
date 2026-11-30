// Measures the Firestore rules the way Google seems to: by their code, comments left aside.
// Google refuses to activate rules past a hidden limit (« Publier Firebase » failed with a
// misleading 409 on 29/11 and 30/11/2026): last accepted 37 776 tokens (b22f907), first refused
// 37 913 (1eedbeaa). Function bodies count once, so a pattern repeated many times shrinks when
// it moves into a function. Usage: node scripts/taille-regles.mjs <rules> [max tokens]
import { readFileSync } from 'node:fs';
import { compact } from './compacter-regles.mjs';

const TOKEN = /'(?:[^'\\]|\\.)*'|"(?:[^"\\]|\\.)*"|[A-Za-z_][A-Za-z0-9_]*|\d+(?:\.\d+)?|&&|\|\||==|!=|<=|>=|\S/g;

export function measure(source) {
  const code = compact(source);
  return { bytes: Buffer.byteLength(code), tokens: (code.match(TOKEN) ?? []).length };
}

if (process.argv[1] && import.meta.url.endsWith(process.argv[1].split('/').pop())) {
  const [file, max] = process.argv.slice(2);
  const { bytes, tokens } = measure(readFileSync(file, 'utf8'));
  console.log(`${file} : ${tokens} jetons, ${bytes} octets sans commentaires`);
  if (max && tokens > Number(max)) {
    console.error(`::error::${file} compte ${tokens} jetons, au-delà du plafond de ${max}. Google risque de refuser ces règles : factoriser en fonctions avant d'ajouter du code (voir docs/deploiement.md).`);
    process.exit(1);
  }
}
