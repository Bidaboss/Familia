#!/usr/bin/env node
// Typographie française des textes de l'appli (audit du 18/12, AUDIT-33, TRA-11 et FAM-25).
//
// Passe sur app/src/main/res/values*/strings*.xml et ne touche que le texte des <string> et des
// <item> (jamais les noms, les attributs ni les commentaires) :
//   - espace insécable (U+00A0) avant « ? », « ! », « ; » et « : », après « « » et avant « » ».
//     Pas d'espace fine (U+202F) : aucune police de l'appli (Nunito comprise) ne la contient,
//     Android la dessine alors avec une police de secours et le signe qui suit change d'aspect ;
//   - espace insécable entre un nombre (%d, %1$d) et le mot qui suit : « 5 ans » ne se coupe plus ;
//   - une seule apostrophe pour toute l'appli : la typographique (’), qui n'a pas besoin de « \' ».
//
// Sans risque à relancer : un texte déjà propre ne change pas. Le test TypographyTest refuse
// toute espace ordinaire à ces endroits, pour qu'une nouvelle chaîne ne revienne pas en arrière.
//
// Lancer : node scripts/typographie-textes.mjs   (depuis la racine du dépôt)

import { readdirSync, readFileSync, writeFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';

const RES = 'app/src/main/res';
const NBSP = '\u00A0';
const THIN = '\u202F'; // seulement reconnue, pour la remplacer
// Une espace avant le signe : ordinaire, insécable écrite en toutes lettres ou déjà en caractère.
const ANY_SPACE = `(?: |&#160;|&#xA0;|&#8239;|&#x202F;|${NBSP}|${THIN})+`;

export function clean(text) {
  return text
    .replace(/\\'/g, '’')
    .replace(new RegExp(`${ANY_SPACE}([?!;])`, 'g'), `${NBSP}$1`)
    .replace(new RegExp(`${ANY_SPACE}:`, 'g'), `${NBSP}:`)
    .replace(new RegExp(`«${ANY_SPACE}`, 'g'), `«${NBSP}`)
    .replace(new RegExp(`${ANY_SPACE}»`, 'g'), `${NBSP}»`)
    .replace(/(%(?:\d+\$)?d) (?=\p{L})/gu, `$1${NBSP}`);
}

/** Le texte entre <string …> et </string>, ou <item …> et </item> ; le reste du fichier ne bouge pas. */
export function cleanFile(xml) {
  return xml.replace(/(<(string|item)\b[^>]*>)([\s\S]*?)(<\/\2>)/g, (_, open, _tag, body, close) => open + clean(body) + close);
}

if (import.meta.url === `file://${process.argv[1]}`) {
  let changed = 0;
  for (const dir of readdirSync(RES).filter((d) => d.startsWith('values'))) {
    for (const name of readdirSync(join(RES, dir)).filter((f) => f.startsWith('strings') && f.endsWith('.xml'))) {
      const path = join(RES, dir, name);
      if (!existsSync(path)) continue;
      const before = readFileSync(path, 'utf8');
      const after = cleanFile(before);
      if (after !== before) {
        writeFileSync(path, after);
        changed++;
        console.log(`corrigé : ${path}`);
      }
    }
  }
  console.log(changed === 0 ? 'Rien à corriger.' : `${changed} fichier(s) corrigé(s).`);
}
