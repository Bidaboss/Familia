// Bug 20/12 (« les vidéos n'apparaissent pas dans les albums »): the videos published in the gazette
// get their line in Albums (albumPhotos, Moments of their month or the album of their event), as
// postLines now gives them to each new publication. This adds the lines of the videos published
// before, once, in every family: addLine leaves a line already there as it is. Run by « Publier
// Firebase » once the functions are built; config/rattrapages.postVideoLines marks it done, so later
// runs read one document. Nothing about the people is written to the logs, only counts.
import { initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore } from 'firebase-admin/firestore';
import familyScope from '../lib/src/familyScope.js';
import albumIndex from '../lib/src/albumIndex.js';

initializeApp({ projectId: process.env.PROJECT_ID });
const root = getFirestore();
const mark = root.collection('config').doc('rattrapages');
if ((await mark.get()).get('postVideoLines')) {
  console.log('Vidéos de la gazette dans Albums : rattrapage déjà fait.');
  process.exit(0);
}
const families = await root.collection('families').listDocuments();
const dbs = [root, ...families.map((f) => familyScope.scopedFirestore(root, f.id))];
let posts = 0;
let added = 0;
for (const db of dbs) {
  for (const post of (await db.collection('gazettePosts').get()).docs) {
    const videoIds = post.get('videoIds');
    if (!Array.isArray(videoIds) || videoIds.length === 0) continue;
    posts++;
    for (const line of albumIndex.postLines(post.id, post.data())) {
      if (!line.path.endsWith('.mp4')) continue;
      if (await albumIndex.addLine(db, line)) added++;
    }
  }
}
await mark.set({ postVideoLines: FieldValue.serverTimestamp() }, { merge: true });
console.log(`Vidéos de la gazette dans Albums : ${added} vidéo(s) ajoutée(s), ${posts} publication(s) relue(s).`);
