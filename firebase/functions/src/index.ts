// Familia Cloud Functions (lot 8), in Europe (europe-west1). The logic is in logic.ts and
// store.ts; this file only wires it to Firebase.

import { initializeApp } from 'firebase-admin/app';
import { setGlobalOptions } from 'firebase-functions/v2';
// Plusieurs familles (récit 145): these come from familyScope.ts, which gives every trigger its twin
// for another family (families/{fid}/…) and runs the scheduled ones for each family; outside a
// twin they are the plain Firebase ones (see exportTwins at the end of this file).
import {
  exportTwins, getFirestore, getMessaging, getStorage,
  onDocumentCreated, onDocumentCreatedWithAuthContext, onDocumentDeleted, onDocumentDeletedWithAuthContext, onDocumentUpdated,
  inFamilyOf, onDocumentUpdatedWithAuthContext, onDocumentWritten, onDocumentWrittenWithAuthContext, onSchedule, ROOT_FAMILY, servedFamily,
} from './familyScope';
import { catchUpTravelPlaceCopies, syncTravelPlaceCopies } from './travelPlaces';
import { sendDepartureReminders } from './departures';
import { type Deleted, type DeletedAuth, runParts, runWritten, type Updated, type UpdatedAuth, type Written } from './triggerParts';
import { HttpsError as CallError, onCall, onRequest } from 'firebase-functions/v2/https';
import { GuestMediaRefused, guestTripLinks, guestTripPeople } from './guestMedia';
import { beforeUserCreated, HttpsError } from 'firebase-functions/v2/identity';
import { mayCreateAccount, NOT_IN_FAMILY } from './signupGate';
import { adoptIfSignedIn, adoptPendingGuest, dropGuests, guestsChanged, guestsToDrop, moveOldGuestFields, pendingGuestAllowed, pendingMemberId } from './tripGuests';
import { getFirestore as adminFirestore, type DocumentData } from 'firebase-admin/firestore';
import { CARD_FIELDS, syncCard, syncPhoto } from './cardSync';
import { deleteCalendarFeedOf, feedFor } from './calendarFeed';
import { albumPhotoFiles, cleanAfterAlbumPhoto, type AlbumKind, type AlbumPhotoData } from './albumPhotos';
import {
  addLine, albumRecordLine, onAlbumAccessChanged, onLineWritten, removeGrimaceCopies, removePostPhoto, onTripChangedForAlbums, postLines,
  refreshAlbum, removeLinesOf, sendBackMovedPhotos,
} from './albumIndex';
import { announceDueWhoIsIt, announceWhoIsItIfRevealed, onWhoIsItGuess } from './whoIsItReveal';
import { advanceTales, bringBackTale, deleteTaleStateOf, hideTaleLine, skipTale, skipToEnd, startTale, voteTaleEnd, writeTale, writeTaleEnd, type TaleCaller } from './tales';
import { custodyNeedsRead, fetchIcs, readCustody } from './custody';
import { fetchFeed, readThisDay } from './thisDay';
import { writeYearTile } from './yearTile';
import { bringChanges, moveBringList, sendBringNotices, syncBringList } from './bringLists';
import { ruleLabel, syncSeries, writtenBySeries, type SeriesData } from './series';
import { clearRidesOf, clearRidesOfMember, onRideChanged, type RideData } from './carpool';
import {
  deleteClaimShares, deleteItemContributions, deleteGiftListContent, deleteMemberGiftLists, GiftItemData, onGiftItemChanged,
  sendBirthdayGiftReminders, updateSharesTotal,
} from './gifts';
import { countLeftovers, deleteLeftovers, openDueCapsules } from './capsules';
import { CommentData, deleteCommentMutesOf, deleteEventComments, onCommentCreated } from './comments';
import { removeKinFromTree, removeMemberFromTree } from './genealogy';
import { notifyEventMentions } from './mentions';
import { checkConsumptionIfDue } from './consumption';
import { CrashData, onCrashReported } from './crashes';
import { FeedbackData, onFeedbackChanged, onFeedbackCreated, screenshotToDelete } from './feedback';
import { deleteJoinMeOf, JoinMeData, onJoinMeCreated } from './joinMe';
import { AnnouncementData, deleteAnnouncementsOf, onAnnouncementCreated } from './announcements';
import { closeDuePolls, closeEventPolls, deletePollVotes, deleteVotesOf, onHelpVoteWritten, onPollClosed, onPollCreated, PollData, pollOfEvent, remapVotes, VoteData } from './polls';
import { cloudMonitoring } from './monitoring';
import { deleteMemberNotebook, syncNotebookEntry, syncNotebookItem } from './notebook';
import {
  deleteReactionDigest, FileRemover, GoodNewsData, GoodNewsNotice, GoodNewsSender, onGoodNewsEdited, onGoodNewsPublished,
  newReactorIds, onGoodNewsReacted, onGoodNewsRemoved, sendReactionDigests,
} from './goodNews';
import { actorUid, changeNotice, EventData, hasVisibleChange, isHalfHourRun, Member, Notice, parisDay } from './logic';
import { comingMembers, deleteEventAnswers, loadMembers, deleteMemberData, memberForUid, notify, notifyChange, releaseBringOf, Sender, sendDayBeforeReminders } from './store';
import { deleteExpenseBook, ExpenseData, historyEntry, writeExpenseHistory } from './expenses';
import {
  addTripPhotoToBurst, deleteStepFilms, endFilmFile, EndFilmData, notifyEndFilm, sendStoryReminders, isEmptyStory, notifyStory, removedStoryVideoFiles, StoryData, storyVideoFiles, deleteStepVoiceNotes, FilmData, filmFile, notifyFilm, deleteStepWord, deleteStepCover, deleteTripContents, isNewArrival, notifyArrival, sendArrivalReminders, StepData,
  sendTripPhotoDigests, TripDocumentData, tripDocumentFile, voiceNoteFile,
} from './trips';
import {
  countGesture, deleteSouvenirsOf, giveSouvenir, giveYearSouvenirs, souvenirMark,
} from './souvenirs';
import { queueAlbumInvitations } from './albumInvites';
import { deleteDigestOf, sendDigests } from './digest';
import { onDefiPost, onDefiPostEdited, runDefis } from './defis';
import { sendWeeklyRecap } from './recap';
import { deleteGazetteThreadsOfThing, refreshGazetteThread, refreshOwnCommenters } from './gazetteThreads';
import { clearEndedPostPlaces, GazettePostData, onGazettePostRemoved } from './gazettePosts';
import { GazetteCommentData, GazettePostNoticeData, notifyGazetteComment, notifyGazettePostMentions, notifyGazetteReactions, sendGazetteDigest, sendHeldGazetteReactions } from './gazetteNotices';
import { deleteGoodNewsComments, GoodNewsCommentData, onGoodNewsCommentCreated, onGoodNewsCommentDeleted } from './goodNewsComments';
import { orphanReportDue, reportOrphanGoodNewsPhotos, type StoredFile } from './orphanPhotos';
import { capBursts, deleteQuietQueueOf, type Device, PRIVATE_CHANNELS, sendBurstHeld, sendHeldNotices } from './prefs';
import { deleteBirthdayCardsOf, onBirthdayCardCreated, onBirthdayCardLiked, startBirthdays, type BirthdayCard } from './birthdayWishes';
import { deleteWelcomeOf, isFirstSignIn, sendQueuedWelcomes, welcomeMember } from './welcome';
import { deleteCheersOf, deleteMomentsOf } from './thinkOfMe';
import { unshareDocuments } from './documentsShared';
import { dropOriginMember } from './recipes';
import { announceDefi, announceEventPhotos, announceRecipe, announceStepWord, announceWhoIsIt, announceWish, announceYearTile } from './gazetteTiles';
import { deleteSharedBy } from './memberShares';
import { freezeRevealDays, keepReceivedPhoto, thankGivers } from './wishesReveal';
import { deleteEventReminders, deleteSeriesReminders, sendMyReminders } from './reminders';
import { dropBags, leftTheTrip, sendPackingReminders } from './packing';
import { deleteItemPhoto, droppedNotebookPhoto } from './itemPhoto';
import { addLeaf, deleteTreeDataOf, treeMark } from './tree';
import { deleteStepPlaces } from './tripPlaces';
import { resetOldReservationsOnce } from './surpriseSwitch';
import {
  cancelSurpriseOffered, onSurpriseDateChanged, onSurpriseMemberDeclined, onWishChangedForSurprises, deleteMemberSurprises, deleteProposalRatings, deleteSurpriseContent, deleteTakeShares, isCancelAsked, isNewlyOffered,
  onSurpriseOffered,
  purgeOfferedSurprises, sendSurpriseReminders, syncSurpriseNotebook, updateRatingAverage, updateTakeTotal,
} from './surprises';

initializeApp();

// L'arbre (récit 35) never stops what a trigger was doing: a failure is logged and the leaf lost.
async function grow(what: string, work: () => Promise<unknown>): Promise<void> {
  try {
    await work();
  } catch (e) {
    console.error(`tree: ${what}`, e);
  }
}

// AUDIT-1 (21/12): « gcf_gen1 » gives each function the processor of the first generation, 1/6 of a
// processor for 256 Mo, instead of a whole one: publishing stays under Google's cap of processors
// per region. Below one processor an instance serves one event at a time, and Google refuses (429)
// what waits more than about 10 s: three instances take a few events at once, and still cap
// the cost if something loops, at half a processor a function instead of a whole one before.
setGlobalOptions({ region: 'europe-west1', maxInstances: 3, cpu: 'gcf_gen1' });

// What comes by the hundred at once: a member, a trip or an event removed with its photos, comments
// and places. A lost event would leave files in Storage or lines in the index of the albums, so these
// keep a whole processor and 80 events at a time in one instance. Their twins take the same options.
const BURST = { cpu: 1, concurrency: 80, maxInstances: 1 } as const;

// Avalanche du 21: no phone rings more than 3 times an hour, the rest goes out grouped (prefs.ts).
capBursts();

const UNREGISTERED = new Set(['messaging/registration-token-not-registered', 'messaging/invalid-registration-token']);


const send: Sender = async (token: string, notice: Notice, device?: Device) => {
  try {
    const data: Record<string, string> = {
      ...(notice.eventId ? { eventId: notice.eventId } : {}),
      ...(notice.listId ? { listId: notice.listId } : {}),
      ...(notice.tripId ? { tripId: notice.tripId } : {}),
      ...(notice.stepId ? { stepId: notice.stepId } : {}),
      ...(notice.tripFamilyId ? { tripFamilyId: notice.tripFamilyId } : {}),
      ...(notice.weeklyQuestionId ? { weeklyQuestionId: notice.weeklyQuestionId } : {}),
      ...(notice.pollId ? { pollId: notice.pollId } : {}),
      ...(notice.joinMeId ? { joinMeId: notice.joinMeId } : {}),
      ...(notice.capsuleId ? { capsuleId: notice.capsuleId } : {}),
      ...(notice.feedback ? { feedback: notice.feedback } : {}),
      ...(notice.souvenirKey ? { souvenirKey: notice.souvenirKey } : {}),
      ...(notice.recapWeek ? { recapWeek: notice.recapWeek } : {}),
      ...(notice.birthdayOf ? { birthdayOf: notice.birthdayOf } : {}),
      ...(notice.welcomeOf ? { welcomeOf: notice.welcomeOf } : {}),
      ...(notice.goodDeals ? { goodDeals: notice.goodDeals } : {}),
      ...(notice.lendItemId ? { lendItemId: notice.lendItemId } : {}),
      ...(notice.announcementId ? { announcementId: notice.announcementId } : {}),
      ...(notice.surpriseId ? { surpriseId: notice.surpriseId } : {}),
      ...(notice.gazetteThreadId ? { gazetteThreadId: notice.gazetteThreadId } : {}),
      ...(notice.tag ? { notificationTag: notice.tag } : {}),
    };
    if (notice.actions && device?.actions) {
      // AUDIT-2: no `notification`, so the app draws it with its buttons even when closed. The text
      // and the channel go in `data`; `memberId` says who answers. Only to a phone whose APK knows it.
      await getMessaging().send({
        token,
        data: { ...data, title: notice.title, body: notice.body, channel: notice.channel, actions: notice.actions, memberId: device.memberId },
        android: { priority: 'high' },
      });
      return 'ok';
    }
    await getMessaging().send({
      token,
      notification: { title: notice.title, body: notice.body },
      data,
      // A surprise never shows on the lock screen (audit 2.2): only « Familia » and the channel.
      android: { notification: { channelId: notice.channel, ...(notice.tag ? { tag: notice.tag } : {}), ...(PRIVATE_CHANNELS.has(notice.channel) ? { visibility: 'private' as const } : {}) } },
    });
    return 'ok';
  } catch (e) {
    const code = (e as { code?: string }).code ?? '';
    return UNREGISTERED.has(code) ? 'unregistered' : 'error';
  }
};

export const onEventCreated = onDocumentCreatedWithAuthContext('events/{eventId}', async (event) => {
  const data = event.data?.data() as EventData | undefined;
  // An occurrence of a series (récit 54) is written by the server: the series sends one notice.
  if (!data || writtenBySeries(undefined, event.data?.data())) return;
  const db = getFirestore();
  const now = new Date();
  // Who is named « @Prénom » in the note (l'admin, 19/11) hears it once, as « t'a nommé ».
  const named = await notifyEventMentions(db, send, event.params.eventId, undefined, data, actorUid(event), await loadMembers(db), now);
  // Made from the date chosen in a poll (récit 127): those signed up get one notice when the poll
  // closes (onPollUpdated), not a second « nouvel événement » now.
  const poll = pollOfEvent(event.params.eventId);
  if (poll && (await db.collection('polls').doc(poll).get()).exists) return;
  await notifyChange(db, send, 'added', event.params.eventId, data, actorUid(event), now, new Set(), undefined, '', (ids) => ids.filter((id) => !named.includes(id)));
});

const partEventUpdated = async (event: UpdatedAuth<{ eventId: string }>) => {
  const before = event.data?.before.data() as EventData | undefined;
  const after = event.data?.after.data() as EventData | undefined;
  if (!before || !after) return;
  const renamed = JSON.stringify(before.mentionIds ?? []) !== JSON.stringify(after.mentionIds ?? []);
  if (!hasVisibleChange(before, after) && !renamed) return;
  if (writtenBySeries(event.data?.before.data(), event.data?.after.data())) return;
  const db = getFirestore();
  const now = new Date();
  const members = await loadMembers(db);
  const named = await notifyEventMentions(db, send, event.params.eventId, before, after, actorUid(event), members, now);
  if (!hasVisibleChange(before, after)) return;
  const answered = await comingMembers(db, event.params.eventId, members);
  await notifyChange(db, send, 'edited', event.params.eventId, after, actorUid(event), now, answered, members, '', (ids) => ids.filter((id) => !named.includes(id)));
};

const partEventDeleted = async (event: DeletedAuth<{ eventId: string }>) => {
  const db = getFirestore();
  const data = event.data?.data() as EventData | undefined;
  // The answers are read first: those who were coming are told, then the answers go.
  try {
    const members = await loadMembers(db);
    const told = ((data as { seriesTold?: string[] } | undefined)?.seriesTold) ?? [];
    const answered = await comingMembers(db, event.params.eventId, members, told);
    if (data && (data as { cancelledBySeries?: boolean }).cancelledBySeries) {
      // An occurrence taken out of its series (récit 54): only those who were coming hear of it.
      const to = [...answered];
      if (to.length > 0) await notify(db, send, to, changeNotice('deleted', event.params.eventId, data, null));
    } else if (data) {
      await notifyChange(db, send, 'deleted', event.params.eventId, data, actorUid(event), new Date(), answered, members);
    }
  } finally {
    // Each one is tried even if another fails: answers, the album (récit 41), records and files, comments (récit 28),
    // and its polls closed (récit 2 quater).
    const results = await Promise.allSettled([
      // Albums v2 (récit 130): the photos moved into its album go back where they came from.
      sendBackMovedPhotos(db, `events:${event.params.eventId}`),
      deleteEventAnswers(db, event.params.eventId),
      db.recursiveDelete(db.collection('events').doc(event.params.eventId).collection('photos')),
      deleteEventComments(db, event.params.eventId),
      getStorage().bucket().deleteFiles({ prefix: `events/${event.params.eventId}/` }),
      closeEventPolls(db, event.params.eventId),
      deleteEventReminders(db, event.params.eventId),
    ]);
    const failed = results.find((r): r is PromiseRejectedResult => r.status === 'rejected');
    if (failed) throw failed.reason;
  }
};

// « Événements qui reviennent » (récit 54): the occurrences follow their series, with one notice for it.
export const onSeriesWritten = onDocumentWrittenWithAuthContext('eventSeries/{seriesId}', async (event) => {
  const db = getFirestore();
  const now = new Date();
  const result = await syncSeries(db, event.params.seriesId, parisDay(now));
  const before = event.data?.before.data() as SeriesData | undefined;
  const after = event.data?.after.data() as SeriesData | undefined;
  if (!after) {
    await deleteSeriesReminders(db, event.params.seriesId);
    return;
  }
  const repeat = ` Puis ${ruleLabel(after.rule)}.`;
  // Who is named « @Prénom » in the note of the series hears it once, on its first day.
  const told = async (first: string, data: EventData, members: Member[]) => {
    const named = await notifyEventMentions(db, send, first, before as EventData | undefined, { ...data, mentionIds: after.mentionIds ?? [] }, actorUid(event), members, now);
    return (ids: string[]) => ids.filter((id) => !named.includes(id));
  };
  if (!before && result.created.length > 0) {
    const first = [...result.created].sort()[0];
    const data = (await db.collection('events').doc(first).get()).data() as EventData;
    const members = await loadMembers(db);
    await notifyChange(db, send, 'added', first, data, actorUid(event), now, new Set(), members, repeat, await told(first, data, members));
  } else if (before && result.updated.length > 0) {
    const first = [...result.updated].sort()[0];
    const data = (await db.collection('events').doc(first).get()).data() as EventData;
    const members = await loadMembers(db);
    const answered = await comingMembers(db, first, members);
    await notifyChange(db, send, 'edited', first, data, actorUid(event), now, answered, members, ` Et les suivantes.`, await told(first, data, members));
  }
});

// L'arbre (récit 35): « Je viens » adds a leaf for the member who comes, once per event.
export const onRsvpWritten = onDocumentWritten('events/{eventId}/rsvps/{memberId}', async (event) => {
  const { eventId, memberId } = event.params;
  const before = event.data?.before.get('status');
  const after = event.data?.after.get('status');
  // « On y va ensemble » (récit 52): « Je ne viens plus » takes the member out of the cars.
  if (before !== undefined && before !== 'no' && (after === 'no' || after === undefined)) {
    await clearRidesOf(getFirestore(), eventId, memberId);
  }
  if (after !== 'yes' || before === 'yes') return;
  await grow('rsvp', () => addLeaf(getFirestore(), memberId, treeMark.rsvp(eventId, memberId), new Date()));
});

// « On y va ensemble » (récit 52): the driver hears who gets in or out, the passengers that the car goes.
export const onRideWritten = onDocumentWrittenWithAuthContext('events/{eventId}/rides/{driverId}', async (event) => {
  const db = getFirestore();
  const members = await loadMembers(db);
  const before = (event.data?.before.data() as RideData | undefined) ?? null;
  const after = (event.data?.after.data() as RideData | undefined) ?? null;
  const actorId = memberForUid(members, actorUid(event))?.id ?? null;
  await onRideChanged(db, (ids, notice) => (ids.length > 0 ? notify(db, send, ids, notice) : Promise.resolve(0)), event.params.eventId, event.params.driverId, before, after, actorId, members);
});

// Album d'un événement (récit 41): each photo adds a leaf for its author, once per slot, so taking
// a photo off and putting it back counts once.
export const onEventPhotoCreated = onDocumentCreated({ document: 'events/{eventId}/photos/{photoId}', ...BURST }, async (event) => {
  const authorId = event.data?.get('authorId');
  if (typeof authorId !== 'string' || authorId === '') return;
  // Albums v2 (récit 130): its line in the index, in the album of the event.
  const line = albumRecordLine('events', event.params.eventId, event.params.photoId, event.data?.data());
  if (line) await addLine(getFirestore(), line);
  await grow('albumPhoto', () => addLeaf(getFirestore(), authorId, treeMark.albumPhoto(event.params.eventId, event.params.photoId), new Date()));
  // Its tile of the day in the gazette rings once (l'admin, 18/12).
  await announceEventPhotos(getFirestore(), send, event.params.eventId, authorId, new Date());
});

// Supprimer une photo d'album (récit 121): whoever removed it (its author, a responsible adult of
// the child who added it, the admin principal), its files, its place in a word of a step and the
// card of the gazette of its day, once empty, go with it.
async function removeAlbumPhoto(kind: AlbumKind, albumId: string, photoId: string, data: AlbumPhotoData | undefined): Promise<void> {
  const bucket = getStorage().bucket();
  await Promise.all(albumPhotoFiles(kind, albumId, data).map((path) => bucket.file(path).delete({ ignoreNotFound: true })));
  // Albums v2 (récit 130): its line in the index, wherever it was moved.
  await removeLinesOf(getFirestore(), `${kind}/${albumId}/photos/${photoId}`);
  await cleanAfterAlbumPhoto(getFirestore(), kind, albumId, photoId, data);
}

export const onEventPhotoDeleted = onDocumentDeleted({ document: 'events/{eventId}/photos/{photoId}', ...BURST }, async (event) => {
  await removeAlbumPhoto('events', event.params.eventId, event.params.photoId, event.data?.data() as AlbumPhotoData | undefined);
});

export const onTripPhotoDeleted = onDocumentDeleted({ document: 'trips/{tripId}/photos/{photoId}', ...BURST }, async (event) => {
  await removeAlbumPhoto('trips', event.params.tripId, event.params.photoId, event.data?.data() as AlbumPhotoData | undefined);
});

// « Carnet de baroudeur », the companions of a trip (récit 123 suite): the copies in their carnets
// follow each place of the author. A copy carries sharedById and starts nothing (no loop).
export const onTravelPlaceWritten = onDocumentWritten({ document: 'members/{memberId}/travelPlaces/{placeId}', ...BURST }, async (event) => {
  const before = event.data?.before.data() ?? null;
  const after = event.data?.after.data() ?? null;
  await syncTravelPlaceCopies(getFirestore(), event.params.memberId, event.params.placeId, before, after);
});

// « Avec qui ? » (demande de l'admin du 29/11): a member listed on trips before they had the app
// gets them in their carnet once they have it (account linked, or a child given the app).
const partMemberCarnet = async (event: Written<{ memberId: string }>) => {
  const before = event.data?.before.data() ?? null;
  const after = event.data?.after.data() ?? null;
  await catchUpTravelPlaceCopies(getFirestore(), event.params.memberId, before, after);
};

// Une personne, une fiche (récit 145): the card of a member of several families is the same in
// each (cardSync.ts). Each family's twin copies to the others; equal copies stop there.
const partMemberCardChanged = async (event: Updated<{ memberId: string }>) => {
  const before = event.data?.before.data() ?? {};
  const after = event.data?.after.data();
  if (!after || CARD_FIELDS.every((f) => (before[f] ?? null) === (after[f] ?? null))) return;
  await syncCard(servedFamily()?.fid ?? ROOT_FAMILY, event.params.memberId, after);
};

// A changed birth date never moves a reveal of « Mes envies » (the day is kept as it was).
const partMemberBirthChanged = async (event: Updated<{ memberId: string }>) => {
  const before = event.data?.before.get('birthDate') ?? null;
  const after = event.data?.after.get('birthDate') ?? null;
  if (before === after) return;
  await freezeRevealDays(getFirestore(), event.params.memberId, typeof before === 'string' ? before : null, parisDay(new Date()));
};

export const onMemberPhotoChanged = onDocumentWritten('memberPhotos/{memberId}', async (event) => {
  const after = event.data?.after.exists ? event.data.after.get('jpeg') ?? null : null;
  await syncPhoto(servedFamily()?.fid ?? ROOT_FAMILY, event.params.memberId, after);
});

const partMemberDeleted = async (event: Deleted<{ memberId: string }>) => {
  const folders = await deleteMemberData(getFirestore(), event.params.memberId);
  // Their trip files, even one sent without its document or note.
  await Promise.all(folders.map((prefix) => getStorage().bucket().deleteFiles({ prefix })));
  // « Qui apporte quoi » (récit 4 bis): what they had taken is free again.
  await releaseBringOf(getFirestore(), event.params.memberId);
  await deleteCommentMutesOf(getFirestore(), event.params.memberId);
  await deleteBirthdayCardsOf(getFirestore(), event.params.memberId);
  await deleteWelcomeOf(getFirestore(), event.params.memberId);
  await deleteMomentsOf(getFirestore(), event.params.memberId);
  // « Voir dans mon agenda » (récit 49): their link stops working.
  await deleteCalendarFeedOf(getFirestore(), event.params.memberId);
  // « On y va ensemble » (récit 52): out of the cars to come.
  await clearRidesOfMember(getFirestore(), event.params.memberId, parisDay(new Date()));
};

// Commentaires d'un événement (récit 28): those who follow the event are told.
// Who commented is kept on the thread of its card (« déjà commenté », récit 157), even if the notice fails.
export const onEventCommentCreated = onDocumentCreated('events/{eventId}/comments/{commentId}', async (event) => {
  const data = event.data?.data() as CommentData | undefined;
  const results = await Promise.allSettled([
    refreshOwnCommenters(getFirestore(), { event: event.params.eventId }),
    data ? onCommentCreated(getFirestore(), send, event.params.eventId, event.params.commentId, data) : Promise.resolve(),
  ]);
  const failed = results.find((r): r is PromiseRejectedResult => r.status === 'rejected');
  if (failed) throw failed.reason;
});

// A comment of an event removed (by its author, or at the end of its days): who commented, again.
export const onEventCommentRemoved = onDocumentDeleted({ document: 'events/{eventId}/comments/{commentId}', ...BURST }, async (event) => {
  await refreshOwnCommenters(getFirestore(), { event: event.params.eventId });
});

// « Une idée ? Un souci ? » (récit 6 sexies): the admin principal is told of each new one.
export const onFeedbackSent = onDocumentCreated('feedback/{feedbackId}', async (event) => {
  const data = event.data?.data() as FeedbackData | undefined;
  if (data) await onFeedbackCreated(getFirestore(), send, data);
});

// … and its author of each new state given by the admin principal.
export const onFeedbackAnswered = onDocumentUpdated('feedback/{feedbackId}', async (event) => {
  const before = event.data?.before.data() as FeedbackData | undefined;
  const after = event.data?.after.data() as FeedbackData | undefined;
  if (before && after) await onFeedbackChanged(getFirestore(), send, before, after);
});

// A removed request takes its screenshot with it, even when the app could not delete it (offline,
// or the request deleted from the console). Only the one file this request may name.
export const onFeedbackRemoved = onDocumentDeleted('feedback/{feedbackId}', async (event) => {
  const path = screenshotToDelete(event.params.feedbackId, event.data?.data() as FeedbackData | undefined);
  if (path) await getStorage().bucket().file(path).delete({ ignoreNotFound: true });
});

// « Plantages » (récit 6 sexies, rév. 220): the admin principal is told of a new kind of crash, once a day at most.
export const onCrashSent = onDocumentCreated('crashReports/{reportId}', async (event) => {
  const data = event.data?.data() as CrashData | undefined;
  if (data) await onCrashReported(getFirestore(), send, event.params.reportId, data);
});

// --- Les tâches planifiées : 3 au plus (ménage du 03/12, AUDIT-4) ------------------------------
//
// Google Cloud Scheduler gives 3 tasks free per billing account, then 0,10 $ per task and per
// month. So there are 3 of them, and no more: a new periodic job goes into one of them, in its own
// try/catch, so that a failure never stops the others.
// - dayBeforeReminder: every day at 18 h.
// - birthdayGiftReminders: every day at 10 h.
// - arrivalReminder: every 15 minutes (its old 30-minute work runs every other quarter).

// Every day at 18 h: the reminder of the day before, the souvenirs of the day (récit 34), the recap
// of Sunday, the résumé of the gazette (récit 153), and the turns of « À qui le tour ? » erased once.
export const dayBeforeReminder = onSchedule({ schedule: '0 18 * * *', timeZone: 'Europe/Paris' }, async () => {
  const now = new Date();
  try {
    await sendDayBeforeReminders(getFirestore(), send, now);
  } catch (e) {
    console.error('day before reminders', e);
  }
  try {
    await giveYearSouvenirs(getFirestore(), send, now);
  } catch (e) {
    console.error('souvenirs', e);
  }
  // On Sunday, « La semaine de la famille » (récit 36).
  try {
    await sendWeeklyRecap(getFirestore(), send, now);
  } catch (e) {
    console.error('weekly recap', e);
  }
  // « Nouvelles publications : Une fois par jour » (récit 153): the résumé of the gazette.
  try {
    await sendGazetteDigest(getFirestore(), send, now);
  } catch (e) {
    console.error('gazette digest', e);
  }
});

// Functions that left the code are deleted from Google at the next « Publier Firebase », which runs
// with --force (deploy-firebase.yml): no empty trigger needs to stay exported for it (ménage du 03/12).

// --- Listes et cadeaux (V2) --------------------------------------------------------------------

export const onGiftListDeleted = onDocumentDeleted('giftLists/{listId}', async (event) => {
  await Promise.all([
    deleteGiftListContent(getFirestore(), event.params.listId),
    // The photos of its wishes and ideas (récit 44).
    getStorage().bucket().deleteFiles({ prefix: `giftLists/${event.params.listId}/` }),
  ]);
});

// A reservation is taken up in the private notebook of who made it (récit 9 bis).
export const onGiftClaimCreated = onDocumentCreated('giftLists/{listId}/claims/{itemId}', async (event) => {
  const holderId = String(event.data?.get('holderId') ?? '');
  await syncNotebookEntry(getFirestore(), event.params.listId, event.params.itemId, holderId);
});

// The holder chose another occasion for a wish (rév. 186): every notebook of the gift follows.
export const onGiftClaimUpdated = onDocumentUpdated('giftLists/{listId}/claims/{itemId}', async (event) => {
  if (event.data?.before.get('occasion') === event.data?.after.get('occasion')) return;
  await syncNotebookItem(getFirestore(), event.params.listId, event.params.itemId);
});

export const onGiftClaimDeleted = onDocumentDeleted('giftLists/{listId}/claims/{itemId}', async (event) => {
  const db = getFirestore();
  await deleteClaimShares(db, event.params.listId, event.params.itemId);
  await syncNotebookEntry(db, event.params.listId, event.params.itemId, String(event.data?.get('holderId') ?? ''));
});

export const onGiftShareWritten = onDocumentWritten('giftLists/{listId}/claims/{itemId}/shares/{memberId}', async (event) => {
  const db = getFirestore();
  await updateSharesTotal(db, event.params.listId, event.params.itemId);
  await syncNotebookEntry(db, event.params.listId, event.params.itemId, event.params.memberId);
});

// The photo of a private idea (correctif E11) that the idea no longer names, or of a removed idea:
// « name.jpg » and « name-thumb.jpg » of its owner's private folder only.
export const onNotebookEntryWritten = onDocumentWritten('notebooks/{memberId}/entries/{entryId}', async (event) => {
  const before = event.data?.before.data() as { photo?: unknown } | undefined;
  const after = event.data?.after.data() as { photo?: unknown } | undefined;
  const photo = droppedNotebookPhoto(event.params.memberId, before?.photo, after?.photo);
  if (photo) await deleteItemPhoto(photo);
});

export const onGiftItemWritten = onDocumentWritten({ document: 'giftLists/{listId}/items/{itemId}', ...BURST }, async (event) => {
  const before = event.data?.before.data() as GiftItemData | undefined;
  const after = event.data?.after.data() as GiftItemData | undefined;
  await onGiftItemChanged(getFirestore(), send, event.params.listId, event.params.itemId, before, after);
  // A new wish shown to its person: its tile of the day rings once (l'admin, 18/12).
  if (!before && after) {
    try {
      await announceWish(getFirestore(), send, event.params.listId, after, new Date());
    } catch (e) {
      console.error('wish tile', e);
    }
  }
  // A wish proposed in a surprise: the proposal follows it, its members learn it (brief § 7).
  try {
    await onWishChangedForSurprises(getFirestore(), send, event.params.listId, event.params.itemId,
      before as Record<string, unknown> | undefined, after as Record<string, unknown> | undefined);
  } catch (e) {
    console.error('surprise wish changed', e);
  }
  // A photo the item no longer names (récit 44), whoever removed the item: « name.jpg » and « name-thumb.jpg ».
  // Offered in a surprise: the photo is kept for an admin cancel, and goes with the purge.
  const photo = typeof before?.photo === 'string' && !(before as { offeredIn?: unknown }).offeredIn ? before.photo : null;
  // « Reçue » (rév. 232): the photo is copied to « On m'a offert » first, with « Plus de photos ».
  if (photo && !after) await keepReceivedPhoto(getFirestore(), event.params.listId, event.params.itemId, photo);
  if (photo && photo.startsWith(`giftLists/${event.params.listId}/`) && photo !== after?.photo) {
    await deleteItemPhoto(photo);
  }
  if (before && after) await syncNotebookItem(getFirestore(), event.params.listId, event.params.itemId);
  // Récit 68: the participations of a removed wish go with it.
  if (before && !after) await deleteItemContributions(getFirestore(), event.params.listId, event.params.itemId);
});

const partMemberDeletedGifts = async (event: Deleted<{ memberId: string }>) => {
  await deleteMemberGiftLists(getFirestore(), event.params.memberId);
  await deleteMemberNotebook(getFirestore(), event.params.memberId);
};

// « Merci » on « On m'a offert »: its givers are told, once (PRD rév. 189).
export const onReceivedGiftUpdated = onDocumentUpdated('giftLists/{listId}/received/{itemId}', async (event) => {
  await thankGivers(getFirestore(), send, event.params.listId, event.data?.before.data(), event.data?.after.data());
});

// Cadeaux et Surprise: the average of a proposal, without telling who rated what (ratings are private).
export const onSurpriseRatingWritten = onDocumentWritten('surprises/{sid}/proposals/{pid}/ratings/{memberId}', async (event) => {
  await updateRatingAverage(getFirestore(), event.params.sid, event.params.pid);
});

export const onSurpriseProposalDeleted = onDocumentDeleted('surprises/{sid}/proposals/{pid}', async (event) => {
  await deleteProposalRatings(getFirestore(), event.params.sid, event.params.pid);
});

// A joint gift: the total of its parts, in whole euros.
// … and each part is taken up in the notebook of its author (récit 9 bis).
export const onSurpriseShareWritten = onDocumentWritten('surprises/{sid}/takes/{pid}/shares/{memberId}', async (event) => {
  await updateTakeTotal(getFirestore(), event.params.sid, event.params.pid);
  await syncSurpriseNotebook(getFirestore(), event.params.sid, event.params.pid);
});

// « Je le prends » or a joint gift: in the notebook of who took it (récit 9 bis); released, it leaves it.
export const onSurpriseTakeWritten = onDocumentWritten('surprises/{sid}/takes/{pid}', async (event) => {
  if (!event.data?.after.exists) await deleteTakeShares(getFirestore(), event.params.sid, event.params.pid);
  await syncSurpriseNotebook(getFirestore(), event.params.sid, event.params.pid);
});

export const onSurpriseDeleted = onDocumentDeleted('surprises/{sid}', async (event) => {
  await deleteSurpriseContent(getFirestore(), event.params.sid);
});

// « C'est offert » (brief § 5): « Déjà offert à X », the wishes and ideas leave their lists, the
// notebooks say « Offert », the other members are told.
export const onSurpriseUpdated = onDocumentUpdated('surprises/{sid}', async (event) => {
  const before = event.data?.before.data();
  const after = event.data?.after.data();
  // A new date: the members learn it; the reminders read it each morning (brief § 7).
  await onSurpriseDateChanged(getFirestore(), send, event.params.sid, before, after);
  if (!isNewlyOffered(before, after)) return;
  await onSurpriseOffered(getFirestore(), send, event.params.sid);
});

// « Je ne participe pas »: the other members learn it (brief § 7).
export const onSurpriseMemberWritten = onDocumentWritten('surprises/{sid}/members/{memberId}', async (event) => {
  await onSurpriseMemberDeclined(getFirestore(), send, event.params.sid, event.params.memberId,
    event.data?.before.data(), event.data?.after.data());
});

// « Annuler C'est offert » (Administration > Surprises offertes récemment, admin principal seul).
// retry: an error runs it again, which finishes the steps where they stopped (C1 de #632).
export const onOfferedSurpriseUpdated = onDocumentUpdated({ document: 'offeredSurprises/{sid}', retry: true }, async (event) => {
  if (!isCancelAsked(event.data?.before.data(), event.data?.after.data())) return;
  await cancelSurpriseOffered(getFirestore(), send, event.params.sid);
});

const partMemberDeletedSurprises = async (event: Deleted<{ memberId: string }>) => {
  await deleteMemberSurprises(getFirestore(), event.params.memberId);
};

// Every day at 10 h: D-21 and D-14 before a birthday (PRD, récit 10), the surprises, and the old
// reservations wiped once (it was the task of 7 h, revealGifts, until the ménage du 03/12).
export const birthdayGiftReminders = onSchedule({ schedule: '0 10 * * *', timeZone: 'Europe/Paris', timeoutSeconds: 540 }, async () => {
  const now = new Date();
  // La bascule vers les surprises (plan Cadeaux et Surprise, PR 3): the beneficiary never sees what
  // they get any more, so nothing is revealed. The old reservations are wiped once (décision de
  // l'admin du 25/11); after that, a single read of the marker. revealGiftLists and revealWishes
  // stay for their tests, unused.
  try {
    await resetOldReservationsOnce(getFirestore());
  } catch (e) {
    console.error('surpriseReset', e);
  }
  // Cadeaux et Surprise: D-14, D-7, D-3, the day before, then the day, D+2 and D+7 (AUDIT-1), grouped
  // in one notification. Who got one gets their birthday reminder the next day (one a day at most).
  let told = new Set<string>();
  try { told = await sendSurpriseReminders(getFirestore(), send, now); } catch (e) { console.error('surprise reminders', e); }
  // 30 days after « C'est offert », the surprise goes (décision du 25/11).
  try { await purgeOfferedSurprises(getFirestore(), now, deleteItemPhoto); } catch (e) { console.error('surprise purge', e); }
  // Each on its own: a failure of the reminders never holds back the wishes, nor the reverse.
  try { await sendBirthdayGiftReminders(getFirestore(), send, now, told); } catch (e) { console.error('birthday gift reminders', e); }
  // On the day, « C'est l'anniversaire de … » and its Bonne nouvelle (récit 36).
  try { await startBirthdays(getFirestore(), send, now); } catch (e) { console.error('birthday wishes', e); }
});

// A moment removed takes its encouragements with it (récit 43).
export const onMomentDeleted = onDocumentDeleted('moments/{momentId}', async (event) => {
  await deleteCheersOf(getFirestore(), event.params.momentId);
});

// Each card of vœux tells the person celebrated (récit 36).
export const onBirthdayCardWritten = onDocumentCreated('birthdayCards/{cardId}', async (event) => {
  const card = event.data?.data() as BirthdayCard | undefined;
  if (card) await onBirthdayCardCreated(getFirestore(), send, card);
});

// A heart on a card of vœux tells its author (récit 149).
export const onBirthdayCardLikedTrigger = onDocumentUpdated('birthdayCards/{cardId}', async (event) => {
  await onBirthdayCardLiked(
    getFirestore(), send, event.params.cardId,
    event.data?.before.data() as BirthdayCard | undefined,
    event.data?.after.data() as BirthdayCard | undefined,
  );
});

// Followers without the app yet: at the first sign-in, the trips of another family where the
// member waited (trips/{t}/guests/m-{id}) become trips they follow.
const partMemberSignedInGuest = async (event: Updated<{ memberId: string }>) => {
  const after = event.data?.after.data();
  if (!isFirstSignIn(event.data?.before.data(), after)) return;
  await adoptPendingGuest(adminFirestore(), event.params.memberId, String(after?.uid));
};

// La bienvenue (récit 43): the first sign-in of a member links their Google account (uid).
const partMemberSignedIn = async (event: Updated<{ memberId: string }>) => {
  if (!isFirstSignIn(event.data?.before.data(), event.data?.after.data())) return;
  await welcomeMember(getFirestore(), send, event.params.memberId, new Date());
};

// --- Bonnes nouvelles (PRD, récit 32) ---------------------------------------------------------------

// A tap on the notification opens the good news (goodNewsId).
const sendGoodNews: GoodNewsSender = async (token: string, notice: GoodNewsNotice) => {
  try {
    await getMessaging().send({
      token,
      notification: { title: notice.title, body: notice.body },
      data: { goodNewsId: notice.goodNewsId },
      android: { notification: { channelId: notice.channel } },
    });
    return 'ok';
  } catch (e) {
    const code = (e as { code?: string }).code ?? '';
    return UNREGISTERED.has(code) ? 'unregistered' : 'error';
  }
};

// The default bucket of the project (familia-93286.firebasestorage.app, US-WEST1): no region to set.
const removeFiles: FileRemover = async (paths: string[]) => {
  const bucket = getStorage().bucket();
  await Promise.all(paths.map((path) => bucket.file(path).delete({ ignoreNotFound: true })));
};

export const onGoodNewsCreated = onDocumentCreated('goodNews/{postId}', async (event) => {
  const data = event.data?.data() as (GoodNewsData & { challengeMonth?: string; forChallenge?: string; birthdayOf?: string }) | undefined;
  if (!data || data.challengeMonth || data.birthdayOf) return; // Published by Familia: already told.
  await onGoodNewsPublished(getFirestore(), sendGoodNews, event.params.postId, data);
  await giveSouvenir(getFirestore(), send, data.authorId, 'firstGoodNews', new Date());
  const { postId } = event.params;
  await grow('goodNews', async () => {
    const now = new Date();
    // The défi of the month is taken part in from the gazette now (récit 35 ter), not from the news.
    await addLeaf(getFirestore(), data.authorId, treeMark.goodNews(postId), now);
  });
});

/**
 * The challenge of a foyer (récit 35 bis) and the pick of the admin (récit 35) are gone: the défis
 * of the month come from the list in Administration now (récit 35 ter, arbitrage du 30/11). The
 * triggers stay, doing nothing: « Publier Firebase » runs without --force and would stop on a
 * function to delete.
 */
export const onHouseholdChallengeWritten = onDocumentWritten('householdChallenges/{month}', async () => {
  // Nothing: householdChallenges is no longer read.
});

export const onChallengePicked = onDocumentWritten('challengePicks/{month}', async () => {
  // Nothing: challengePicks is no longer read.
});

export const onGoodNewsUpdated = onDocumentUpdated('goodNews/{postId}', async (event) => {
  const before = event.data?.before.data() as GoodNewsData | undefined;
  const after = event.data?.after.data() as GoodNewsData | undefined;
  if (!before || !after) return;
  await onGoodNewsEdited(removeFiles, event.params.postId, before, after);
  await onGoodNewsReacted(getFirestore(), event.params.postId, before, after, new Date());
  for (const reactor of newReactorIds(before, after)) {
    await countGesture(getFirestore(), send, reactor, 'reactions', souvenirMark.reaction(event.params.postId, reactor), new Date());
    await grow('reaction', () => addLeaf(getFirestore(), reactor, treeMark.reaction(event.params.postId, reactor), new Date()));
  }
});

export const onGoodNewsDeleted = onDocumentDeleted({ document: 'goodNews/{postId}', ...BURST }, async (event) => {
  const data = event.data?.data() as GoodNewsData | undefined;
  if (data) await onGoodNewsRemoved(removeFiles, event.params.postId, data);
  await deleteReactionDigest(getFirestore(), event.params.postId);
  await deleteGoodNewsComments(getFirestore(), event.params.postId);
});

// La gazette, les publications (récit 121): a removed one takes its photos and its thread with it.
export const onGazettePostDeleted = onDocumentDeleted({ document: 'gazettePosts/{postId}', ...BURST }, async (event) => {
  await onGazettePostRemoved(getFirestore(), removeFiles, event.params.postId, event.data?.data() as GazettePostData | undefined);
  // Albums v2 (récit 130): its photos leave Albums, wherever they were moved.
  await removeLinesOf(getFirestore(), `gazettePosts/${event.params.postId}`);
});

// A publication tells the members it names; an edit, only those it newly names (PR 7 du brief).
export const onGazettePostCreated = onDocumentCreated('gazettePosts/{postId}', async (event) => {
  // Albums v2 (récit 130): its photos go into Moments of the month.
  for (const line of postLines(event.params.postId, event.data?.data())) await addLine(getFirestore(), line);
  await notifyGazettePostMentions(getFirestore(), send, event.params.postId, undefined, event.data?.data() as GazettePostNoticeData | undefined);
  // Le défi du mois (récit 35 ter): a publication with the chip « 🏆 Défi » counts its author.
  try {
    await onDefiPost(getFirestore(), send, event.params.postId, event.data?.data(), new Date());
  } catch (e) {
    console.error('defiPost', e);
  }
});

export const onGazettePostUpdated = onDocumentUpdated('gazettePosts/{postId}', async (event) => {
  await notifyGazettePostMentions(
    getFirestore(), send, event.params.postId,
    event.data?.before.data() as GazettePostNoticeData | undefined, event.data?.after.data() as GazettePostNoticeData | undefined,
  );
  // « 🏆 Défi » ticked or unticked when the publication is edited: counted, or taken back.
  try {
    await onDefiPostEdited(getFirestore(), send, event.params.postId, event.data?.before.data(), event.data?.after.data(), new Date());
  } catch (e) {
    console.error('defiPostEdited', e);
  }
});

// Commentaires des bonnes nouvelles (récit 67): the count of the news, and who is told.
export const onGoodNewsCommentWritten = onDocumentCreated('goodNews/{postId}/comments/{commentId}', async (event) => {
  const data = event.data?.data() as GoodNewsCommentData | undefined;
  if (!data) return;
  await onGoodNewsCommentCreated(getFirestore(), sendGoodNews, event.params.postId, event.params.commentId, data);
});

export const onGoodNewsCommentRemoved = onDocumentDeleted({ document: 'goodNews/{postId}/comments/{commentId}', ...BURST }, async (event) => {
  await onGoodNewsCommentDeleted(getFirestore(), event.params.postId);
});

// La gazette (récits 115, 116): the count and the 2 latest comments of a card, kept on its thread.
export const onGazetteCommentWritten = onDocumentCreated('gazetteThreads/{threadId}/comments/{commentId}', async (event) => {
  await refreshGazetteThread(getFirestore(), event.params.threadId);
  // The people concerned are told (PR 7 du brief); a failing notice never stops the count above.
  const comment = event.data?.data() as GazetteCommentData | undefined;
  if (comment) await notifyGazetteComment(getFirestore(), send, event.params.threadId, event.params.commentId, comment);
});

// The J'aime of a card (récit 147): the author of the publication hears who reacted, once an hour at most.
export const onGazetteThreadWritten = onDocumentWritten('gazetteThreads/{threadId}', async (event) => {
  const before = event.data?.before.data()?.reactions as Record<string, unknown> | undefined;
  const after = event.data?.after.data()?.reactions as Record<string, unknown> | undefined;
  try {
    await notifyGazetteReactions(getFirestore(), send, event.params.threadId, before, after);
  } catch (e) {
    console.error('gazetteReactions', e);
  }
});

export const onGazetteCommentRemoved = onDocumentDeleted({ document: 'gazetteThreads/{threadId}/comments/{commentId}', ...BURST }, async (event) => {
  await refreshGazetteThread(getFirestore(), event.params.threadId);
});

// --- Trips (V3, récit 14) ---------------------------------------------------------------------

export const onTripStepUpdated = onDocumentUpdatedWithAuthContext('trips/{tripId}/steps/{stepId}', async (event) => {
  const before = event.data?.before.data() as StepData | undefined;
  const after = event.data?.after.data() as StepData | undefined;
  if (!before || !after || !isNewArrival(before, after)) return;
  await notifyArrival(getFirestore(), send, event.params.tripId, after, actorUid(event));
  if (after.arrivedBy) {
    const by = after.arrivedBy;
    await giveSouvenir(getFirestore(), send, by, 'firstArrival', new Date());
    await grow('arrival', () => addLeaf(getFirestore(), by, treeMark.arrival(event.params.tripId, event.params.stepId), new Date()));
  }
});

// « Documents » (récit 105, règle 41): a removed document takes its file with it, even when the
// admin principal removed it or the app was cut between the file and the record.
export const onTripDocumentDeleted = onDocumentDeleted({ document: 'trips/{tripId}/documents/{docId}', ...BURST }, async (event) => {
  const path = tripDocumentFile(event.params.tripId, event.params.docId, event.data?.data() as TripDocumentData | undefined);
  if (path) await getStorage().bucket().file(path).delete({ ignoreNotFound: true });
});

// Photos d'un voyage (récit 104, règle 34): never a notice per photo, a burst told later.
export const onTripPhotoCreated = onDocumentCreated({ document: 'trips/{tripId}/photos/{photoId}', ...BURST }, async (event) => {
  // Albums v2 (récit 130): its line in the index, in the album of the trip.
  const line = albumRecordLine('trips', event.params.tripId, event.params.photoId, event.data?.data());
  if (line) await addLine(getFirestore(), line);
  await addTripPhotoToBurst(getFirestore(), event.params.tripId, event.data?.get('authorId'), new Date());
});

// « Le mot de l'étape » (récit 88) goes with its step, with its hearts and comments.
const partStepDeletedWord = async (event: Deleted<{ tripId: string; stepId: string }>) => {
  // And its voice notes (récit 104, règle 35): one failing never keeps the other.
  const results = await Promise.allSettled([
    deleteStepWord(getFirestore(), event.params.tripId, event.params.stepId),
    deleteStepVoiceNotes(getFirestore(), event.params.tripId, event.params.stepId),
    // And its films of the day (récit 108).
    deleteStepFilms(getFirestore(), event.params.tripId, event.params.stepId),
    // And the photo chosen for it (récit 140), with the files sent for it.
    deleteStepCover(getFirestore(), event.params.tripId, event.params.stepId, async (prefix) => {
      await getStorage().bucket().deleteFiles({ prefix });
    }),
  ]);
  for (const r of results) if (r.status === 'rejected') throw r.reason;
};

// A removed voice note takes its file with it, whoever removed it (récit 104, règle 35).
export const onTripVoiceNoteDeleted = onDocumentDeleted({ document: 'trips/{tripId}/voiceNotes/{noteId}', ...BURST }, async (event) => {
  const path = voiceNoteFile(event.params.tripId, event.params.noteId, event.data?.data());
  if (path) await getStorage().bucket().file(path).delete({ ignoreNotFound: true });
});

// Film de la journée (récit 108, règle 32): one notice to the followers of the trip, never per photo.
export const onTripFilmCreated = onDocumentCreated('trips/{tripId}/films/{filmId}', async (event) => {
  await notifyFilm(getFirestore(), send, event.params.tripId, event.data?.data() as FilmData | undefined);
});

// A removed film takes its file with it, whoever removed it (récit 108).
export const onTripFilmDeleted = onDocumentDeleted('trips/{tripId}/films/{filmId}', async (event) => {
  const path = filmFile(event.params.tripId, event.params.filmId, event.data?.data() as FilmData | undefined);
  if (path) await getStorage().bucket().file(path).delete({ ignoreNotFound: true });
  await deleteGazetteThreadsOfThing(getFirestore(), { film: event.params.filmId, trip: event.params.tripId });
});

// La story du jour (récit 142): its creation tells the followers once; adding to it tells nobody.
export const onTripStoryCreated = onDocumentCreated('trips/{tripId}/stories/{day}', async (event) => {
  await notifyStory(getFirestore(), send, event.params.tripId, event.params.day, event.data?.data() as StoryData | undefined);
});

// A video taken out of a story takes its files with it; a story left empty goes.
export const onTripStoryUpdated = onDocumentUpdated('trips/{tripId}/stories/{day}', async (event) => {
  const before = event.data?.before.data() as StoryData | undefined;
  const after = event.data?.after.data() as StoryData | undefined;
  const bucket = getStorage().bucket();
  for (const path of removedStoryVideoFiles(event.params.tripId, before, after)) await bucket.file(path).delete({ ignoreNotFound: true });
  if (isEmptyStory(after)) await event.data?.after.ref.delete();
});

// A removed story takes the files of its videos and its J'aime and comments; its photos stay in the album.
export const onTripStoryDeleted = onDocumentDeleted('trips/{tripId}/stories/{day}', async (event) => {
  const bucket = getStorage().bucket();
  for (const path of storyVideoFiles(event.params.tripId, event.data?.data() as StoryData | undefined)) await bucket.file(path).delete({ ignoreNotFound: true });
  await deleteGazetteThreadsOfThing(getFirestore(), { story: event.params.day, trip: event.params.tripId });
});

// Le film du voyage (récit 142, fin de voyage): its publication tells the followers once.
export const onTripEndFilmCreated = onDocumentCreated('trips/{tripId}/tripFilm/{filmId}', async (event) => {
  await notifyEndFilm(getFirestore(), send, event.params.tripId, event.data?.data() as EndFilmData | undefined);
});

// A removed film of the trip takes its file and its J'aime and comments with it.
export const onTripEndFilmDeleted = onDocumentDeleted('trips/{tripId}/tripFilm/{filmId}', async (event) => {
  const path = endFilmFile(event.params.tripId, event.params.filmId, event.data?.data() as EndFilmData | undefined);
  if (path) await getStorage().bucket().file(path).delete({ ignoreNotFound: true });
  await deleteGazetteThreadsOfThing(getFirestore(), { film: event.params.filmId, trip: event.params.tripId });
});

const partTripDeleted = async (event: Deleted<{ tripId: string }>) => {
  // Albums v2 (récit 130): the photos moved into its album go back where they came from.
  await sendBackMovedPhotos(getFirestore(), `trips:${event.params.tripId}`);
  await deleteTripContents(getFirestore(), event.params.tripId);
  // The photos of the trip and their thumbnails (récit 15), all under trips/{tripId}/.
  await getStorage().bucket().deleteFiles({ prefix: `trips/${event.params.tripId}/` });
  await deleteGazetteThreadsOfThing(getFirestore(), { trip: event.params.tripId });
};

// « Ma valise » (récit 62): a participant taken off the trip leaves their bag behind. It goes,
// so it never comes back to them nor stays in the database for nothing. The documents of the trip
// stop being shared with them too (relecture de la 598), except their own.
const partTripParticipantsChanged = async (event: Updated<{ tripId: string }>) => {
  const gone = leftTheTrip(event.data?.before.get('participantIds'), event.data?.after.get('participantIds'));
  await dropBags(getFirestore(), event.params.tripId, gone);
  await unshareDocuments(getFirestore(), event.params.tripId, gone);
};

// Voyage partagé (DEV-9, audit M1): a follower of another family stays only if the creator of the
// trip is in that family and the account is a member there.
const partTripGuests = async (event: Written<{ tripId: string }>) => {
  const before = event.data?.before.data();
  const after = event.data?.after;
  if (!after?.exists || !guestsChanged(before, after.data())) return;
  const trip = after.data() as Parameters<typeof guestsToDrop>[1] & { guestNames?: unknown };
  await dropGuests(after.ref, await guestsToDrop(after.ref, trip));
  // Audit F1: names and families of the guests leave the trip, readable by all its followers.
  await moveOldGuestFields(after.ref, (await after.ref.get()).data() ?? {});
};

// Audit F1: a name or a family of a guest written apart from the trip is checked the same way.
export const onTripGuestDetailWritten = onDocumentWritten('trips/{tripId}/guests/{uid}', async (event) => {
  const tripRef = event.data?.after.ref.parent.parent ?? event.data?.before.ref.parent.parent;
  if (!tripRef || !event.data?.after.exists) return;
  const trip = await tripRef.get();
  if (!trip.exists) {
    await event.data.after.ref.delete();
    return;
  }
  const data = trip.data() as Parameters<typeof guestsToDrop>[1] & { creatorId?: unknown };
  // A member without the app yet waits here (m-{memberId}), off the trip, until their first sign-in.
  const waiting = pendingMemberId(event.params.uid);
  if (waiting !== null) {
    const familyId = String(event.data.after.get('familyId') ?? '');
    if (!(await pendingGuestAllowed(data, waiting, familyId))) {
      await event.data.after.ref.delete();
      return;
    }
    // Bug 13/12: that member may already have the app there; then they follow at once.
    await adoptIfSignedIn(adminFirestore(), event.data.after.ref, waiting, familyId);
    return;
  }
  const uids = Array.isArray(data.guestUids) ? data.guestUids : [];
  if (!uids.includes(event.params.uid)) {
    await event.data.after.ref.delete();
    return;
  }
  await dropGuests(tripRef, (await guestsToDrop(tripRef, data)).filter((u) => u === event.params.uid));
});

// Les comptes du voyage (récit 16 bis) live out of the trip: they go with it.
const partTripDeletedAccounts = async (event: Deleted<{ tripId: string }>) => {
  await deleteExpenseBook(getFirestore(), 'trip', event.params.tripId);
};

// Les comptes d'un événement (PRODUIT-57) go with it too.
const partEventDeletedAccounts = async (event: DeletedAuth<{ eventId: string }>) => {
  await deleteExpenseBook(getFirestore(), 'event', event.params.eventId);
  // The cards of the event in la gazette, and their comments (renfort sur #685, C2).
  await deleteGazetteThreadsOfThing(getFirestore(), { event: event.params.eventId });
};

// Each change of an expense goes in its history, with who made it (récit 16 bis).
export const onExpenseWritten = onDocumentWrittenWithAuthContext('expenseBooks/{bookId}/expenses/{expenseId}', async (event) => {
  const before = event.data?.before.data() as ExpenseData | undefined;
  const after = event.data?.after.data() as ExpenseData | undefined;
  const db = getFirestore();
  const uid = actorUid(event);
  const actor = uid ? memberForUid(await loadMembers(db), uid) : null;
  const entry = historyEntry(before, after, actor);
  if (entry) await writeExpenseHistory(db, event.params.bookId, event.params.expenseId, entry);
});

// Capsule temporelle (récit 39): a removed capsule takes its photos with it.
export const onCapsuleDeleted = onDocumentDeleted('capsules/{capsuleId}', async (event) => {
  const authorId = event.data?.get('authorId');
  if (typeof authorId !== 'string' || authorId === '') return;
  await getStorage().bucket().deleteFiles({ prefix: `capsules/${authorId}/${event.params.capsuleId}/` });
});

// An author who leaves: the admin principal sees how many sealed capsules are left (PRD rév. 184).
const partMemberDeletedCapsules = async (event: Deleted<{ memberId: string }>) => {
  const firstName = String(event.data?.get('firstName') ?? '');
  await countLeftovers(getFirestore(), event.params.memberId, firstName, new Date());
};

// The admin principal confirmed: those capsules are deleted unread.
export const onCapsuleLeftoversUpdated = onDocumentUpdated('capsuleLeftovers/{memberId}', async (event) => {
  if (event.data?.after.get('deleteAsked') !== true || event.data?.before.get('deleteAsked') === true) return;
  await deleteLeftovers(getFirestore(), event.params.memberId);
});

// La fiche membre (récit 7 bis) leaves with its member.
const partMemberDeletedCard = async (event: Deleted<{ memberId: string }>) => {
  await getFirestore().collection('memberCards').doc(event.params.memberId).delete();
};

// Récit 114 (lot A2): everything they shared goes with them, recipes, photos and comments (list in
// memberShares.ts). Capsules keep their rule.
const partMemberDeletedShares = async (event: Deleted<{ memberId: string }>) => {
  await deleteSharedBy(getFirestore(), event.params.memberId, (prefix) => getStorage().bucket().deleteFiles({ prefix }));
};

// Arbre généalogique (récit 40): someone who leaves the tree takes their links with them.
const partMemberDeletedKin = async (event: Deleted<{ memberId: string }>) => {
  await removeMemberFromTree(getFirestore(), event.params.memberId);
};

export const onKinDeleted = onDocumentDeleted('kin/{kinId}', async (event) => {
  await removeKinFromTree(getFirestore(), event.params.kinId);
});

// Carnet de recettes (récit 38): a removed recipe takes its photos and comments with it, records
// and files. Each part is tried even if another fails, then the first failure is raised.
const partRecipeDeleted = async (event: Deleted<{ recipeId: string }>) => {
  const recipe = getFirestore().collection('recipes').doc(event.params.recipeId);
  const results = await Promise.allSettled([
    getFirestore().recursiveDelete(recipe.collection('photos')),
    getFirestore().recursiveDelete(recipe.collection('comments')),
    getStorage().bucket().deleteFiles({ prefix: `recipes/${event.params.recipeId}/` }),
    deleteGazetteThreadsOfThing(getFirestore(), { recipe: event.params.recipeId }),
  ]);
  const failed = results.find((r): r is PromiseRejectedResult => r.status === 'rejected');
  if (failed) throw failed.reason;
};

// A comment of a recipe added or removed (never edited): who commented, kept on the thread of its card (récit 157).
export const onRecipeCommentWritten = onDocumentWritten({ document: 'recipes/{recipeId}/comments/{commentId}', ...BURST }, async (event) => {
  if (event.data?.before.exists && event.data?.after.exists) return;
  await refreshOwnCommenters(getFirestore(), { recipe: event.params.recipeId });
});

// Récit 114 (lot A1): a recipe belongs to its author only. One written by an older app with a
// person of origin gets that person's first name as its origin text instead.
const partRecipeOrigin = async (event: Written<{ recipeId: string }>) => {
  const after = event.data?.after;
  if (!after?.exists) return;
  await dropOriginMember(getFirestore(), after.ref, after.data());
  // A new recipe: its tile rings (l'admin, 18/12), never an edit.
  if (!event.data?.before.exists) await announceRecipe(getFirestore(), send, event.params.recipeId, after.data(), new Date());
};

// « Le mot de l'étape » (récit 88) written: its tile rings for those who read the trip (l'admin, 18/12).
export const onTripWordCreated = onDocumentCreated('trips/{tripId}/words/{stepId}', async (event) => {
  await announceStepWord(getFirestore(), send, event.params.tripId, event.params.stepId, event.data?.data(), new Date());
});

// Albums v2 (récit 130): a line of the index added, moved or removed. It gets who sees the album
// it is in now, and the albums it left and joined are counted again.
export const onAlbumPhotoWritten = onDocumentWritten({ document: 'albumPhotos/{key}', ...BURST }, async (event) => {
  const before = event.data?.before.data();
  const after = event.data?.after.data();
  await onLineWritten(getFirestore(), event.params.key, before, after);
  // Supprimer une photo de Moments (Q4): it leaves its publication too.
  if (before && !after) {
    await removePostPhoto(getFirestore(), removeFiles, before);
    // DEV-1: the copies with grimaces of this photo leave the gazette with it.
    await removeGrimaceCopies(getFirestore(), removeFiles, typeof before.path === 'string' ? before.path : '');
  }
});

// « ＋ Nouvel album » removed by its creator (Q3): the photos moved into it go back where they came from.
export const onCustomAlbumDeleted = onDocumentDeleted('albums/{albumKey}', async (event) => {
  if (!event.params.albumKey.startsWith('custom:')) return;
  await sendBackMovedPhotos(getFirestore(), event.params.albumKey);
});

// « Changer la couverture » (récit 136): a photo chosen, or back to automatic: the cover is read again.
export const onAlbumCoverChosen = onDocumentUpdated('albums/{albumKey}', async (event) => {
  const before = event.data?.before.get('coverPhotoKey') ?? null;
  const after = event.data?.after.get('coverPhotoKey') ?? null;
  if (before === after) return;
  await refreshAlbum(getFirestore(), event.params.albumKey);
});

// « Qui est-ce ? » v2 (récit 131): a guess given or changed. Who answered (never what), the early
// reveal once every member with the app answered, then the notice of the reveal.
// A new « Qui est-ce ? »: its tile rings for the family (l'admin, 18/12).
export const onWhoIsItCreated = onDocumentCreated('whoIsIt/{postId}', async (event) => {
  await announceWhoIsIt(getFirestore(), send, event.params.postId, event.data?.data(), new Date());
});

export const onWhoIsItGuessWritten = onDocumentWritten('whoIsIt/{postId}/guesses/{memberId}', async (event) => {
  await onWhoIsItGuess(getFirestore(), send, event.params.postId, new Date());
});

// « Qui est-ce ? » v2 (récit 131): its author revealed it now (« Dévoiler maintenant »), or the
// early reveal set its date: the family is told once (whoIsItReveal.ts).
export const onWhoIsItUpdated = onDocumentUpdated('whoIsIt/{postId}', async (event) => {
  const after = event.data?.after.data();
  if (!after?.revealAt || after.revealedAt) return;
  const now = new Date();
  if (after.revealAt.toMillis() > now.getTime()) return;
  await announceWhoIsItIfRevealed(getFirestore(), send, event.params.postId, now);
});

// Albums v2 (récit 130): the album of an event shows its title and its day.
const partEventChangedForAlbums = async (event: UpdatedAuth<{ eventId: string }>) => {
  const before = event.data?.before.data();
  const after = event.data?.after.data();
  if (!before || !after) return;
  const same = before.title === after.title && before.date === after.date
    && before.targetType === after.targetType
    && JSON.stringify(before.memberIds ?? null) === JSON.stringify(after.memberIds ?? null);
  // A coup de main (récit 129 bis): who sees its album follows those named, lines included.
  if (!same) await onAlbumAccessChanged(getFirestore(), `events:${event.params.eventId}`);
};

// Albums v2 (récit 130): the album of a trip follows its title, its days and who follows it.
const partTripChangedForAlbumsTrigger = async (event: Updated<{ tripId: string }>) => {
  const before = event.data?.before.data();
  const after = event.data?.after.data();
  if (!before || !after) return;
  const same = before.title === after.title && before.startDate === after.startDate
    && JSON.stringify(before.readerIds ?? []) === JSON.stringify(after.readerIds ?? []);
  if (!same) await onTripChangedForAlbums(getFirestore(), event.params.tripId);
};

/** « Qui est-ce ? » (récit 43): a removed photo takes its answer, its guesses and its files with it. */
export const onWhoIsItDeleted = onDocumentDeleted('whoIsIt/{postId}', async (event) => {
  const post = getFirestore().collection('whoIsIt').doc(event.params.postId);
  const authorId = String(event.data?.get('authorId') ?? '');
  const results = await Promise.allSettled([
    getFirestore().recursiveDelete(post.collection('answer')),
    getFirestore().recursiveDelete(post.collection('guesses')),
    ...(authorId ? [getStorage().bucket().deleteFiles({ prefix: `whoIsIt/${authorId}/${event.params.postId}/` })] : []),
    // Its card of the gazette (29/11): its J'aime and its comments go with it.
    deleteGazetteThreadsOfThing(getFirestore(), { whoIsIt: event.params.postId }),
    // Albums v2 (récit 130): its photo leaves Moments.
    removeLinesOf(getFirestore(), `whoIsIt/${event.params.postId}`),
  ]);
  const failed = results.find((r): r is PromiseRejectedResult => r.status === 'rejected');
  if (failed) throw failed.reason;
});

/** A notice held during the quiet hours goes out with the sender it was made for. */
const sendHeld = async (token: string, notice: Notice & { goodNewsId?: string }) => {
  if (notice.goodNewsId && (notice.channel === 'goodNews' || notice.channel === 'comments')) {
    return sendGoodNews(token, { channel: notice.channel, title: notice.title, body: notice.body, goodNewsId: notice.goodNewsId });
  }
  return send(token, notice);
};

/**
 * Récit 135: a new iCal address, a new title or « Lire maintenant » (requestedAt) reads the
 * calendar at once; « Retirer l'adresse » clears the days. custody/days and override read nothing.
 */
export const onCustodyWritten = onDocumentWritten('custody/{docId}', async (event) => {
  if (!custodyNeedsRead(event.params.docId, event.data?.before.data(), event.data?.after.data())) return;
  await readCustody(getFirestore(), fetchIcs, new Date());
});

// Every 15 minutes. First the grouped reactions (PRD rév. 174: the notices due an hour after a first
// reaction) and the photos groupées of the trips (récit 104, règle 34): until the ménage du 03/12,
// they were the task goodNewsReactionDigests. Then, every other quarter (at :00 and :30), the work
// that ran every 30 minutes, unchanged.
export const arrivalReminder = onSchedule({ schedule: '*/15 * * * *', timeZone: 'Europe/Paris', timeoutSeconds: 300 }, async () => {
  try {
    await sendReactionDigests(getFirestore(), sendGoodNews, new Date());
  } catch (e) {
    console.error('reactionDigests', e);
  }
  try {
    await sendTripPhotoDigests(getFirestore(), send, new Date());
  } catch (e) {
    console.error('tripPhotoDigests', e);
  }
  // The J'aime of the gazette that waited the end of their hour (récit 147): every quarter, so
  // never more than 1 h 15 after the first.
  try {
    await sendHeldGazetteReactions(getFirestore(), send, new Date());
  } catch (e) {
    console.error('gazetteReactions', e);
  }
  // « À apporter » (récit 155): the notice of a new list, the résumés of the organizers, J-2.
  try {
    await sendBringNotices(getFirestore(), send, new Date());
  } catch (e) {
    console.error('bringNotices', e);
  }
  if (isHalfHourRun(new Date())) await everyHalfHour();
});

async function everyHalfHour(): Promise<void> {
  // Les défis du mois (récit 35 ter): the list filled once, the défi launched the 1st from 9 h,
  // the reminder of the 15th in the résumé of the day.
  try {
    const launched = await runDefis(getFirestore(), new Date());
    // Chaque tuile prévient la famille (l'admin, 18/12): the défi just launched.
    if (launched) await announceDefi(getFirestore(), send, launched, new Date());
  } catch (e) {
    console.error('defis', e);
  }
  // « Dire où je suis » (récit 117): the point of a position goes once its 2 h are over.
  try {
    await clearEndedPostPlaces(getFirestore(), new Date());
  } catch (e) {
    console.error('postPlaces', e);
  }
  // « Qui est-ce ? » v2 (récit 131): the photos whose date passed (18 h) are revealed to the family,
  // one notice each.
  try {
    await announceDueWhoIsIt(getFirestore(), send, new Date());
  } catch (e) {
    console.error('whoIsItReveal', e);
  }
  // « L'histoire sans fin » (récit 158, concours de fins): the story whose time came moves on at 9 h
  // (the end is near, the ends, the vote, the reveal), one notice each; a story of a single sentence
  // goes away without a word.
  try {
    await advanceTales(getFirestore(), send, new Date());
  } catch (e) {
    console.error('tales', e);
  }
  // Où est l'admin (récit 135): the calendar of custody, read again every 30 minutes. A failure
  // is written for Administration › Données and never stops the rest.
  try {
    await readCustody(getFirestore(), fetchIcs, new Date());
  } catch (e) {
    console.error('custody', e);
  }
  // « Image du jour » et « Ce jour-là » (récit 139): the feed of the day read once, from 6 h; a
  // failure is tried again at the next run. No notice: it comes in silence (DEV-1, l'admin 18/12).
  try {
    await readThisDay(getFirestore(), fetchFeed, new Date());
  } catch (e) {
    console.error('thisDay', e);
  }
  // « Notre année » (récit 154): the 31/12 from 6 h, one tile in the gazette of the family, told
  // to the family since 18/12 (l'admin: every tile rings).
  try {
    const year = await writeYearTile(getFirestore(), new Date());
    if (year !== null) await announceYearTile(getFirestore(), send, year, new Date());
  } catch (e) {
    console.error('yearTile', e);
  }
  // First what was held during the quiet hours (récit 6 quinquies), from 8 h. A failure waits
  // for the next run and never stops the rest.
  try {
    await sendHeldNotices(getFirestore(), sendHeld, new Date());
  } catch (e) {
    console.error('quietQueue', e);
  }
  // Then the bienvenues that waited, and what went past 3 notices an hour (avalanche du 21). A
  // failure waits for the next run and never stops the rest.
  try {
    await sendQueuedWelcomes(getFirestore(), send, new Date());
  } catch (e) {
    console.error('welcomeQueue', e);
  }
  try {
    await sendBurstHeld(getFirestore(), sendHeld, new Date());
  } catch (e) {
    console.error('burstQueue', e);
  }
  try {
    await sendArrivalReminders(getFirestore(), send, new Date());
  } catch (e) {
    console.error('arrivalReminders', e);
  }
  // Le rappel du soir des stories (récit 142, règle 11): once, at 20 h. A failure waits for the next evening.
  try {
    await sendStoryReminders(getFirestore(), send, new Date());
  } catch (e) {
    console.error('storyReminders', e);
  }
  // And the departures of a flight, a train or a bus, the day before and the morning (récit 112,
  // règle 46). A failure waits for the next run.
  try {
    await sendDepartureReminders(getFirestore(), send, new Date());
  } catch (e) {
    console.error('departures', e);
  }
  // And the reminders each one asked for on an event (récit 56). A failure waits for the next run.
  try {
    await sendMyReminders(getFirestore(), send, new Date());
  } catch (e) {
    console.error('myReminders', e);
  }
  // And « Ma valise » the day before a trip, from 18 h (récit 62). A failure waits for the next run.
  try {
    await sendPackingReminders(getFirestore(), send, new Date());
  } catch (e) {
    console.error('packing', e);
  }
  // No question of the week any more (l'admin, 30/11): nothing is published on Monday.
  // And the consumption of the day before, once from 8 h (récit 1 sexies).
  try {
    await checkConsumptionIfDue(getFirestore(), cloudMonitoring, send, new Date());
  } catch (e) {
    console.error('consumption', e);
  }
  // And the time capsules whose day has come (récit 39).
  try {
    await openDueCapsules(getFirestore(), send, new Date());
  } catch (e) {
    console.error('capsules', e);
  }
  // And, before it, the invitations to yesterday's albums (récit 41), once a day. A failure is
  // logged and tried again next time: it never stops the résumé or the polls.
  try {
    await queueAlbumInvitations(getFirestore(), new Date());
  } catch (e) {
    console.error('albumInvites', e);
  }
  // And the résumé of the day, once from 18 h (AVIS-14).
  try {
    await sendDigests(getFirestore(), send, new Date());
  } catch (e) {
    console.error('digests', e);
  }
  // And the polls whose end date has passed (récits 2 bis et 2 ter).
  try {
    await closeDuePolls(getFirestore(), new Date());
  } catch (e) {
    console.error('polls', e);
  }
  // The day's notice of the accounts (récit 16 bis) is no longer sent: the accounts left the app on
  // 01/12/2026 (the family uses Tricount). The expenses already written stay in the base.
  // And, on Sunday at 4 h, the list of the good news photos linked to nothing (note C de #263).
  // Read only: nothing is deleted before the 21/11. A failure never stops the rest.
  if (orphanReportDue(new Date())) {
    try {
      await reportOrphanGoodNewsPhotos(getFirestore(), listStoredFiles, new Date());
    } catch (e) {
      console.error('orphanPhotos', e);
    }
  }
}

/** The files under a prefix of the default bucket, with their date and size. */
const listStoredFiles = async (prefix: string): Promise<StoredFile[]> => {
  const [files] = await getStorage().bucket().getFiles({ prefix });
  return files.map((f) => ({
    name: f.name,
    updated: new Date(f.metadata.updated ?? f.metadata.timeCreated ?? 0),
    size: Number(f.metadata.size ?? 0),
  }));
};

const partMemberDeletedAnswers = async (event: Deleted<{ memberId: string }>) => {
  await deleteVotesOf(getFirestore(), event.params.memberId);
  await deleteQuietQueueOf(getFirestore(), event.params.memberId);
  await deleteSouvenirsOf(getFirestore(), event.params.memberId);
  await deleteTreeDataOf(getFirestore(), event.params.memberId);
  await deleteJoinMeOf(getFirestore(), event.params.memberId);
  await deleteDigestOf(getFirestore(), event.params.memberId);
  await deleteAnnouncementsOf(getFirestore(), event.params.memberId);
  await deleteTaleStateOf(getFirestore(), event.params.memberId);
};

// --- Sondages (récits 2 bis et 2 ter) ---------------------------------------------------------

export const onPollCreatedNotify = onDocumentCreated('polls/{pollId}', async (event) => {
  const data = event.data?.data() as PollData | undefined;
  if (data) await onPollCreated(getFirestore(), send, event.params.pollId, data);
});

export const onPollUpdated = onDocumentUpdatedWithAuthContext('polls/{pollId}', async (event) => {
  const before = event.data?.before.data() as PollData | undefined;
  const after = event.data?.after.data() as PollData | undefined;
  if (!before || !after) return;
  const db = getFirestore();
  // Modified (récit 127): the votes follow the options kept.
  await remapVotes(db, event.params.pollId, before, after);
  const uid = actorUid(event);
  const actor = uid ? memberForUid(await loadMembers(db), uid) : null;
  await onPollClosed(db, send, event.params.pollId, before, after, actor?.id ?? null);
});

export const onPollDeleted = onDocumentDeleted('polls/{pollId}', async (event) => {
  await deletePollVotes(getFirestore(), event.params.pollId);
  // The card of a coup de main in la gazette goes with its J'aime and comments (récit 129 bis).
  await deleteGazetteThreadsOfThing(getFirestore(), { poll: event.params.pollId });
});

// « Demander un coup de main » (récit 129 bis): enough yes complete it; a yes withdrawn once complete leaves its event.
export const onPollVoteWritten = onDocumentWritten('polls/{pollId}/votes/{memberId}', async (event) => {
  const before = (event.data?.before.data() ?? null) as VoteData | null;
  const after = (event.data?.after.data() ?? null) as VoteData | null;
  await onHelpVoteWritten(getFirestore(), send, event.params.pollId, event.params.memberId, before, after);
});

// --- « Rejoignez-moi » (récit 33) -----------------------------------------------------------------

export const onJoinMeCreatedNotify = onDocumentCreated('joinMe/{shareId}', async (event) => {
  const data = event.data?.data() as JoinMeData | undefined;
  if (data) await onJoinMeCreated(getFirestore(), send, event.params.shareId, data);
});

// --- Annonces de l'admin (récit 69) ---------------------------------------------------------

export const onAnnouncementCreatedNotify = onDocumentCreated('announcements/{announcementId}', async (event) => {
  const data = event.data?.data() as AnnouncementData | undefined;
  if (data) await onAnnouncementCreated(getFirestore(), send, event.params.announcementId, data, new Date());
});

/**
 * « Voir le planning dans mon agenda » (récit 49): https://…/calendarFeed?t=<token>, the secret link
 * of one member, read by their calendar every few hours. A wrong or replaced link gets a 404.
 */
export const calendarFeed = onRequest({ cors: false }, async (req, res) => {
  if (req.method !== 'GET' && req.method !== 'HEAD') {
    res.status(405).send('');
    return;
  }
  try {
    const feed = await feedFor(getFirestore(), req.query.t, new Date());
    if (feed === null) {
      res.status(404).send('');
      return;
    }
    res.set('Content-Type', 'text/calendar; charset=utf-8');
    res.set('Cache-Control', 'private, max-age=900');
    res.set('X-Robots-Tag', 'noindex');
    res.status(200).send(feed);
  } catch (e) {
    console.error('calendarFeed', e);
    res.status(500).send('');
  }
});


// The accommodations, restaurants and spots of a destination (récit 103) go with it.
const partStepDeletedPlaces = async (event: Deleted<{ tripId: string; stepId: string }>) => {
  await deleteStepPlaces(getFirestore(), event.params.tripId, event.params.stepId);
};

// « Verrouiller les inscriptions » (AUDIT-7, signupGate.ts): an address outside the family list
// cannot even create an account. Errors refuse too: Google then refuses the sign-up, and the
// person can try again a minute later.
// A whole processor: Google leaves a sign-up little time to be answered.
export const beforeFamilySignUp = beforeUserCreated({ cpu: 1, maxInstances: 1 }, async (event) => {
  const user = event.data;
  if (!(await mayCreateAccount(getFirestore(), user?.email, user?.emailVerified))) {
    throw new HttpsError('permission-denied', NOT_IN_FAMILY);
  }
});

// Voyage partagé (DEV-9 suite, guestMedia.ts): the links of the photos, videos and films of a trip
// for its followers from another family, checked here rather than in storage.rules.
export const guestTripMediaLinks = onCall(async (request) => {
  try {
    return { links: await guestTripLinks(request.data ?? {}, request.auth?.uid) };
  } catch (e) {
    if (e instanceof GuestMediaRefused) throw new CallError('permission-denied', 'Ce voyage ne vous est plus partagé.');
    console.error('guestTripMediaLinks', e);
    throw new CallError('internal', 'Réessayez plus tard.');
  }
});

// Voyage partagé (12/12): the participants of a shared trip, named on the guest's screen of the
// trip as in its family (guestMedia.ts): first name, surnom and color only.
export const guestTripPeopleOf = onCall(async (request) => {
  try {
    return { people: await guestTripPeople(request.data ?? {}, request.auth?.uid) };
  } catch (e) {
    if (e instanceof GuestMediaRefused) throw new CallError('permission-denied', 'Ce voyage ne vous est plus partagé.');
    console.error('guestTripPeopleOf', e);
    throw new CallError('internal', 'Réessayez plus tard.');
  }
});

// « L'histoire sans fin » (récits 158, 158 bis, 158 ter, tales.ts): every action on a story goes
// through here, so that its hidden sentences never reach a phone. The phone names its family; the
// caller must be one of its members (their verified Google address in its memberEmails), or the
// admin principal for what only they do (« Passer à la fin », hide a sentence, bring back to the gazette).
async function taleCaller(familyId: string, email: string): Promise<TaleCaller> {
  const db = adminFirestore();
  const rootEntry = await db.doc(`memberEmails/${email}`).get();
  const owner = (await db.doc('config/family').get()).get('ownerMemberId');
  const isOwner = rootEntry.exists && typeof owner === 'string' && rootEntry.get('memberId') === owner;
  const entry = familyId === ROOT_FAMILY ? rootEntry : await db.doc(`families/${familyId}/memberEmails/${email}`).get();
  const memberId = entry.exists && typeof entry.get('memberId') === 'string' ? (entry.get('memberId') as string) : null;
  return { memberId, isOwner };
}

export const tale = onCall(async (request) => {
  const token = request.auth?.token;
  const email = typeof token?.email === 'string' && token.email_verified === true ? token.email.toLowerCase() : null;
  const input = (request.data ?? {}) as Record<string, unknown>;
  const familyId = typeof input.familyId === 'string' && /^[A-Za-z0-9_-]{1,64}$/.test(input.familyId) ? input.familyId : null;
  if (email === null || familyId === null) throw new CallError('permission-denied', 'Connectez-vous à Familia.');
  try {
    if (familyId !== ROOT_FAMILY && !(await adminFirestore().doc(`families/${familyId}`).get()).exists) {
      throw new CallError('permission-denied', 'Cette famille n\'existe pas.');
    }
    const caller = await taleCaller(familyId, email);
    if (caller.memberId === null && !caller.isOwner) throw new CallError('permission-denied', 'Vous ne faites pas partie de cette famille.');
    const now = new Date();
    return await inFamilyOf(familyId, async () => {
      const db = getFirestore();
      switch (input.action) {
        case 'start': return startTale(db, send, caller, input.text, now);
        case 'write': return writeTale(db, send, caller, input.taleId, input.text, input.seen, input.forId, now);
        // « reveal »: what a phone older than the contest of ends sends for « Dévoiler ».
        case 'skipToEnd': case 'reveal': return skipToEnd(db, send, caller, input.taleId, now);
        case 'writeEnd': return writeTaleEnd(db, send, caller, input.taleId, input.text, input.forId, now);
        case 'vote': return voteTaleEnd(db, send, caller, input.taleId, input.key, input.forId, now);
        case 'skip': return skipTale(db, caller, input.taleId);
        case 'bringBack': return bringBackTale(db, caller, input.taleId, now);
        case 'hide': return hideTaleLine(db, caller, input.taleId, input.index);
        default: throw new CallError('invalid-argument', 'Action inconnue.');
      }
    });
  } catch (e) {
    if (e instanceof CallError) throw e;
    console.error('tale', e);
    throw new CallError('internal', 'Réessayez plus tard.');
  }
});

// AUDIT-15 (11/12): one trigger per path and type. Each part above is tried even if another fails
// (triggerParts.ts), then the first failure is raised; the twins « …Fam » follow (exportTwins).
// AUDIT-1 (21/12): members, trips and recipes had a « written » beside their « deleted » or
// « updated »; one « written » now sends each write to its parts (runWritten, triggerParts.ts).
export const onMemberWritten = onDocumentWritten({ document: 'members/{memberId}', timeoutSeconds: 300 }, (event) => runWritten(event, {
  written: { partMemberCarnet },
  updated: { partMemberCardChanged, partMemberBirthChanged, partMemberSignedInGuest, partMemberSignedIn },
  deleted: { partMemberDeleted, partMemberDeletedGifts, partMemberDeletedSurprises, partMemberDeletedCapsules, partMemberDeletedCard, partMemberDeletedShares, partMemberDeletedKin, partMemberDeletedAnswers },
}));
export const onTripWritten = onDocumentWritten('trips/{tripId}', (event) => runWritten(event, {
  written: { partTripGuests },
  updated: { partTripParticipantsChanged, partTripChangedForAlbumsTrigger },
  deleted: { partTripDeleted, partTripDeletedAccounts },
}));
export const onRecipeWritten = onDocumentWritten({ document: 'recipes/{recipeId}', ...BURST }, (event) => runWritten(event, {
  written: { partRecipeOrigin },
  deleted: { partRecipeDeleted },
}));
export const onEventDeleted = onDocumentDeletedWithAuthContext('events/{eventId}', (event) => runParts(event, { partEventDeleted, partEventDeletedAccounts }));
// « À apporter » dans la gazette (récit 155): the list follows the event to its new day.
const partEventMovedBringList = (event: UpdatedAuth<{ eventId: string }>) =>
  moveBringList(getFirestore(), event.params.eventId, event.data?.before.get('date'), event.data?.after.get('date'));

export const onEventUpdated = onDocumentUpdatedWithAuthContext('events/{eventId}', (event) => runParts(event, { partEventUpdated, partEventChangedForAlbums, partEventMovedBringList }));

// « À apporter » dans la gazette (récit 155): bringLists/{eventId} follows the lines of the event.
// What a guest did goes in the résumé of the organizer (PR 3).
const partBringList = (event: { params: { eventId: string }; data?: { before: { data(): DocumentData | undefined }; after: { data(): DocumentData | undefined } } }) =>
  syncBringList(getFirestore(), event.params.eventId, bringChanges(event.data?.before.data(), event.data?.after.data()));

export const onBringWritten = onDocumentWritten('events/{eventId}/bring/{itemId}', (event) => runParts(event, { partBringList }));
export const onStepDeleted = onDocumentDeleted({ document: 'trips/{tripId}/steps/{stepId}', ...BURST }, (event) => runParts(event, { partStepDeletedWord, partStepDeletedPlaces }));

// Plusieurs familles (récit 145): each trigger above also answers for another family, as
// « <name>Fam » on families/{fid}/<same path> (familyScope.ts).
exportTwins(exports);
