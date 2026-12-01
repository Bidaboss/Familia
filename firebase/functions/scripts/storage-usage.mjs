// Read-only measure of what takes room in Storage. Prints only totals per folder (the logs of a
// public repository are public): never a file name, an id or a person. Deletes nothing.
import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { getStorage } from 'firebase-admin/storage';

const projectId = process.env.PROJECT_ID;
initializeApp({ projectId, storageBucket: `${projectId}.firebasestorage.app` });
const db = getFirestore();
const bucket = getStorage().bucket();
const MB = (n) => (n / 1024 / 1024).toFixed(1);

const [files] = await bucket.getFiles({ autoPaginate: true });
const rows = files.map((f) => ({ name: f.name, size: Number(f.metadata.size ?? 0), created: f.metadata.timeCreated ?? '' }));

const total = rows.reduce((s, r) => s + r.size, 0);
console.log(`Bucket par défaut : ${rows.length} fichiers, ${MB(total)} Mo`);

const kindOf = (name) => (name.endsWith('-thumb.jpg') ? 'vignette' : name.endsWith('.jpg') ? 'photo' : name.endsWith('.mp4') ? 'video' : name.endsWith('.m4a') ? 'son' : name.endsWith('.pdf') ? 'pdf' : 'autre');
const byFolder = new Map();
for (const r of rows) {
  const top = r.name.split('/')[0];
  const f = byFolder.get(top) ?? { files: 0, bytes: 0, kinds: {}, big: 0 };
  f.files += 1;
  f.bytes += r.size;
  const k = kindOf(r.name);
  f.kinds[k] = f.kinds[k] ?? { n: 0, bytes: 0 };
  f.kinds[k].n += 1;
  f.kinds[k].bytes += r.size;
  if (k === 'photo' && r.size > 600 * 1024) f.big += 1;
  byFolder.set(top, f);
}
console.log('\nPar dossier (du plus lourd au plus léger) :');
for (const [top, f] of [...byFolder].sort((a, b) => b[1].bytes - a[1].bytes)) {
  const kinds = Object.entries(f.kinds).map(([k, v]) => `${k} ${v.n} (${MB(v.bytes)} Mo)`).join(', ');
  console.log(`- ${top} : ${f.files} fichiers, ${MB(f.bytes)} Mo [${kinds}]${f.big ? `, photos > 600 Ko : ${f.big}` : ''}`);
}

// Size of the photos: are they the reduced ones (about 300 Ko) or originals?
const photos = rows.filter((r) => kindOf(r.name) === 'photo').map((r) => r.size).sort((a, b) => a - b);
if (photos.length) {
  const q = (p) => MB(photos[Math.min(photos.length - 1, Math.floor(p * photos.length))]);
  console.log(`\nPhotos : médiane ${q(0.5)} Mo, 90 % sous ${q(0.9)} Mo, la plus lourde ${MB(photos.at(-1))} Mo`);
}

// By day of upload, the heaviest days.
const byDay = new Map();
for (const r of rows) byDay.set(r.created.slice(0, 10), (byDay.get(r.created.slice(0, 10)) ?? 0) + r.size);
console.log('\nJours les plus lourds :');
for (const [day, bytes] of [...byDay].sort((a, b) => b[1] - a[1]).slice(0, 8)) console.log(`- ${day} : ${MB(bytes)} Mo`);

// Files whose document is gone (orphans): counted, never deleted.
const exists = new Map();
const docExists = async (path) => {
  if (!exists.has(path)) exists.set(path, (await db.doc(path).get()).exists);
  return exists.get(path);
};
const albumSlots = new Map();
const slotsOf = async (kind, id) => {
  const key = `${kind}/${id}`;
  if (!albumSlots.has(key)) {
    const snap = await db.collection(`${kind}/${id}/photos`).get();
    albumSlots.set(key, new Set(snap.docs.map((d) => `${d.get('authorId')}/${d.get('slot')}`)));
  }
  return albumSlots.get(key);
};
const parentDoc = (parts) => {
  const [top] = parts;
  if (['gazettePosts', 'goodNews', 'capsules', 'whoIsIt'].includes(top) && parts.length >= 4) return `${top}/${parts[2]}`;
  if (['events', 'trips', 'recipes', 'giftLists'].includes(top) && parts.length >= 3) return `${top}/${parts[1]}`;
  return null;
};
const orphans = new Map();
for (const r of rows) {
  const parts = r.name.split('/');
  let orphan = false;
  try {
    const parent = parentDoc(parts);
    if (parent && !(await docExists(parent))) orphan = true;
    else if ((parts[0] === 'events' || parts[0] === 'trips') && parts.length === 4 && /^\d+(-thumb)?\.jpg$/.test(parts[3])) {
      const slot = parts[3].replace('-thumb', '').replace('.jpg', '');
      if (!(await slotsOf(parts[0], parts[1])).has(`${parts[2]}/${slot}`)) orphan = true;
    }
  } catch (e) {
    continue;
  }
  if (orphan) {
    const o = orphans.get(parts[0]) ?? { n: 0, bytes: 0 };
    o.n += 1;
    o.bytes += r.size;
    orphans.set(parts[0], o);
  }
}
console.log('\nFichiers dont le document n’existe plus (orphelins, rien supprimé) :');
if (!orphans.size) console.log('- aucun');
for (const [top, o] of orphans) console.log(`- ${top} : ${o.n} fichiers, ${MB(o.bytes)} Mo`);

// The other buckets of the project (sources of the functions, etc.), when the account may list them.
try {
  const [buckets] = await bucket.storage.getBuckets();
  console.log('\nAutres buckets du projet :');
  for (const b of buckets) {
    if (b.name === bucket.name) continue;
    const [bf] = await b.getFiles({ autoPaginate: true });
    const bytes = bf.reduce((s, f) => s + Number(f.metadata.size ?? 0), 0);
    console.log(`- ${b.name.replace(projectId, 'PROJET')} (${b.metadata.location}) : ${bf.length} fichiers, ${MB(bytes)} Mo`);
  }
} catch (e) {
  console.log(`\nAutres buckets : pas le droit de les lister (${e.code ?? e.message})`);
}

// What the « Suivi et coûts » card reads: Cloud Monitoring, storage total_bytes, by bucket and type.
const short = (name) => (name ?? '?').replace(projectId, 'PROJET').replace(/\d{6,}/, 'N');
try {
  const { applicationDefault } = await import('firebase-admin/app');
  const token = (await applicationDefault().getAccessToken()).access_token;
  const end = new Date();
  const start = new Date(end.getTime() - 2 * 86_400_000);
  for (const type of ['storage.googleapis.com/storage/v2/total_bytes', 'storage.googleapis.com/storage/total_bytes']) {
    const params = new URLSearchParams({ filter: `metric.type = "${type}"`, 'interval.startTime': start.toISOString(), 'interval.endTime': end.toISOString() });
    const res = await fetch(`https://monitoring.googleapis.com/v3/projects/${projectId}/timeSeries?${params}`, { headers: { Authorization: `Bearer ${token}` } });
    const body = await res.json();
    console.log(`\nMonitoring ${type.split('/').slice(-2).join('/')} (${res.status}) :`);
    if (!res.ok) { console.log(`- ${body.error?.message ?? 'erreur'}`.slice(0, 200)); continue; }
    for (const s of body.timeSeries ?? []) {
      const v = Number(s.points?.[0]?.value?.int64Value ?? s.points?.[0]?.value?.doubleValue ?? 0);
      const labels = Object.entries(s.metric?.labels ?? {}).map(([k, x]) => `${k}=${x}`).join(' ');
      console.log(`- ${short(s.resource?.labels?.bucket_name)} [${labels}] : ${MB(v)} Mo`);
    }
  }
} catch (e) {
  console.log(`\nMonitoring : ${String(e.message ?? e).slice(0, 200)}`);
}

// Soft-deleted files (kept 7 days by Google after a delete, and billed).
try {
  const [buckets] = await bucket.storage.getBuckets();
  console.log('\nFichiers supprimés mais gardés par Google (suppression réversible) :');
  for (const b of buckets) {
    const [sd] = await b.getFiles({ softDeleted: true, autoPaginate: true });
    const bytes = sd.reduce((s, f) => s + Number(f.metadata.size ?? 0), 0);
    console.log(`- ${short(b.name)} : ${sd.length} fichiers, ${MB(bytes)} Mo, rétention ${b.metadata.softDeletePolicy?.retentionDurationSeconds ?? '?'} s`);
  }
} catch (e) {
  console.log(`- impossible : ${String(e.message ?? e).slice(0, 200)}`);
}
