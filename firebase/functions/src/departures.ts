// « Rappel du départ » (récit 112, règle 46; AUDIT-31): for a flight, a train, a bus or a boat (récit 125), the
// participants with the app are reminded the day before from 19 h, and on the day 3 h before the departure, never
// before 6 h. The morning one is skipped when the departure is before 9 h (the evening one was enough,
// nobody is woken up) or already past. Sent by arrivalReminder, every 30 minutes: no new task. remindersSent
// keeps what went out, once per step and per kind. deliver() applies the settings of each one, but
// neither the night (« demain » said at 8 h the next day would be wrong) nor the cap of notices per hour.
//
// The hours are read where the step leaves (audit 21/12, F12): departTime is the local time of the
// place of departure, which is the place of the step before (its lat/lng, found by the phone). A
// return flight from Montréal at 10 h rings at 19 h and 7 h in Montréal, not at 1 h. Without a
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
/** From this hour where the step leaves, the day before. */
export const EVE_HOUR = 19;
/** Never before this hour where the step leaves, on the day. */
export const MORNING_HOUR = 6;
/** On the day, this many hours before the departure. */
export const MORNING_LEAD_HOURS = 3;
/** On the day, when the step has no time of departure. */
export const MORNING_NO_TIME = '07:00';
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
  note?: string | null;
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

/** The two towns of a transport, « Nantes → Lisbonne » (StepForm.kt, routeParts); one town alone is where it goes. */
function townsOf(place: string): { from: string | null; to: string } {
  const [from, to] = place.split(/\s*(?:→|->)\s*/, 2);
  return to ? { from, to } : { from: null, to: from };
}

const sameTown = (a: string, b: string) => a.trim().localeCompare(b.trim(), 'fr', { sensitivity: 'base' }) === 0;

const leaves = (type: string) => (DEPARTURE_TYPES as readonly string[]).includes(type);

/**
 * Whether [step] goes home: it leaves on the last day of the trip, or it arrives in the town the
 * first transport left, with no other transport nor destination after it. Never in doubt: « retour » is then not said.
 */
export function isReturn<T extends DepartureStep>(trip: { startDate?: string; endDate?: string }, steps: T[], step: T): boolean {
  const key = (s: DepartureStep) => `${s.departDate} ${s.departTime ?? '99:99'}`;
  if (trip.startDate && trip.endDate && trip.endDate > trip.startDate && step.departDate >= trip.endDate) return true;
  const moves = steps.filter((s) => leaves(s.type) || s.type === 'car').sort((a, b) => key(a).localeCompare(key(b)));
  const home = moves.length > 0 && moves[0] !== step ? townsOf(moves[0].place).from : null;
  if (!home || !sameTown(home, townsOf(step.place).to)) return false;
  return !steps.some((s) => s !== step && key(s) > key(step) && (moves.includes(s) || s.type === 'lodging'));
}

/** Two capitals before a number that are no airline: « LE 10 juillet », « CB 1234 ». */
const NOT_AIRLINES = new Set(['LE', 'DU', 'AU', 'ET', 'EN', 'DE', 'LA', 'CB']);

/**
 * The number of a flight, a train or a bus in the note of [step] (« numéro de train, de vol… », no
 * field of its own): « AF 1234 », « 6201 ». Null when none is sure: a seat, a price or a plane is never said as a number.
 */
export function departureNumber(step: Pick<DepartureStep, 'type' | 'note'>): string | null {
  const note = step.note ?? '';
  if (step.type === 'flight') {
    // An airline with a digit (U2, 3O) asks for 3 digits: « A320 » is a plane.
    for (const m of note.matchAll(/\b(?:([A-Z]{2}) ?(\d{2,4})|([A-Z]\d|\d[A-Z]) ?(\d{3,4}))\b/g)) {
      const airline = m[1] ?? m[3];
      if (!NOT_AIRLINES.has(airline)) return `${airline} ${m[2] ?? m[4]}`;
    }
    return null;
  }
  const words = { train: 'train|tgv|inoui|ouigo|ter|intercités|eurostar|ice', bus: 'bus|flixbus|blablacar' }[step.type];
  if (!words) return null;
  return note.match(new RegExp(`\\b(?:${words})\\b[^\\d\\n]{0,12}?(\\d{3,5})\\b(?!\\s*(?:€|eur|km|min))`, 'i'))?.[1] ?? null;
}

const WORDS: Record<string, string> = { flight: 'vol', train: 'train', bus: 'bus', boat: 'bateau' };

/** « Demain : vol AF 1234 à 7 h 10 », « Nantes → Lisbonne · Portugal »; [back]: « Demain, retour : … ». A tap opens the step. */
export function departureNotice(tripId: string, trip: Pick<TripData, 'title'>, stepId: string, step: DepartureStep, kind: DepartureKind, back: boolean): Notice {
  const when = `${kind === 'eve' ? 'Demain' : 'Aujourd’hui'}${back ? ', retour' : ''}`;
  const what = [WORDS[step.type] ?? 'départ', departureNumber(step)].filter(Boolean).join(' ');
  const at = step.departTime ? ` à ${formatTime(step.departTime)}` : '';
  return {
    channel: 'trips',
    title: `${when}\u00a0: ${what}${at}`,
    body: `${step.place} · ${trip.title}`,
    tripId,
    stepId,
    // Not `direct`, which would also ring for who turned the trips off.
    awake: true,
    uncapped: true,
  };
}

/** When the morning reminder of a departure at [departTime] goes out: 3 h before, at the run of :00 or :30 just before. */
function morningTime(departTime: string | null): string {
  if (departTime == null) return MORNING_NO_TIME;
  const [h, m] = departTime.split(':').map(Number);
  const hour = Math.max(h - MORNING_LEAD_HOURS, 0);
  return `${String(hour).padStart(2, '0')}:${m < 30 ? '00' : '30'}`;
}

/**
 * Whether [step] has a reminder of [kind] due at [hhmm] (local time where it leaves, « 07:30 »): a flight, a train,
 * a bus or a boat, and for the morning one, a departure from 9 h, less than 3 h away, that has not left yet.
 */
export function departureDue(step: DepartureStep, kind: DepartureKind, hhmm: string): boolean {
  if (!leaves(step.type)) return false;
  if (kind === 'eve') return true;
  if (hhmm < morningTime(step.departTime)) return false;
  return step.departTime == null || (step.departTime >= MORNING_EARLIEST && step.departTime > hhmm);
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
    if (!leaves(step.type)) continue;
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
      const trip = tripDoc.data() as TripData & { startDate?: string; endDate?: string };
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
      const notice = departureNotice(tripRef.id, trip, stepDoc.id, step, kind, isReturn(trip, all, self));
      sent += await deliver(db, send, recipients, notice, now);
    }
  }
  return sent;
}

const asStep = (d: QueryDocumentSnapshot) => ({ ...(d.data() as DepartureStep), id: d.id });
