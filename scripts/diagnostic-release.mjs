// After a refused « Publier Firebase »: firebase-tools hides why Google refused to activate the
// Firestore rules (it swallows the error of the update, then its fallback answers 409 « already
// exists »). This asks Google again, once, to activate the newest ruleset, and prints its answer.
// Beware: it is not only a diagnostic. If Google accepts, that ruleset becomes the live rules,
// which is what the publication wanted. Only a ruleset created in the last 15 minutes (by this
// publication) is ever activated, never an older one.
// Run from firebase/ with GOOGLE_APPLICATION_CREDENTIALS set. Never prints the key nor the token.
import { createRequire } from 'node:module';

const require = createRequire(process.cwd() + '/package.json');
const { GoogleAuth } = require('google-auth-library');

const project = process.argv[2];
const api = `https://firebaserules.googleapis.com/v1/projects/${project}`;
const auth = new GoogleAuth({ scopes: ['https://www.googleapis.com/auth/cloud-platform'] });
const client = await auth.getClient();

// The newest ruleset made from firestore.rules (Storage rulesets live in the same list: each one
// is read to be sure, so storage rules never land on the database).
const list = await client.request({ url: `${api}/rulesets`, params: { pageSize: 10 } });
const recent = (list.data.rulesets ?? [])
  .sort((a, b) => String(b.createTime).localeCompare(String(a.createTime)));
let newest = null;
for (const r of recent) {
  const full = await client.request({ url: `https://firebaserules.googleapis.com/v1/${r.name}` });
  const files = full.data.source?.files ?? [];
  if (files.length === 1 && files[0].name === 'firestore.rules' && files[0].content.includes('service cloud.firestore')) {
    newest = r;
    break;
  }
}
if (!newest) {
  console.log('::warning::Aucun ruleset récent tiré de firestore.rules : rien à demander.');
  process.exit(0);
}
console.log(`Ruleset Firestore le plus récent : ${newest.name} (${newest.createTime})`);
if (Date.now() - Date.parse(newest.createTime) > 15 * 60 * 1000) {
  console.log('::warning::Ce ruleset date de plus de 15 minutes : la publication a échoué avant de créer le sien, rien à demander.');
  process.exit(0);
}

try {
  const res = await client.request({
    url: `${api}/releases/cloud.firestore`,
    method: 'PATCH',
    data: { release: { name: `projects/${project}/releases/cloud.firestore`, rulesetName: newest.name } },
  });
  console.log(`Activation acceptée : ${res.status}`);
} catch (e) {
  console.log(`::warning::Réponse de Google à l'activation des règles : ${e.response?.status} ${JSON.stringify(e.response?.data ?? e.message).slice(0, 1500)}`);
}
