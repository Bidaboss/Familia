// Publishes a release APK for the family (docs/mise-a-jour.md), run by the "APK de publication"
// workflow with the service account key in GOOGLE_APPLICATION_CREDENTIALS:
// 1. refuses a version that is not newer than the one in config/app;
// 2. sends the APK to Firebase Storage, releases/familia-<versionCode>.apk (CADRAGE-1, 19/12): the
//    app downloads it from there with the member's Firebase sign-in (no more Drive since 20/12);
// 3. then announces the version in config/app, so the "Nouvelle version" banner only shows once
//    the file is there, with its place, size and SHA-256 the app checks when it downloads the APK
//    itself (PRD, récit 6 quater), and the texts of « Quoi de neuf ? » (docs/whats-new, récit 6
//    septies): a new file takes this version, the others keep theirs;
// 4. removes the older APKs of releases/, keeping this one and the one before.
// No dependency besides firebase-admin.
import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore } from 'firebase-admin/firestore';
import { getStorage } from 'firebase-admin/storage';
import { correctionsRelease, correctionTitles, dueFiles, isMilestone, mergeWhatsNew, parisToday, readWhatsNew } from './whats-new.mjs';

const apkPath = process.env.APK_PATH;
const versionCode = Number(process.env.VERSION_CODE);
const versionName = (process.env.VERSION_NAME ?? '').trim();
const projectId = process.env.PROJECT_ID;
// « Mise à jour obligatoire », the case of the workflow (maquette mise-a-jour v2, D): only then is
// config/app.minVersionCode written. Unticked, the minimum stays as it was (absent: nobody blocked).
const mandatory = process.env.MANDATORY === 'true';

function fail(message) {
  console.error(`::error::${message}`);
  process.exit(1);
}

if (!Number.isInteger(versionCode) || versionCode < 1) fail('Le numéro de version est introuvable (étape « Number the version »).');
if (!versionName) fail("Le nom de version est introuvable dans l'APK.");

// Read before anything changes: a bad file stops here, with every problem listed.
let whatsNewFiles;
try {
  whatsNewFiles = readWhatsNew(new URL('../../../docs/whats-new/', import.meta.url));
} catch (error) {
  fail(`Les textes de « Quoi de neuf ? » (docs/whats-new) ont un problème :\n${error.message}`);
}

initializeApp({ projectId });
const configApp = getFirestore().collection('config').doc('app');
const current = await configApp.get();
const published = current.get('latestVersionCode') ?? 0;
if (versionCode <= published) {
  fail(`La version ${published} est déjà annoncée et rien de nouveau n'a été fusionné depuis : il n'y a rien à publier.`);
}

// What was merged since the last version (l'admin le 20/11): the commits after config/app.latestCommit,
// or those of the last day the first time. Never blocks the publication.
function git(...args) {
  return execFileSync('git', args, { encoding: 'utf8' });
}
let headCommit = null;
let corrections = null;
try {
  headCommit = git('rev-parse', 'HEAD').trim();
  const since = current.get('latestCommit');
  const range = since ? [`${since}..HEAD`] : ['--since=24 hours ago', 'HEAD'];
  const titles = correctionTitles(git('log', '--format=%s', ...range).split('\n'));
  if (isMilestone(versionName)) {
    console.log(`Version ${versionName} : première d'une étape, sans carte de corrections.`);
  } else {
    corrections = correctionsRelease(titles, versionCode, versionName);
    console.log(`Corrections de cette version : ${titles.length}.`);
  }
} catch (error) {
  console.log(`Corrections non calculées (${error.message.split('\n')[0]}) : la version part sans elles.`);
}

// --- Send the APK to Firebase Storage, before anything is announced -----------------------------

const apk = readFileSync(apkPath);
// The default bucket (US-WEST1, in the free tier), where storage.rules lets a signed-in member read
// releases/ and nobody write: only this service account (Administrateur Firebase) sends there.
const bucket = getStorage().bucket(`${projectId}.firebasestorage.app`);
const storagePath = `releases/familia-${versionCode}.apk`;
try {
  await bucket.file(storagePath).save(apk, {
    resumable: false,
    contentType: 'application/vnd.android.package-archive',
    metadata: { cacheControl: 'private, max-age=31536000', metadata: { versionName } },
  });
} catch (error) {
  fail(`L'envoi de l'APK dans le stockage Firebase a échoué (${error.code ?? error.message}). Rien n'a été annoncé.`);
}
console.log(`APK envoyé dans le stockage Firebase : ${storagePath}.`);

// --- Announce the version ------------------------------------------------------------------------

await configApp.set({
  latestVersionCode: versionCode,
  latestVersionName: versionName,
  // The Drive is gone (CADRAGE-1): the old field goes with it.
  apkFileId: FieldValue.delete(),
  apkStoragePath: storagePath,
  apkSize: apk.length,
  apkSha256: createHash('sha256').update(apk).digest('hex'),
  // A file dated later waits for its own version (18/11: all files had taken the same number).
  whatsNew: mergeWhatsNew(current.get('whatsNew'), dueFiles(whatsNewFiles, parisToday()), versionCode, versionName, corrections),
  ...(headCommit ? { latestCommit: headCommit } : {}),
  ...(mandatory ? { minVersionCode: versionCode, minVersionName: versionName } : {}),
}, { merge: true });
console.log(`Version ${versionName} (${versionCode}) annoncée dans config/app.`);
if (mandatory) console.log(`Mise à jour obligatoire : les versions avant la ${versionName} sont bloquées.`);

// --- Keep only this APK and the one before in releases/ ------------------------------------------
// The one before stays for a phone that read config/app just before this publication. Never blocks:
// the version is already announced, a file left over is removed next time.
try {
  const [stored] = await bucket.getFiles({ prefix: 'releases/' });
  const old = stored
    .map((file) => ({ file, code: Number(/^releases\/familia-(\d+)\.apk$/.exec(file.name)?.[1]) }))
    .filter(({ code }) => Number.isInteger(code) && code < versionCode)
    .sort((a, b) => b.code - a.code)
    .slice(1);
  for (const { file } of old) await file.delete();
  if (old.length > 0) console.log(`Anciens APK retirés du stockage : ${old.map(({ file }) => file.name).join(', ')}.`);
} catch (error) {
  console.log(`::warning::Les anciens APK du stockage n'ont pas été retirés (${error.code ?? error.message}) : ce sera fait à la prochaine version.`);
}
