// « Notre année 2026 » dans la gazette (récit 154): the 31/12, one tile in the gazette of each
// family opens the story of its year (« Notre année », récit 55, in Albums since récit 143).
//
//   yearTiles/{AAAA}   written by the functions only, read by the members. One document per year
//                      and per family: { year, createdAt }. Its J'aime live on the thread
//                      « year:{AAAA} » of gazetteThreads; no comment, no mention.
//
// Written in arrivalReminder (every 30 min), with no new onSchedule: the first run of the 31/12
// from 6 h in Paris creates it; every other run of that day reads that it is there and stops. The
// other days, nothing is read. Since arrivalReminder runs once per family (familyScope), another
// family gets its own document under families/{fid}/yearTiles/, never the one of today's family.
// No notice, nothing in the résumé (récit 154).

import { FieldValue, type Firestore } from 'firebase-admin/firestore';
import { parisDay } from './logic';
import { parisHour } from './thisDay';

export const YEAR_TILES = 'yearTiles';

/** From this hour in Paris, the 31/12, the tile is written (the hour of « Image du jour »). */
export const YEAR_TILE_HOUR = 6;

/** The first year told: Familia started in November 2026 (FIRST_REVIEW_YEAR in the app). */
export const FIRST_YEAR_TILE = 2026;

/** The year whose tile is due at [now]: the 31/12 from 6 h in Paris, from 2026; else null. */
export function yearTileDue(now: Date): number | null {
  const day = parisDay(now);
  if (!day.endsWith('-12-31') || parisHour(now) < YEAR_TILE_HOUR) return null;
  const year = Number(day.slice(0, 4));
  return year >= FIRST_YEAR_TILE ? year : null;
}

/**
 * Writes the tile of the year when it is due and not written yet. Returns the year written, or
 * null (not the day, already there, or another run wrote it in between).
 */
export async function writeYearTile(db: Firestore, now: Date): Promise<number | null> {
  const year = yearTileDue(now);
  if (year === null) return null;
  const ref = db.collection(YEAR_TILES).doc(String(year));
  if ((await ref.get()).exists) return null;
  try {
    await ref.create({ year, createdAt: FieldValue.serverTimestamp() });
  } catch (e) {
    // ALREADY_EXISTS (6): another run wrote it in between. Anything else goes to the logs.
    if ((e as { code?: unknown })?.code !== 6) console.error('yearTile write', year, e);
    return null;
  }
  return year;
}
