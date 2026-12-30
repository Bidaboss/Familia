// L'admin, 30/12: the photos of the « Qui est-ce ? » have one album of their own (whoisit:all) instead
// of Moments. The new ones go there by themselves (whoIsItLine); this moves those revealed before,
// once, in every family. Run by « Publier Firebase » once the functions are published;
// config/rattrapages.whoIsItAlbum marks it done, so later runs read one document. Nothing about the
// people is written to the logs, only counts.
import { initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore } from 'firebase-admin/firestore';
import familyScope from '../lib/src/familyScope.js';
import albumIndex from '../lib/src/albumIndex.js';

initializeApp({ projectId: process.env.PROJECT_ID });
const root = getFirestore();
const mark = root.collection('config').doc('rattrapages');
if ((await mark.get()).get('whoIsItAlbum')) {
  console.log('Album des « Qui est-ce ? » : rattrapage déjà fait.');
  process.exit(0);
}
const families = await root.collection('families').listDocuments();
const dbs = [root, ...families.map((f) => familyScope.scopedFirestore(root, f.id))];
let gathered = 0;
for (const db of dbs) gathered += await albumIndex.gatherWhoIsIt(db);
await mark.set({ whoIsItAlbum: FieldValue.serverTimestamp() }, { merge: true });
console.log(`Album des « Qui est-ce ? » : ${gathered} photo(s) rangée(s).`);
