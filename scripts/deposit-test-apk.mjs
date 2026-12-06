// Puts « Familia Test » in the separate Drive folder of the tests (docs/apk-de-test.md), run by the
// workflow « APK de test » with the service account key in GOOGLE_APPLICATION_CREDENTIALS.
// Unlike firebase/functions/scripts/publish-release.mjs, it announces nothing: no Firestore, no config/app, no family Drive
// folder (the workflow refuses FAMILIA_TEST_DOWNLOAD_URL when it is the family's folder).
// A service account has no Drive space of its own: it can replace the content of a file someone
// shared, not create one. So the folder keeps exactly one APK, uploaded once by hand, and each run
// replaces it, under the new name. No dependency: Node 22 only.
import { createSign } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { basename } from 'node:path';

const apkPath = process.env.APK_PATH;
const folderId = (process.env.FOLDER_ID ?? '').trim();

function fail(message) {
  console.error(`::error::${message}`);
  process.exit(1);
}

if (!apkPath) fail("Le chemin de l'APK est introuvable (étape « Check the APK and name the file »).");
if (!/^[A-Za-z0-9_-]{10,}$/.test(folderId)) fail("L'identifiant du dossier Drive de test est introuvable (secret GitHub FAMILIA_TEST_DOWNLOAD_URL).");

const key = JSON.parse(readFileSync(process.env.GOOGLE_APPLICATION_CREDENTIALS, 'utf8'));

// Google access token for the service account (OAuth 2.0 JWT bearer flow), Drive only.
async function accessToken() {
  const now = Math.floor(Date.now() / 1000);
  const encode = (value) => Buffer.from(JSON.stringify(value)).toString('base64url');
  const unsigned = `${encode({ alg: 'RS256', typ: 'JWT' })}.${encode({
    iss: key.client_email,
    scope: 'https://www.googleapis.com/auth/drive',
    aud: 'https://oauth2.googleapis.com/token',
    iat: now,
    exp: now + 3600,
  })}`;
  const signature = createSign('RSA-SHA256').update(unsigned).sign(key.private_key, 'base64url');
  const response = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({
      grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
      assertion: `${unsigned}.${signature}`,
    }),
  });
  if (!response.ok) fail(`Connexion du compte de service refusée (${response.status}).`);
  return (await response.json()).access_token;
}

const auth = { authorization: `Bearer ${await accessToken()}` };

const query = encodeURIComponent(`'${folderId}' in parents and trashed = false and name contains '.apk'`);
const list = await fetch(`https://www.googleapis.com/drive/v3/files?q=${query}&fields=files(id,name)&pageSize=10`, { headers: auth });
if (list.status === 404) fail('Le dossier Drive de test est introuvable : partage-le avec le compte de service (docs/apk-de-test.md).');
if (!list.ok) fail(`Le dossier Drive de test ne répond pas (${list.status}). Vérifie qu'il est partagé avec le compte de service, en Éditeur.`);
const files = (await list.json()).files ?? [];
if (files.length === 0) fail("Aucun APK dans le dossier Drive de test. Dépose-y une fois l'APK de l'artefact, puis relance (docs/apk-de-test.md).");
if (files.length > 1) fail(`Le dossier Drive de test contient ${files.length} APK. N'en garde qu'un, puis relance.`);

const apk = readFileSync(apkPath);
const newName = basename(apkPath);
const boundary = `familia-test-${Date.now()}`;
const body = Buffer.concat([
  Buffer.from(`--${boundary}\r\ncontent-type: application/json; charset=UTF-8\r\n\r\n${JSON.stringify({ name: newName })}\r\n`),
  Buffer.from(`--${boundary}\r\ncontent-type: application/vnd.android.package-archive\r\n\r\n`),
  apk,
  Buffer.from(`\r\n--${boundary}--`),
]);
const upload = await fetch(`https://www.googleapis.com/upload/drive/v3/files/${files[0].id}?uploadType=multipart&fields=id,name`, {
  method: 'PATCH',
  headers: { ...auth, 'content-type': `multipart/related; boundary=${boundary}` },
  body,
});
if (upload.status === 403) fail('Le compte de service voit le dossier de test mais ne peut pas le modifier : donne-lui le rôle Éditeur.');
if (!upload.ok) fail(`L'envoi de l'APK de test sur le Drive a échoué (${upload.status}).`);
console.log(`APK de test remplacé sur le Drive : ${files[0].name} -> ${newName}.`);
