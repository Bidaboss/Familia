// Récit 157 (« déjà commenté », 19/12/2026): the cards of the gazette learn who already wrote a
// comment (gazetteThreads/{id}.commenterIds, kept by the server from now on). This fills it once for
// the comments written before, in every family: the threads of the gazette, then the events and the
// recipes, whose comments live under their own document. Run by « Publier Firebase » once the
// functions are built; config/rattrapages.commenterIds marks it done, so later runs read one document.
// Nothing about the people is written to the logs, only counts.
import { initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore } from 'firebase-admin/firestore';
import familyScope from '../lib/src/familyScope.js';
import gazetteThreads from '../lib/src/gazetteThreads.js';

initializeApp({ projectId: process.env.PROJECT_ID });
const root = getFirestore();
const mark = root.collection('config').doc('rattrapages');
if ((await mark.get()).get('commenterIds')) {
  console.log('Déjà commenté : rattrapage déjà fait.');
  process.exit(0);
}
const families = await root.collection('families').listDocuments();
const dbs = [root, ...families.map((f) => familyScope.scopedFirestore(root, f.id))];
let threads = 0;
let owners = 0;
for (const db of dbs) {
  for (const thread of await db.collection('gazetteThreads').listDocuments()) {
    const kind = thread.id.split(':')[0];
    if (kind === 'event' || kind === 'recipe') continue;
    await gazetteThreads.refreshGazetteThread(db, thread.id);
    threads++;
  }
  for (const event of await db.collection('events').listDocuments()) {
    await gazetteThreads.refreshOwnCommenters(db, { event: event.id });
    owners++;
  }
  for (const recipe of await db.collection('recipes').listDocuments()) {
    await gazetteThreads.refreshOwnCommenters(db, { recipe: recipe.id });
    owners++;
  }
}
await mark.set({ commenterIds: FieldValue.serverTimestamp() }, { merge: true });
console.log(`Déjà commenté : ${threads} fil(s) de la gazette et ${owners} événement(s) ou recette(s) relus.`);
