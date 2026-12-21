// « Rappel du départ » (récit 112, règle 46): for a flight, a train, a bus or a boat (récit 125), the participants with
// the app are reminded the day before from 18 h in Paris, and on the morning of the day from 7 h.
// The morning one is skipped when the departure is before 9 h (the evening one was enough, nobody is
// woken up) or already past. Sent by arrivalReminder, every 30 minutes: no new task. remindersSent
// keeps what went out, once per step and per kind. deliver() applies the settings of each one, the
// quiet hours and the cap of notices per hour.
//
// The hours are read where the step leaves (audit 21/12, F12): departTime is the local time of the
// place of departure, which is the place of the step before (its lat/lng, found by the phone). A
// return flight from Montréal at 10 h rings at 7 h and 18 h in Montréal, not at 1 h. Without a
// step before with a position (the first step leaves from home), Paris, as before.
import tzLookup from '@photostructure/tz-lookup';
import type { Firestore, QueryDocumentSnapshot } from 'firebase-admin/firestore';
import { Timestamp } from 'firebase-admin/firestore';
import { addDays, formatTime, parisDay, type Notice } from './logic';
import { deliver, type AnySender } from './prefs';
import { loadMembers } from './store';
import { withApp, type TripData } from './trips';
import { inRootFamily } from './families';

/** The steps that leave: a flight, a train, a bus or a boat (récit 125). */
export const DEPARTURE_TYPES = ['flight', 'train', 'bus', 'boat'] as const;
/** From this hour in Paris, the day before. */
export const EVE_HOUR = 18;
/** From this hour in Paris, on the day. */
export const MORNING_HOUR = 7;
/** A departure before this time has only the reminder of the day before. */
export const MORNING_EARLIEST = '09:00';

export type DepartureKind = 'eve' | 'morning';

export interface DepartureStep {
  type: string;
  place: string;
  departDate: string;
  departTime: string | null;
  lat?: number | null;
  lng?: number | null;
}

export const HOME_ZONE = 'Europe/Paris';

/** The time zone at [lat], [lng], or Paris when the place has no position or the lookup fails. */
export function zoneAt(lat: unknown, lng: unknown): string {
  if (typeof lat !== 'number' || typeof lng !== 'number' || !Number.isFinite(lat) || !Number.isFinite(lng)) return HOME_ZONE;
  try {
    return tzLookup(lat, lng);
  } catch {
    return HOME_ZONE;
  }
}

/** Where [step] leaves from: the step just before it in the trip (by day and time of departure). */
export function stepBefore<T extends DepartureStep>(steps: T[], step: T): T | null {
  const key = (s: DepartureStep) => `${s.departDate} ${s.departTime ?? '99:99'}`;
  const before = steps.filter((s) => s !== step && key(s) < key(step)).sort((a, b) => key(a).localeCompare(key(b)));
  return before.at(-1) ?? null;
}

/** The time zone [step] leaves in: that of the place of the step before, or Paris. */
export function departureZone<T extends DepartureStep>(steps: T[], step: T): string {
  const before = stepBefore(steps, step);
  return before ? zoneAt(before.lat, before.lng) : HOME_ZONE;
}

const WORDS: Record<string, string> = { flight: 'Vol', train: 'Train', bus: 'Bus', boat: 'Bateau' };

/** « Corse : départ demain », « Vol pour Ajaccio à 8 h 15. » */
export function departureNotice(tripId: string, trip: Pick<TripData, 'title'>, step: DepartureStep, kind: DepartureKind): Notice {
  const when = kind === 'eve' ? 'demain' : "aujourd'hui";
  const at = step.departTime ? ` à ${formatTime(step.departTime)}` : '';
  return {
    channel: 'trips',
    title: `${trip.title} : départ ${when}`,
    body: `${WORDS[step.type] ?? 'Départ'} pour ${step.place}${at}.`,
    tripId,
  };
}

/**
 * Whether [step] has a reminder of [kind] due at [hhmm] (local time where it leaves, « 07:30 »): a flight, a train
 * or a bus, and for the morning one, a departure from 9 h that has not left yet.
 */
export function departureDue(step: DepartureStep, kind: DepartureKind, hhmm: string): boolean {
  if (!(DEPARTURE_TYPES as readonly string[]).includes(step.type)) return false;
  if (kind === 'eve') return true;
  if (step.departTime == null) return true;
  return step.departTime >= MORNING_EARLIEST && step.departTime > hhmm;
}

/** The kind of reminder to look for at [now] in [zone], with the day of the departures: none outside the hours. */
export function departureWindow(now: Date, zone: string = HOME_ZONE): { kind: DepartureKind; day: string; hhmm: string }[] {
  const hhmm = new Intl.DateTimeFormat('en-GB', { timeZone: zone, hour: '2-digit', minute: '2-digit', hourCycle: 'h23' }).format(now);
  const hour = Number(hhmm.slice(0, 2));
  const today = new Intl.DateTimeFormat('en-CA', { timeZone: zone, year: 'numeric', month: '2-digit', day: '2-digit' }).format(now);
  const windows: { kind: DepartureKind; day: string; hhmm: string }[] = [];
  if (hour >= MORNING_HOUR) windows.push({ kind: 'morning', day: today, hhmm });
  if (hour >= EVE_HOUR) windows.push({ kind: 'eve', day: addDays(today, 1), hhmm });
  return windows;
}

/** The reminders of departure due at [now] that no earlier run sent. */
export async function sendDepartureReminders(db: Firestore, send: AnySender<Notice>, now: Date): Promise<number> {
  let sent = 0;
  let members: Awaited<ReturnType<typeof loadMembers>> | null = null;
  // The day in Paris, give or take: elsewhere in the world, the day of departure can be a day off.
  const today = parisDay(now);
  const steps = await db.collectionGroup('steps').where('departDate', '>=', addDays(today, -1)).where('departDate', '<=', addDays(today, 2)).get();
  const tripSteps = new Map<string, Promise<(DepartureStep & { id: string })[]>>();
  for (const stepDoc of steps.docs) {
    const tripRef = stepDoc.ref.parent.parent;
    // Only the steps of a trip: another collection called « steps » would never be touched.
    if (!tripRef || tripRef.parent.id !== 'trips' || !inRootFamily(stepDoc.ref)) continue;
    const step = stepDoc.data() as DepartureStep;
    if (!(DEPARTURE_TYPES as readonly string[]).includes(step.type)) continue;
    if (!tripSteps.has(tripRef.path)) {
      tripSteps.set(tripRef.path, tripRef.collection('steps').get().then((all) => all.docs.map(asStep)));
    }
    const all = await tripSteps.get(tripRef.path)!;
    const self = all.find((s) => s.id === stepDoc.id) ?? asStep(stepDoc);
    const zone = departureZone(all, self);
    for (const { kind, day, hhmm } of departureWindow(now, zone)) {
      if (step.departDate !== day || !departureDue(step, kind, hhmm)) continue;
      const tripDoc = await tripRef.get();
      if (!tripDoc.exists) continue;
      const trip = tripDoc.data() as TripData;
      members ??= await loadMembers(db);
      const recipients = withApp(members, trip.participantIds ?? [], null);
      if (recipients.length === 0) continue;
      try {
        await db.collection('remindersSent').doc(`depart_${kind}_${tripRef.id}_${stepDoc.id}`).create({
          expireAt: Timestamp.fromMillis(now.getTime() + 3 * 24 * 60 * 60 * 1000),
        });
      } catch {
        continue; // Already sent by an earlier run.
      }
      const notice = departureNotice(tripRef.id, trip, step, kind);
      // Abroad, 18 h or 7 h there can be the night in Paris: it must not wait for 8 h in Paris.
      sent += await deliver(db, send, recipients, zone === HOME_ZONE ? notice : { ...notice, awake: true }, now);
    }
  }
  return sent;
}

const asStep = (d: QueryDocumentSnapshot) => ({ ...(d.data() as DepartureStep), id: d.id });
