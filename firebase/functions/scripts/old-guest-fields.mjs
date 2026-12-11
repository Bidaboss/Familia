// Audit d'étanchéité R1 and AUDIT-14 (11/12/2026): the guestNames and guestFamilies written on a trip
// before audit F1 (readable by all its followers) leave every trip of every family, their names and
// families moved to trips/{t}/guests (moveOldGuestFields, the code of the server). Run by « Publier
// Firebase » once the functions are built; when none is left it only reads the trips (one read each).
// Nothing about the people is written to the logs, only counts.
import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import tripGuests from '../lib/src/tripGuests.js';

initializeApp({ projectId: process.env.PROJECT_ID });
const db = getFirestore();
const families = await db.collection('families').listDocuments();
const folders = [db.collection('trips'), ...families.map((f) => f.collection('trips'))];
let trips = 0;
let cleaned = 0;
for (const folder of folders) {
  for (const trip of (await folder.get()).docs) {
    trips++;
    const data = trip.data();
    if (data.guestNames === undefined && data.guestFamilies === undefined) continue;
    await tripGuests.moveOldGuestFields(trip.ref, data);
    cleaned++;
  }
}
console.log(`Anciens invités : ${cleaned} voyage(s) nettoyé(s) sur ${trips}.`);
