// AUDIT-16 (11/12/2026): after « Publier Firebase », reads the real photos of production with the
// account of a member of the foyer de test (households/{id}.isTest), as the phone would. Twice
// (06/12 photos of another household, 07/12 trip covers) storage.rules passed the emulator and
// broke production: this step turns red when it happens again.
//
// SMOKE_EMAIL is the address of that member (a secret of the repository). The service account of
// the publication creates its account if needed (address marked verified, no password) and signs
// it in with a custom token: the app's own sign-in (Google) is not needed. Without SMOKE_EMAIL, or
// if Google refuses the setup, only a warning. Nothing about the people is written to the logs:
// only what was checked and its result.
//
// Checks (each one only if such a file exists in production):
// - a gazette photo of another member: read;
// - a cover and an album photo of a trip the member follows, from another member: read;
// - the profile photo of another member (Firestore memberPhotos): read;
// - a photo of the gift notebook of another member: REFUSED.
import { readFileSync } from 'node:fs';
import { initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore } from 'firebase-admin/firestore';
import { getStorage } from 'firebase-admin/storage';

const email = (process.env.SMOKE_EMAIL ?? '').trim().toLowerCase();
const services = JSON.parse(readFileSync(new URL('../../../app/google-services.json', import.meta.url), 'utf8'));
const project = process.env.EMULATOR_PROJECT ?? services.project_info.project_id;
const bucketName = services.project_info.storage_bucket;
const apiKey = services.client.find((c) => c.client_info.android_client_info.package_name === 'fr.familia.app')
  .api_key[0].current_key;
// The key only answers the app (restriction Android, AUDIT-7): these are its package and the SHA-1
// of the publication key, both public (docs/deploiement.md).
const ANDROID = { 'X-Android-Package': 'fr.familia.app', 'X-Android-Cert': 'CCB9525DA5177F4EC5D2227E4DCC506E1B560B25' };

// Emulators (a local test only): the same calls on the emulators when their hosts are given.
const AUTH = process.env.FIREBASE_AUTH_EMULATOR_HOST ? `http://${process.env.FIREBASE_AUTH_EMULATOR_HOST}/identitytoolkit.googleapis.com` : 'https://identitytoolkit.googleapis.com';
const STORAGE = process.env.FIREBASE_STORAGE_EMULATOR_HOST ? `http://${process.env.FIREBASE_STORAGE_EMULATOR_HOST}` : 'https://firebasestorage.googleapis.com';
const FIRESTORE = process.env.FIRESTORE_EMULATOR_HOST ? `http://${process.env.FIRESTORE_EMULATOR_HOST}` : 'https://firestore.googleapis.com';

const ROLLBACK = 'Remets firebase/storage.rules (ou firestore.rules) de la publication précédente et relance « Publier Firebase » (docs/deploiement.md, « Contrôle de la prod »).';

function warn(message) {
  console.log(`::warning::Contrôle de la prod non fait : ${message}`);
  process.exit(0);
}

if (!email) warn('le secret SMOKE_EMAIL manque (docs/deploiement.md, « Contrôle de la prod »).');

initializeApp({ projectId: project, storageBucket: bucketName });
const db = getFirestore();
const bucket = getStorage().bucket();

// --- The member of the foyer de test, never another --------------------------------------------
const index = await db.collection('memberEmails').doc(email).get();
const memberId = index.exists ? index.get('memberId') : null;
const member = memberId ? await db.collection('members').doc(memberId).get() : null;
const householdId = member?.exists ? member.get('householdId') : null;
const household = householdId ? await db.collection('households').doc(householdId).get() : null;
if (household?.get('isTest') !== true) warn("SMOKE_EMAIL n'est pas l'adresse d'un membre du foyer de test.");

// --- Its id token -------------------------------------------------------------------------------
let idToken;
try {
  const auth = getAuth();
  const user = await auth.getUserByEmail(email).catch(async (e) => {
    if (e?.code !== 'auth/user-not-found') throw e;
    return auth.createUser({ email, emailVerified: true });
  });
  if (!user.emailVerified) await auth.updateUser(user.uid, { emailVerified: true });
  const custom = await auth.createCustomToken(user.uid);
  const res = await fetch(`${AUTH}/v1/accounts:signInWithCustomToken?key=${apiKey}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...ANDROID },
    body: JSON.stringify({ token: custom, returnSecureToken: true }),
  });
  if (!res.ok) throw new Error(`connexion refusée (${res.status})`);
  idToken = (await res.json()).idToken;
} catch (e) {
  warn(`compte de test indisponible (${e?.code ?? e?.message ?? e}). Le rôle « Administrateur Firebase Authentication » manque peut-être sur github-deploy.`);
}

// --- What to read (with the service account) ----------------------------------------------------
async function firstFile(prefix, keep) {
  const [files] = await bucket.getFiles({ prefix, maxResults: 200 });
  return files.map((f) => f.name).find(keep) ?? null;
}

const checks = [];
let otherPhoto;
try {
  const notMine = (part) => (name) => name.split('/')[part] !== memberId;

  const gazette = await firstFile('gazettePosts/', (n) => notMine(1)(n) && n.endsWith('-thumb.jpg'));
  if (gazette) checks.push({ what: "photo de la gazette d'un autre membre", path: gazette, allowed: true });

  const followed = await db.collection('trips').where('readerIds', 'array-contains', memberId).limit(10).get();
  for (const trip of followed.docs) {
    const cover = await firstFile(`trips/${trip.id}/cover/`, notMine(3));
    const photo = await firstFile(`trips/${trip.id}/`, (n) => n.split('/').length === 4 && notMine(2)(n) && n.endsWith('-thumb.jpg'));
    if (cover && !checks.some((c) => c.what.startsWith('couverture'))) checks.push({ what: "couverture d'un voyage suivi", path: cover, allowed: true });
    if (photo && !checks.some((c) => c.what.startsWith('photo d\'album'))) checks.push({ what: "photo d'album d'un voyage suivi, d'un autre membre", path: photo, allowed: true });
  }

  const notebook = await firstFile('notebooks/', (n) => notMine(1)(n));
  if (notebook) checks.push({ what: "photo du carnet cadeaux d'un autre membre", path: notebook, allowed: false });

  otherPhoto = (await db.collection('memberPhotos').limit(5).get()).docs.find((d) => d.id !== memberId);
} catch (e) {
  warn(`lecture des fichiers de la prod impossible (${e?.code ?? e?.message ?? e}).`);
}

// --- Read them as the phone would ---------------------------------------------------------------
// A network failure is not a refusal of the rules: only a warning.
async function statusOf(url, authorization) {
  try {
    return (await fetch(url, { headers: { Authorization: authorization } })).status;
  } catch (e) {
    warn(`réseau indisponible (${e?.message ?? e}).`);
  }
}

async function storageStatus(path) {
  return statusOf(`${STORAGE}/v0/b/${bucketName}/o/${encodeURIComponent(path)}`, `Firebase ${idToken}`);
}

const wrong = [];
// A check without such a file in production is said, so that a green never hides a missing one.
for (const what of ["photo de la gazette d'un autre membre", "couverture d'un voyage suivi", "photo d'album d'un voyage suivi, d'un autre membre", "photo du carnet cadeaux d'un autre membre"]) {
  if (!checks.some((c) => c.what === what)) console.log(`NON VÉRIFIÉ ${what} : aucun fichier de ce genre en prod pour ce membre`);
}
if (!otherPhoto) console.log("NON VÉRIFIÉ photo de profil d'un autre membre : aucune en prod");
for (const c of checks) {
  const status = await storageStatus(c.path);
  const ok = c.allowed ? status === 200 : status === 403;
  console.log(`${ok ? 'OK ' : 'ÉCHEC'} ${c.what} : ${c.allowed ? 'attendu lisible' : 'attendu refusé'}, réponse ${status}`);
  if (!ok) wrong.push(c.what);
}
if (otherPhoto) {
  const url = `${FIRESTORE}/v1/projects/${project}/databases/(default)/documents/memberPhotos/${otherPhoto.id}?mask.fieldPaths=updatedAt`;
  const status = await statusOf(url, `Bearer ${idToken}`);
  const ok = status === 200;
  console.log(`${ok ? 'OK ' : 'ÉCHEC'} photo de profil d'un autre membre : attendu lisible, réponse ${status}`);
  if (!ok) wrong.push("photo de profil d'un autre membre");
}

if (checks.length === 0 && !otherPhoto) warn('aucune photo trouvée à lire en production.');
if (wrong.length > 0) {
  console.log(`::error::La prod ne lit pas les photos comme prévu (${wrong.join(', ')}). ${ROLLBACK}`);
  process.exit(1);
}
console.log(`Contrôle de la prod : ${checks.length + (otherPhoto ? 1 : 0)} lecture(s) conformes sur 5.`);
