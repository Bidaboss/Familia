# Modèle de données Familia (Firestore)

Conventions : noms de collections et de champs en anglais, en camelCase. Dates sans heure au format `AAAA-MM-JJ` (texte). Adresses e-mail toujours en minuscules.

Les règles de sécurité sont dans `firebase/firestore.rules` et leurs tests dans `firebase/tests/`. Chaque lot qui ajoute une collection ajoute ses règles et ses tests.

## Reconnaître un membre (lot 2)

Un membre invité n'a pas encore de compte Firebase (pas d'UID) tant qu'il ne s'est pas connecté. Les règles le reconnaissent donc par **son adresse Google vérifiée** :

1. L'admin principal ou un chef de famille crée le membre dans `members/{memberId}` et l'entrée d'index `memberEmails/{email}` → `{ memberId }`.
2. À la connexion, Firebase fournit `request.auth.token.email` et `email_verified`. Les règles mettent l'adresse en minuscules et vérifient que `memberEmails/{email}` existe : c'est la fonction `isMember()`.
3. À la première connexion, l'appli écrit l'UID dans le champ `uid` du membre. C'est la seule écriture permise au membre sur son propre document, une seule fois, sans toucher aux autres champs.

Pourquoi un index séparé plutôt qu'une recherche : les règles Firestore ne peuvent pas faire de requête, seulement lire un document dont on connaît le chemin. L'adresse sert donc d'identifiant de document dans `memberEmails`.

Une personne connectée mais absente de la famille peut lire uniquement sa propre entrée `memberEmails/{son adresse}`, qui n'existe pas. L'appli affiche alors « ne fait pas partie de la famille » au lieu d'une erreur de permission.

## Plusieurs familles (récit 145, en cours, pas encore dans main)

La famille d'aujourd'hui reste **exactement où elle est**, à la racine (`members`, `events`, `gazettePosts`…). Chaque autre famille a **les mêmes collections** dans son dossier `families/{fid}/…` (par exemple `families/f2/gazettePosts/{postId}`). Pourquoi un dossier et pas un champ `familyId` : l'appli d'avant ne lit jamais `families/…`, donc elle ne voit rien des autres familles et aucune de ses requêtes ne casse ; avec un champ, les règles (qui ne filtrent pas) refuseraient ses requêtes.

- **`families/{fid}`** : `name` (40 caractères au plus), `colorIndex`, `background`, `createdAt`. La carte de la famille d'aujourd'hui est `families/racine` (ses données restent à la racine). Lue par ses membres et l'admin principal ; écrite par l'admin principal seul (carte 169) ; `racine` n'est jamais supprimée, une autre famille seulement vide (carte 168, vérifié par l'appli).
- **`familyAccess/{email}`** → `{ families: [fid, …] }` : les autres familles d'une adresse, pour que l'appli les trouve à la connexion. Écrit par l'admin principal avec le membre et son `memberEmails` de cette famille ; lu par la personne elle-même et l'admin principal.
- **Supprimer une famille** (carte 168) : l'écran Familles le permet seulement quand plus personne d'autre que l'admin principal n'y est (vérifié par l'appli, pas par les règles). Seules la carte `families/{fid}` et l'entrée `familyAccess` de l'admin partent ; ce qui reste dedans n'est plus atteignable et revient si la carte est recréée.
- **Un membre d'une famille** = un `members/{memberId}` et un `memberEmails/{email}` **dans le dossier de cette famille**. Un membre de deux familles garde le même identifiant dans les deux (fiche commune), avec un foyer et un rôle par famille.
- **Règles** (`firebase/firestore.rules`) : chaque collection est déclarée une fois, `match /{f=**}/gazettePosts/{postId}`, et répond à la racine comme dans `families/{fid}`. `fd()` donne le dossier de la famille de la requête : toutes les vérifications (membre, foyer, auteur, voyage…) regardent dans **cette famille seulement**. Un membre d'une seule famille ne lit ni n'écrit donc jamais rien de l'autre. Les collections dont un sous-dossier reprend le nom (`members`) ne répondent qu'à la racine d'une famille (`inSpace(f)`). Les règles ne se recopient pas : leur taille est plafonnée (voir `docs/deploiement.md`).
- **L'admin principal** reste celui de `config/family`, membre de la famille racine, et administre toutes les familles. `config/*` (lu par un membre de n'importe quelle famille) et `consumption` restent à la racine seulement ; les retours, rapports de plantage et mesures d'usage vont dans la famille ouverte.
- **Non-fuite** (règle de l'admin, 06/12) : ce qu'un membre publie reste dans la famille où il l'a publié. `firebase/tests/families.test.mjs` le vérifie dans les deux sens ; chaque évolution de ce chantier y ajoute son cas.
- Les réponses de tous les événements d'un coup (`collectionGroup('rsvps')`, pour l'export) ne sont plus lues que par l'admin principal, puisqu'elles couvrent toutes les familles.

## Collections

### `members/{memberId}`

| Champ | Type | Description |
|---|---|---|
| `firstName` | texte | Prénom affiché partout |
| `email` | texte ou null | Adresse Google, en minuscules. Null pour un enfant sans l'appli, et pour un membre préparé dont l'adresse sera ajoutée au moment de l'inviter (il ne peut pas se connecter avant) |
| `birthDate` | texte `AAAA-MM-JJ` ou null | Sert à calculer les anniversaires (lot 5) |
| `householdId` | texte | Foyer du membre |
| `profile` | `adult` \| `childWithApp` \| `childWithoutApp` | Droits du membre |
| `isAdmin` | booléen | Chef de famille de son foyer (ancien « admin »), toujours adulte. Plusieurs par foyer possibles |
| `colorIndex` | entier 0 à 12, facultatif | Couleur du membre parmi les 13 de l'appli. Sans valeur, l'appli en déduit une de l'identifiant |
| `parentIds` | liste de `memberId` | Pour un enfant : de 1 à 4 adultes responsables, qui doivent exister et être adultes (un beau-parent a les mêmes droits qu'un parent). Toujours vide pour un adulte (audit du lot 7) |
| `uid` | texte ou null | UID Firebase, écrit à la première connexion |

### `memberEmails/{email}`

| Champ | Type | Description |
|---|---|---|
| `memberId` | texte | Le membre qui a cette adresse |

Écrit uniquement par l'admin principal ou un chef de famille du foyer du membre, **dans la même écriture groupée** (batch) que le membre :

- ajouter un membre : créer `members/{id}` et `memberEmails/{email}` ensemble ;
- changer son adresse : mettre à jour le membre, supprimer l'ancienne entrée et créer la nouvelle ;
- retirer un membre : supprimer `members/{id}` et son entrée ensemble. Sinon la personne garderait l'accès, et les règles refusent l'écriture.

## Admin principal et chefs de famille (lot 3, carte DEV-8)

- **L'admin principal** est nommé dans `config/family`, que seul le workflow GitHub « Créer le premier admin » écrit. Personne ne peut lui retirer ce rôle depuis l'appli. S'il perd l'accès, relancer ce workflow avec son adresse lui rend le rôle. Il a tous les droits sur toute la famille, y compris pour un foyer sans chef, et lui seul voit le menu « Administration » : nommer ou retirer les chefs, créer ou supprimer un foyer, sauvegarder les données (PRD, récit 1 ter).
- **Un chef de famille** (`isAdmin` à vrai) a les droits d'un adulte, plus ceux-ci, limités à son foyer (PRD, « Périmètre d'un chef de famille ») : ajouter, inviter, modifier ou retirer les membres de son foyer et changer leur profil ; choisir les adultes responsables des enfants de son foyer parmi les adultes de ce foyer ; renommer son foyer ; modifier ou supprimer les événements dont l'auteur est de son foyer.
- Un chef ne peut pas : agir sur un autre foyer, déplacer un membre vers un autre foyer, créer ou supprimer un foyer, nommer ou retirer un chef (ni retirer un membre qui est chef), toucher à l'admin principal ou à son propre rôle, sauvegarder les données.
- Si l'admin principal a choisi pour un enfant un adulte responsable d'un autre foyer, un chef peut modifier le reste de la fiche, mais plus les adultes responsables : les règles le refusent, et l'appli grise la liste.
- Un foyer n'est supprimé que par l'admin principal, et l'appli ne le propose que pour un foyer sans membres. Ses anciens événements restent dans le planning.
- La fiche membre de l'appli (lot 3c) vérifie en plus ce que les règles ne peuvent pas vérifier : une adresse qui n'appartient à aucun autre membre, des adultes responsables qui sont bien des adultes, une date de naissance qui n'est pas dans le futur. Hors ligne, la fiche se ferme au bout de 4 secondes et l'écriture part au retour du réseau. Limite connue : si les règles la refusent à ce moment-là, le refus passe inaperçu (le cache revient simplement à l'état du serveur). Le risque est faible, puisque la fiche vérifie les mêmes contraintes avant d'écrire.
- Retirer un membre retire aussi son identifiant des `parentIds` des enfants qui le listaient, dans le même batch. L'appli refuse de retirer le seul adulte responsable d'un enfant, et réserve à l'admin principal le retrait d'un adulte responsable d'un enfant d'un autre foyer.
- Les rôles sont lus en direct : un chef dont le rôle est retiré perd les boutons d'ajout et de modification tout de suite.
- Personne ne peut modifier le champ `uid` : seul le membre le lie, à sa première connexion.
- Les règles vérifient la forme d'un membre : prénom de 1 à 40 caractères, adresse en minuscules, date au format `AAAA-MM-JJ`, foyer existant, un enfant a au moins un adulte responsable, un enfant sans l'appli n'a pas d'adresse, un chef est forcément adulte.
- Limite de Firestore : une écriture lit au plus 10 documents dans les règles. Chaque adulte responsable coûte une lecture, d'où un seul `getAfter` par adulte.

### `households/{householdId}`

| Champ | Type | Description |
|---|---|---|
| `name` | texte | Nom du foyer |
| `isTest` | booléen, facultatif | `true` pour le foyer de test (contrôle de la prod, `docs/deploiement.md`). Posé dans la console Firebase seulement : les règles refusent ce champ à l'appli |

**Le foyer de test est caché à la famille.** L'appli le retire de `observeFamily()` avec ses membres (`familySeenBy`, `core/model/Member.kt`) : ils ne sont dans aucune liste, ni dans l'arbre, ni dans les choix de personnes. Seule une ligne d'Administration, Famille, le nomme. Un membre du foyer de test, lui, voit toute la famille. Côté serveur (`functions/src/testHousehold.ts`), `deliver` ne lui envoie rien et `realMembers` le retire de tout ce qui compte, attend ou fête « tout le monde ». La sauvegarde (récit 6 ter) le garde.

### `memberPhotos/{memberId}` (récit 3 bis, photo de profil)

| Champ | Type | Rôle |
|---|---|---|
| `jpeg` | bytes | Photo carrée de 512 px au plus, en JPEG, faite par l'appli (100 Ko visés, 150 Ko au maximum dans les règles) |
| `updatedAt` | timestamp | Heure du serveur au moment de l'envoi |

- **Qui la change :** le membre lui-même (enfant avec l'appli compris), tout adulte du même foyer pour un enfant (avec ou sans l'appli), et l'admin principal. Un chef de famille n'a pas de droit en plus ici.
- **Qui la lit :** toute la famille, et personne d'autre.
- **Retirer la photo** supprime le document. La suppression d'un membre retire aussi sa photo, dans le même lot d'écriture.
- **Pourquoi Firestore plutôt que Storage :** 13 photos d'environ 100 Ko tiennent largement dans un document chacune (la limite est de 1 Mo). Elles restent lisibles hors ligne, comme le reste. Les mêmes règles de sécurité les protègent. Et il n'y a aucun service ni aucune facturation de plus à activer.
- **L'export JSON ne contient pas les photos.**

### `memberCards/{memberId}` (récit 7 bis, fiche membre)

| Champ | Type | Rôle |
|---|---|---|
| `shoes` | texte, 20 caractères au plus, facultatif | Pointure (« 39 », « 30-31 ») |
| `tastes` | texte, 300 caractères au plus | Goûts, pour choisir un cadeau |
| `hobbies` | texte, 300 caractères au plus, facultatif | Loisirs et passions |
| `top`, `bottom`, `allergies` | texte, facultatifs | Anciens champs (tailles, allergies) : encore acceptés d'une appli pas à jour, plus affichés ni écrits |
| `updatedBy` | texte | Le membre qui a écrit la fiche |
| `updatedAt` | timestamp | Heure du serveur |

- **Qui la change :** les mêmes que pour la photo (le membre, un adulte du foyer pour un enfant, l'admin principal).
- **Qui la lit :** toute la famille, et personne d'autre.
- Une fiche vidée supprime le document. La fonction `onMemberDeletedCard` la supprime avec son membre.
- Derrière l'interrupteur `memberCard`.

### `events/{eventId}` (lot 4)

| Champ | Type | Description |
|---|---|---|
| `title` | texte, 1 à 80 caractères | Obligatoire |
| `date` | texte `AAAA-MM-JJ` | Obligatoire |
| `time` | texte `HH:mm` ou null | Heure facultative |
| `place` | texte (120 au plus) ou null | Lieu facultatif : le texte que montrent tous les écrans (pour « Chez un foyer », le nom du foyer) |
| `placeKind` | `address` \| `household` \| null, facultatif | Ce qu'est le lieu (récit 74). Absent ou null : « Autre », le texte libre des événements d'avant. `address` : une adresse, « Itinéraire » l'ouvre dans Maps ou Waze. `household` : « Chez un foyer ». Avec `address` ou `household`, `place` n'est jamais vide |
| `placeHouseholdId` | `householdId` ou null, facultatif | Le foyer de « Chez un foyer », qui doit exister ; null sinon. Ce n'est pas le destinataire : on peut fêter chez un autre foyer. L'adresse vient de la fiche du foyer (« Adresse du foyer », récit 66) ; sans elle, pas d'« Itinéraire » |
| `note` | texte (1 000 au plus) ou null | Note facultative |
| `mentionIds` | liste de `memberId`, facultative, 20 au plus | Les membres nommés « @Prénom » dans la note (l'admin, 19/11). Chacun nouvellement nommé reçoit « X t'a nommé dans « Titre » », directement, sans la notification habituelle en plus. Une série la copie sur chaque jour |
| `targetType` | `self` \| `child` \| `household` \| `family` \| `members` | Pour qui : moi, un enfant, un foyer, toute la famille, ou quelques membres (`members`, récit 129 bis) |
| `memberIds` | liste de `memberId` (1 à 30), seulement pour `members` | Les membres à qui il est destiné : le demandeur d'un « coup de main » et ceux qui ont dit oui. Seul le serveur crée un tel événement ; l'appli le modifie sans changer la liste, ou l'ouvre à un autre destinataire (la liste part alors). Il concerne ces membres et les adultes responsables d'un enfant nommé, pas leur foyer |
| `targetMemberId` | `memberId` ou null | L'auteur pour `self`, l'enfant pour `child`, sinon null |
| `householdId` | `householdId` ou null | Le foyer pour `household`, sinon null |
| `authorId` | `memberId` | L'auteur, jamais modifié |
| `authorName` | texte | Prénom de l'auteur au moment de la création : les événements d'un membre retiré restent lisibles (PRD, cas « séparation ») |
| `createdAt`, `updatedAt` | horodatage serveur | `createdAt` jamais modifié, `updatedAt` à chaque écriture |
| `coverPhoto` | texte ou null, facultatif | La photo de couverture (PRD, récit 44, module « Plus de photos ») : `events/{eventId}/cover/{memberId}/{photoId}`, sans « .jpg ». Les fichiers sont dans Storage à ce nom avec `.jpg` (1600 px) et `-thumb.jpg` (400 px). La personne qui l'ajoute ou la change ne peut désigner qu'une photo de son propre dossier |

Le destinataire est écrit dans l'événement, pour que les règles vérifient les droits sans lire d'autres événements.

Droits (PRD, « Droits par profil ») :

- **Lire** : tous les membres.
- **Créer** :
  - l'admin principal, pour qui il veut ;
  - un adulte (chef de famille compris), pour lui, pour un enfant dont il est adulte responsable, pour son foyer ou pour toute la famille ;
  - un enfant avec l'appli, pour lui seulement.
- **Modifier, supprimer** :
  - l'admin principal, tous les événements ;
  - chacun, les siens ;
  - un chef de famille, ceux dont l'auteur est un membre de son foyer, même pour toute la famille ;
  - un adulte, aussi ceux de ses enfants, écrits par eux ou pour eux.
  - Un nouveau destinataire doit être un de ceux que la personne a le droit de choisir.
- Un membre retiré : ses événements restent visibles, et seul l'admin principal peut encore les modifier ou les supprimer.

### `eventSeries/{seriesId}` (« Événements qui reviennent », PRD, récit 54)

Derrière l'interrupteur `recurringEvents`. Ce qui se répète, et comment. L'appli n'écrit que la série ; le serveur (`functions/src/series.ts`) écrit ses occurrences comme des événements ordinaires, `events/{seriesId}_{AAAAMMJJ}`, pour les 12 mois à venir. Le rappel de 18 h complète l'horizon chaque soir, sans nouvelle tâche planifiée.

- `title`, `time`, `place`, `note`, `targetType`, `targetMemberId`, `householdId`, `authorId`, `authorName`, `createdAt`, `updatedAt` : comme un événement. `placeKind` et `placeHouseholdId` (récit 74), facultatifs, aussi : le serveur les recopie sur chaque jour.
- `rule` : `freq` (`weekly`, `monthly`, `yearly`), `interval` (1, ou 2 pour « toutes les 2 semaines »), `monthlyBy` (`date`, `weekday` ou `last` pour un mensuel, sinon null ; `last` = « le dernier jour du mois », proposé pour un départ le 29, 30 ou 31, audit du 21/12), `start` (AAAA-MM-JJ), `until` (jour ou null), `count` (2 à 200, ou null). Jamais `until` et `count` ensemble. Comme le RFC 5545 : un 31 ou un 29 février seulement là où il existe, un 5e dimanche seulement dans les mois qui en ont un, et `count` compte aussi les jours retirés.
- `exdates` : les jours retirés un par un (« Cette fois seulement » supprimé), 100 au plus.
- `applyFrom` : « Celle-ci et les suivantes », le premier jour où les textes s'appliquent, ou null.
- Droits : lecture par tout membre ; création par l'auteur, avec `exdates` vide et un destinataire qu'il peut choisir ; modification et suppression avec les mêmes droits qu'un événement.

Une occurrence porte en plus `seriesId`, `occurrence` (son jour dans la série), `bySeries` (la marque du serveur) et, une fois changée à la main (« Cette fois seulement »), `detached: true` : la série ne la réécrit plus. Les règles gardent `seriesId`, `occurrence` et `bySeries` inchangés. Chaque occurrence a ses réponses, son « Qui apporte quoi », son covoiturage, ses commentaires, son rappel de la veille et sa ligne dans l'agenda. Une occurrence retirée par la série est marquée `cancelledBySeries` avant d'être supprimée : seuls ceux qui avaient répondu sont prévenus, et une seule fois quand plusieurs occurrences partent ensemble (`seriesTold` : ceux déjà prévenus par une occurrence plus tôt). La série d'un membre retiré garde ses occurrences mais n'en écrit plus de nouvelles. Une série qui échoue au complément du soir est seulement notée dans le journal : les rappels de la veille partent quand même.

### `events/{eventId}/rsvps/{memberId}` (lot 6)

Une réponse par membre et par événement (PRD, récit 4). L'identifiant du document est celui du membre concerné, donc il ne peut y avoir qu'une réponse par personne.

| Champ | Type | Description |
|---|---|---|
| `status` | `yes` \| `maybe` \| `no` | « Je viens », « Peut-être », « Je ne viens pas » |
| `answeredBy` | `memberId` | Qui a répondu : le membre lui-même ou un de ses adultes responsables |
| `updatedAt` | horodatage serveur | À chaque réponse |

Droits :

- **Lire** : tous les membres.
- **Répondre, changer ou retirer sa réponse** : le membre lui-même, ou un adulte responsable s'il s'agit d'un enfant. Personne d'autre, pas même l'admin principal, ne répond à la place de quelqu'un.
- L'événement et le membre doivent exister.
- Quand un événement est supprimé, la Cloud Function `onEventDeleted` efface ses réponses et prévient la famille. Quand un membre est retiré, `onMemberWritten` efface ses réponses à tous les événements.


### `events/{eventId}/photos/{authorId}_{slot}` (récit 41)

L'album d'un événement, caché derrière le module « Albums des événements » (`eventAlbums`). Il a la même forme que les photos d'un voyage (`authorId`, `authorName`, `slot` de 1 à 30, `createdAt`), et les fichiers vont dans Storage à `events/{eventId}/{authorId}/{slot}.jpg` et `{slot}-thumb.jpg`.

Droits : tous les membres voient l'album, comme l'événement. Un membre qui a répondu « Je viens » ajoute ses photos à partir du jour de l'événement (minuit en France : 22 h UTC la veille en été, 23 h en hiver ; les règles ouvrent toujours à 22 h UTC, donc en hiver une heure avant l'appli, sans danger). Supprimer une photo (récit 121, menu « ⋯ » de l'aperçu, avec confirmation) : son auteur, les adultes responsables de l'enfant qui l'a ajoutée (ses `parentIds` et le chef de famille de son foyer) et l'admin principal ; jamais la photo d'un autre adulte, même pour l'auteur de l'événement. `onEventPhotoDeleted` retire ensuite ses deux fichiers, et la carte de la gazette de ce jour (`gazetteThreads/album:events:{eventId}:{jour}`, avec ses J'aime et commentaires) quand c'était la dernière photo ajoutée ce jour-là. La suppression de l'événement emporte l'album et ses fichiers (`onEventDeleted`). Tests : `firebase/tests/eventAlbum.test.mjs` et `firebase/tests/storage.test.mjs`.

Le lendemain de l'événement, ceux qui ont répondu « Je viens » et n'ont pas encore mis de photo reçoivent une invitation douce, une ligne du résumé du jour (« Tes photos d'hier à mettre dans l'album »), jamais une notification à part. Il faut les modules `eventAlbums` et `digest`, et le résumé ne doit pas être coupé dans les réglages (`weekly`). Un enfant sans appli n'en reçoit pas. La tâche des 30 minutes (`queueAlbumInvitations`, `functions/src/albumInvites.ts`) le fait une fois par jour, grâce à la marque `albumInvites/{jour}` que seul le serveur écrit. Tests : `functions/test/albumInvites.test.ts`.

### `members/{memberId}/devices/{token}` (lot 8)

Les téléphones d'un membre, pour les notifications. L'identifiant du document est le jeton de notification (FCM) du téléphone, donc un même téléphone n'est enregistré qu'une fois.

| Champ | Type | Description |
|---|---|---|
| `updatedAt` | horodatage serveur | Dernière fois que l'appli a confirmé ce jeton |

Droits : seul le membre lui-même lit, ajoute ou supprime ses téléphones. Les Cloud Functions les lisent avec leur accès serveur, et suppriment le jeton d'une appli désinstallée.

### `members/{memberId}/settings/notifications` (lot 8)

| Champ | Type | Description |
|---|---|---|
| `dayBeforeReminder` | booléen | `false` coupe le rappel de la veille (PRD, récit 6 bis). Sans document, le rappel est actif. |
| `goodNews` | booléen, facultatif | `false` coupe les notifications des Bonnes nouvelles (récit 32). Sans valeur, elles sont actives. Ne coupe pas l'avis aux adultes responsables quand un enfant publie (carte AVIS-12). |
| `recap` | booléen, facultatif | `false` coupe « La semaine de la famille », le récap du dimanche à 18 h (récit 36). Sans valeur, il est actif. |
| `birthdayWishes` | booléen, facultatif | `false` coupe les avis des vœux d'anniversaire (récit 36) : « C'est l'anniversaire de … » et, pour soi, les cartes reçues. Sans valeur, ils sont actifs. |
| `souvenirs` | booléen, facultatif | `false` coupe l'avis « Nouveau souvenir » (récit 34). Sans valeur, il est actif. |
| `tree` | booléen, facultatif | `false` coupe l'avis « L'arbre du défi grandit » (récit 35). Sans valeur, il est actif. |
| `weekly` | booléen, facultatif | `false` coupe la famille « Rendez-vous de la semaine » (récit 6 quinquies) : la question de la semaine (récit 37), les souvenirs, le défi, le récap du dimanche et les vœux. Sans valeur, elle est active. |
| `planning`, `reminders`, `gifts`, `comments`, `helpRequests`, `trips` | booléens, facultatifs | Un interrupteur par famille (récit 6 quinquies), avec `goodNews` et `weekly` ci-dessus. `false` coupe la famille. Sans valeur, elle est active. Les trois niveaux en tête de l'écran « Notifications » règlent ces interrupteurs d'un coup : « Tout » les allume, « L'essentiel » ne garde que `planning` et `reminders`, « Presque rien » les éteint tous (il reste ce qui me vise directement). Un interrupteur changé ensuite compte toujours, et l'écran montre le niveau qui correspond, ou aucun. |
| `quietHours` | booléen, facultatif | Garde ce qui arrive entre 22 h et 8 h (heure de Paris) et l'envoie à 8 h en une seule notification, les surprises à part (récit 6 quinquies, rév. 266). Allumé sans valeur : seul `false`, choisi par le membre, l'éteint. |

Droits : seul le membre lui-même lit et modifie ses réglages. L'appli écrit chaque réglage en fusion, pour ne pas effacer l'autre.

Le filtre (`functions/src/prefs.ts`) s'applique côté serveur à chaque envoi, dans `notify` et dans les envois des Bonnes nouvelles et des coups de main : une notification coupée n'est pas envoyée du tout. Chaque canal Android appartient à une famille : `events` au Planning, `reminders` aux Rappels, `gifts` aux Cadeaux, `goodNews` aux Bonnes nouvelles, `comments` aux Commentaires et réactions, `helpRequests` à l'Entraide, `trips` aux Voyages, et `weekly`, `souvenirs`, `tree`, `recap` et `birthdays` aux Rendez-vous de la semaine. Ce qui me vise directement ne se coupe jamais : les canaux `joinMe`, `capsules`, `feedback` et `admin` (l'alerte de consommation, les annonces de l'admin), la Bonne nouvelle d'un enfant pour ses adultes responsables (AVIS-12), et ce qui concerne un coup de main que j'ai pris (merci, annulation, changement). Un enfant règle ses propres notifications : ses adultes responsables ne les rallument pas.

### `quietQueue/{memberId}` (récit 6 quinquies)

Les notifications gardées pendant les heures calmes d'un membre (`items`, chacune avec son heure, `heldAt`). À partir de 8 h, la tâche des 30 minutes les envoie, puis efface le document. Toute la nuit part en une seule notification, « Cette nuit dans Familia » avec ses titres (une seule part telle quelle), et chaque surprise à part sur son canal privé (`gifts`, `capsules`) : pas d'avalanche au réveil (rév. 266). Le document part avec le membre. Aucune règle ne l'ouvre, seules les fonctions l'utilisent.

### `config/presentation` et `presentationQueue/{memberId}` (récit 48, retirés le 18/11)

Le Mode présentation a été retiré le 18/11 (PRODUIT-132). `config/presentation` peut rester dans Firestore : personne ne le lit plus, et les règles le ferment à tous. `onPresentationWritten`, qui ne faisait plus rien, a été retirée le 21/12 (AUDIT-1) : « Publier Firebase » tourne avec `--force` et supprime la fonction en ligne. Ce qui pouvait rester dans `presentationQueue/{memberId}` part avec le membre ; plus rien n'y est écrit.

### `welcomeQueue/family`, `notifyLog/{memberId}` et `burstQueue/{memberId}` (avalanche du 21)

Pour qu'aucun téléphone ne sonne sans arrêt quand toute la famille arrive dans la même heure :
- **La bienvenue** : `welcomeQueue/family` garde `lastSentAt` (la dernière bienvenue envoyée) et `pending` (les arrivants qui attendent). La première arrivée part tout de suite. Celles des 30 minutes suivantes attendent, puis la tâche des 30 minutes les envoie en une seule notification, « Inès et 3 autres viennent d'arriver ». Chaque arrivant n'entend parler que des autres.
- **Au plus 3 notifications par heure et par membre** : `deliver()` note dans `notifyLog/{memberId}` (`at`, les heures des envois de la dernière heure) ce qui part. Au-delà de 3, la notification attend dans `burstQueue/{memberId}` (`items`, chacun avec `heldAt`). La tâche des 30 minutes l'envoie dès qu'une place se libère, en une seule notification « Dans Familia » qui compte comme un envoi. Une demande qui attend ma réponse (`direct` sur le Planning ou l'Entraide : un passager, un tour, un prêt) passe en tête, et la notification commence par « Une demande attend ta réponse. ». Elle est alors `direct`, et sonne la nuit comme la demande seule l'aurait fait. Deux notifications de même `tag` (les cartes de vœux du jour) ne gardent que la dernière, et une surprise garde son canal privé.
- Ne sont jamais comptés ni retenus : « Rejoins-moi », les rappels (`reminders`), les retours, l'admin et la bonne nouvelle de l'admin principal (la photo du repas). Ce que la nuit retient n'est pas compté, ni quand c'est retenu, ni quand ça part le matin.

Seules les fonctions lisent et écrivent ces trois collections, aucune règle ne les ouvre. `notifyLog` et `burstQueue` partent avec le membre.

### `weeklyRecaps/{AAAA-MM-JJ}` (récit 36)

Un document par dimanche, posé par la tâche de 18 h quand elle envoie « La semaine de la famille » : il garantit un seul envoi par semaine (`sentAt`, `expireAt` à 40 jours, effacé par le TTL de Firestore). Aucune règle ne l'ouvre.

Le dimanche, si le module `recap` est allumé, chaque membre qui a l'appli et n'a pas coupé `recap` reçoit une notification (canal `recap`, discret, donnée `recapWeek`) qui résume la semaine : les photos des Bonnes nouvelles des 7 derniers jours, les anniversaires des 14 prochains jours, la jauge du défi (si le module `tree` est allumé) et les voyages en cours que ce membre peut voir (`readerIds` : un voyage surprise reste caché). Sans nouvelle, le texte reste simple : « Les nouvelles de la famille, en un coup d'œil. » Au toucher, l'écran « La semaine de la famille » (`feature/recap`) relit lui-même ce que le membre peut voir : les 3 photos de la semaine (les plus aimées d'abord, sans compte ni nom, sans les Bonnes nouvelles qu'il a masquées), les anniversaires des 14 prochains jours, la jauge du défi et les voyages en cours qu'il suit. Chaque partie suit son module (`goodNews`, `trips`, `tree`).

Le dernier dimanche du mois, si le module `monthSlideshow` est allumé, la même notification annonce le diaporama du mois (récit 42) : « Le diaporama de novembre », « Les photos du mois et le défi, en un film à regarder. » Au toucher, de ce dimanche à la fin du mois, l'appli ouvre le diaporama au lieu de la semaine. Le diaporama montre aussi la jauge du défi du mois quand le module `tree` est allumé, qu'il vienne de Familia, de l'admin ou d'un foyer (récit 35 bis).

### `birthdayCards/{AAAA}-{forMemberId}-{authorId}` (récit 36, vœux d'anniversaire)

Une carte de vœux par membre et par anniversaire, derrière le module `birthdayWishes`.

| Champ | Type | Description |
|---|---|---|
| `forMemberId` | id de membre | La personne fêtée. Jamais soi-même. |
| `authorId`, `authorName` | id, texte | Qui écrit, signé de son prénom. |
| `text` | texte, 1 à 280 caractères | Le mot de la carte. |
| `year` | entier | L'année de l'anniversaire. |
| `createdAt`, `updatedAt` | horodatages serveur | |
| `likedBy` | id de membre ou `null`, facultatif | « J'aime » (récit 149) : qui a mis le cœur, la personne fêtée ou un adulte qui s'occupe de l'enfant (`caresFor`). |
| `likeNoticed` | booléen, serveur seul | L'auteur a déjà été prévenu du cœur : un cœur retiré puis remis ne le prévient pas deux fois. |

Droits : toute la famille lit les cartes (la fiche de la personne, la Bonne nouvelle du jour). Un membre écrit la sienne seulement le jour J, c'est-à-dire dans les 24 h qui suivent la Bonne nouvelle `goodNews/birthday-{AAAA}-{forMemberId}`. L'auteur change le texte ou retire sa carte ; personne d'autre n'y touche. L'appli ne montre jamais combien il y en a, ni qui n'en a pas envoyé, et il n'y a aucune relance (avis EXPERT n° 11).

Le jour J, la tâche de 10 h (`birthdayGiftReminders`) publie la Bonne nouvelle de Familia (`birthdayOf`, sans photo, `authorId` = `familia`), une seule fois, puis prévient la famille qui a l'appli, sauf la personne et ceux qui ont coupé `birthdayWishes` : « C'est l'anniversaire de Camille », « Envoie-lui tes vœux. » (canal `birthdays`, donnée `birthdayOf`). Chaque carte prévient la personne fêtée (`onBirthdayCardWritten`) avec les prénoms de tous ceux qui ont écrit ce jour-là, jamais un nombre ; les avis du jour portent la même étiquette (`birthdayCards-{AAAA}`) et se remplacent sur le téléphone. Quand un membre part, ses cartes écrites et reçues sont effacées.

« J'aime » (récit 149) : la personne fêtée, ou pour un enfant ses adultes responsables et le chef de son foyer (`caresFor`), met ou retire un seul cœur sur chaque carte reçue (`likedBy` seul change, signé de son id). Le premier cœur d'une carte prévient son auteur (`onBirthdayCardLikedTrigger`) : « Camille a aimé ta carte de vœux », canal `birthdays`, donnée `birthdayOf`. Une seule fois par carte, jamais pour son propre cœur, jamais un enfant sans l'appli ; la nuit (22 h à 8 h) attend 8 h, mais pas de plafond de 3 par heure (`uncapped`). Les six réactions de la gazette ne s'appliquent pas aux cartes.

Dans l'appli (`feature/wishes`), les cartes du dernier anniversaire s'affichent sur la fiche de la personne, en cartes Argile, sans compte. Le champ « Écris un mot à … » n'apparaît que le jour J, sur la fiche d'un autre, hors « Voir comme ». Le toucher d'un avis (`birthdayOf`) ouvre la fiche ; les avis de même étiquette (`notificationTag`) se remplacent aussi quand l'appli est ouverte.

« Mes premiers pas » (récit 61, module `firstSteps`) : une carte de l'Accueil, sans notification ni donnée nouvelle dans Firestore. Les trois gestes se cochent d'après ce que la famille voit déjà : `memberPhotos/{memberId}`, `memberCards/{memberId}` (`tastes` ou `hobbies` rempli, geste absent quand `memberCard` est éteint) et une réaction dans les 50 dernières Bonnes nouvelles. Le téléphone garde le premier jour d'affichage (la carte vit 14 jours), « Plus tard » (le jour), « Ne plus afficher » et le jour de « Bravo » (préférences `firstSteps-*-{memberId}`). Cachée en « Voir comme », où rien n'est gardé. Exception à la règle des modules : l'admin principal ne la voit pas tant que `firstSteps` est éteint pour la famille (PRD rév. 261).

« Il y a N ans » (récit 36, module `yearAgo`, étendu par la rév. 258) : une carte de l'Accueil, sans notification ni donnée nouvelle. L'appli regarde le même jour, de un à dix ans plus tôt (heure de Paris). Elle lit d'abord les Bonnes nouvelles publiées ce jour-là (`createdAt`, une requête par année) puis, sinon, les photos d'album prises ce jour-là (`takenAt`, sinon `createdAt`) : celles des voyages que le membre suit (`readerIds`) et, si le module `eventAlbums` est allumé, celles des événements de ce jour-là qui le concernent, comme dans « Albums » (une requête `date in [...]` sur `events`). Une Bonne nouvelle qu'il a masquée, un « Défi réussi » de Familia et un souvenir qu'il a écarté ne s'affichent pas. Le souvenir du matin reste le même toute la journée (préférence `yearAgoToday-{memberId}`, « date|clé »). Toucher une photo ouvre son album sur cette photo. « Ne plus me montrer ce souvenir » est gardé sur le téléphone (préférences `yearAgoDismissed-{memberId}`), rien n'est écrit dans Firestore ; il n'est pas proposé en « Voir comme ». L'admin principal peut aussi « Retirer ce souvenir pour tous », après confirmation : la clé va dans `config/app.memoriesHidden`.

## Cloud Functions (lot 8)

Le code est dans `firebase/functions`, en TypeScript, et tourne en Europe (`europe-west1`), avec une seule instance au plus.

| Fonction | Quand | Ce qu'elle fait |
|---|---|---|
| `onEventCreated` | Un événement est ajouté | Prévient les membres qui ont l'appli et que l'événement concerne, sauf l'auteur (PRD, récit 6, carte AVIS-7) |
| `onEventUpdated` | Un événement est modifié | Idem, plus ceux qui ont répondu « Je viens » ou « Peut-être », seulement si un champ visible a changé |
| `onEventDeleted` | Un événement est supprimé | Prévient comme une modification, puis efface ses réponses |
| `onMemberWritten` | Un membre est retiré | Efface ses réponses, ses téléphones et ses réglages |
| `dayBeforeReminder` | Chaque jour à 18 h, heure de Paris | Rappelle l'événement du lendemain à ceux qui ont répondu « Je viens » ou « Peut-être ». Un enfant sans l'appli est rappelé à ses adultes responsables (PRD, récit 6 bis). |

Un événement déjà passé ne prévient personne. L'auteur d'un changement est reconnu par son compte Firebase.

**Qui un événement concerne** (cartes AVIS-7 et AVIS-8) : une seule fonction le dit, `concerns` dans `functions/src/logic.ts`, et la même règle dans l'appli (`core/model/Audience.kt`), qui sert au filtre « Mon foyer » du planning. Un événement concerne un membre s'il est pour toute la famille, ou si sa cible est lui-même, son foyer, un membre ou un enfant de son foyer, ou un enfant dont il est adulte responsable (même dans un autre foyer). Un futur « cercle » ne changera que cette fonction.

**Canaux Android** (récit 6 quinquies) : chaque notification part sur un canal, que chacun peut couper dans les réglages Android : `events` (affiché « Planning »), `reminders`, `gifts`, `helpRequests` (Entraide ; le rappel de la veille d'un coup de main reste sur `reminders`), `goodNews` (Bonnes nouvelles), `trips` (Voyages : « bien arrivé » et son rappel), `comments` (Commentaires et réactions : pour l'instant les réactions groupées aux Bonnes nouvelles). Chaque module ajoute le sien en même temps que lui : `weekly` (Rendez-vous de la semaine). Les identifiants ne changent jamais, car Android y garde le choix du membre. Le canal d'un module n'est créé qu'une fois le module visible (`Feature`), pour ne pas montrer de catégorie vide dans les réglages. Un canal inconnu de l'appli retombe sur « Planning ».

Tests : `cd firebase && npm run test:functions` (la logique, et les fonctions contre l'émulateur Firestore, avec un faux envoi de notifications).

## Export JSON (lot 9)

L'admin principal crée une sauvegarde depuis Famille, puis « Administration » et « Sauvegarde des données » (PRD, récit 6 ter). Le sélecteur de fichiers d'Android lui laisse choisir le téléphone ou Google Drive. Le fichier `familia-sauvegarde-AAAA-MM-JJ.json` contient :

| Clé | Contenu |
|---|---|
| `app`, `formatVersion`, `appVersion`, `exportedAt` | « Familia », la version du format (1), la version de l'appli, l'heure de l'export (ISO 8601, UTC) |
| `households`, `members`, `events` | Les documents tels qu'ils sont stockés, avec leur `id` |
| `rsvps` | Les réponses, avec `eventId` et `memberId` |
| `helpRequests` | Les demandes de coup de main, avec leur `id` |
| `weeklyQuestions`, `weeklyAnswers` | Les questions de la semaine, et leurs réponses avec `questionId` et `memberId`. Les réponses d'une question n'y sont qu'à partir de son `revealAt` (48 h après sa publication), comme le veulent les règles |
| `capsules` | Les capsules temporelles que l'admin principal peut lire : celles qu'il a écrites et celles déjà ouvertes pour lui (PRD rév. 184). Les autres restent scellées, même dans la sauvegarde |
| `trips`, `tripSteps`, `tripItems` | Les voyages que l'admin principal suit (`readerIds`), avec leurs étapes et leur liste « à emporter » ; chaque étape et chaque objet porte son `tripId`. Les photos de voyage n'y sont pas, comme celles des albums |

Les données sont lues sur le serveur, jamais dans le cache du téléphone. Hors ligne, aucune sauvegarde n'est faite et l'appli demande de se connecter : une sauvegarde est complète ou n'existe pas. L'appli lit les données avant d'ouvrir le sélecteur, et si l'écriture échoue, elle supprime le fichier créé. Les documents sont triés par identifiant, donc deux exports des mêmes données donnent le même fichier. Ne sont pas exportés : `memberEmails`, qui se reconstruit à partir des membres, et les téléphones et réglages de chacun, que seul le membre concerné peut lire. À partir de la V2, les cadeaux s'ajouteront au fichier, avec un `formatVersion` augmenté si sa forme change. Ajouter une clé ne change pas la forme : `formatVersion` reste à 1.

### `config/app` (lot 10)

| Champ | Type | Description |
|---|---|---|
| `latestVersionCode` | nombre | Le `versionCode` de la dernière version publiée |
| `latestVersionName` | texte | Son nom affiché, par exemple « 0.2.0 » |
| `apkStoragePath` | texte | La place de l'APK dans le stockage Firebase (`releases/familia-<versionCode>.apk`), pour le télécharger depuis l'appli (récit 6 quater, CADRAGE-1) |
| `apkSize` | nombre | Sa taille en octets, vérifiée après le téléchargement |
| `apkSha256` | texte | Son empreinte SHA-256 (64 caractères hexadécimaux), vérifiée avant l'installation |
| `minVersionCode`, `minVersionName` | nombre, texte, facultatifs | La plus ancienne version qui marche encore. Écrits seulement quand l'admin coche « Mise à jour obligatoire » en lançant « APK de publication » (la version publiée devient le minimum). Absents : personne n'est jamais bloqué. En dessous : écran plein « Cette version de Familia ne peut plus marcher » (maquette mise-a-jour v2, D) |
| `features` | map texte → booléen | Les modules allumés pour la famille (`gifts`, `helpRequests`, `trips`, `home`…). Un module absent ou à `false` reste caché, sauf pour l'admin principal |
| `discoverOrder` | liste de textes (20 au plus), facultatif | L'ordre d'« À découvrir » choisi par l'admin principal (clés des modules : `weeklyQuestion`, `recipes`…). Les clés inconnues sont ignorées, et les modules absents suivent dans l'ordre par défaut |
| `shakeShow` | texte, facultatif | Ce que joue une secousse de l'Accueil, choisi par l'admin principal : `santa` (par défaut, absent compris) ou `season` |
| `memoriesHidden` | liste de textes (300 au plus), facultatif | Les souvenirs d'« Il y a N ans » (récit 36) que l'admin principal a retirés pour tous : leurs clés (`news-{id}`, `trip-{tripId}-{photoId}`, `event-{eventId}-{photoId}`). Ajoutées une à une (`arrayUnion`) par lui seul ; la photo ou la Bonne nouvelle reste à sa place. |

Si un champ de l'APK manque ou paraît faux, l'appli ne propose pas la mise à jour. L'ancien champ `apkFileId` (identifiant Drive) est effacé par le workflow depuis le 20/12/2026.

Droits : tous les membres le lisent. Le workflow « APK de publication » écrit les champs de version et d'APK. Depuis l'appli, seul l'admin principal modifie `features`, `discoverOrder`, `memoriesHidden` et `shakeShow`, et rien d'autre (menu Administration, cartes « Modules » et « Ordre d'À découvrir »). Voir [mise-a-jour.md](mise-a-jour.md).

### `config/family` (carte DEV-8)

| Champ | Type | Description |
|---|---|---|
| `ownerMemberId` | texte | Le membre qui est admin principal |

Droits : tous les membres le lisent, et personne ne l'écrit depuis l'appli. Le workflow « Créer le premier admin » l'écrit avec le compte de service. Si le document manque ou ne peut pas être lu, personne n'est admin principal : l'appli reste utilisable, et les chefs gardent leurs droits sur leur foyer.

## Listes et cadeaux (V2)

PRD, récits 7 à 10 bis. **La surprise est gardée par le serveur** : les règles refusent au bénéficiaire, même en dehors de l'appli, la lecture des listes surprises faites pour lui, des articles que d'autres ajoutent à ses listes, des réservations et des parts. Ce qui est caché vit donc dans des documents à part, jamais dans un champ d'un document qu'il peut lire. Tests : `firebase/tests/gifts.test.mjs`.

### `giftLists/{listId}`

| Champ | Type | Description |
|---|---|---|
| `kind` | `wishes` \| `own` \| `surprise` \| `ideas` | « Mes envies », ma liste d'occasion, une liste surprise pour un autre membre, ou « Idées de la famille » (récit 9 ter) |
| `title` | texte, 1 à 60 caractères | « Noël 2026 », « Anniversaire de … » |
| `occasion` | `christmas` \| `birthday` \| `birth` \| `other`, ou null | Null pour « Mes envies » |
| `date` | texte `AAAA-MM-JJ` ou null | Date de l'occasion. Null pour « Mes envies » |
| `beneficiaryId` | `memberId` | Celui qui reçoit les cadeaux |
| `viewerIds` | liste de `memberId` (40 au plus) | Ceux qui voient la liste. Vide pour « Mes envies », que toute la famille voit |
| `creatorId`, `creatorName` | `memberId`, texte | Qui a créé la liste, jamais modifiés |
| `revealed` | booléen | Faux à la création. Passé à vrai par la Cloud Function le lendemain de l'occasion : la liste est alors archivée et le bénéficiaire découvre tout |
| `coBeneficiaryIds` | liste de `memberId` (20 au plus) ou absent | « Mes envies » seulement (récit 73) : ceux avec qui l'une de ses envies est un cadeau commun. Écrit dans le même lot que l'envie, ne fait que grandir. Ces membres ne listent jamais les réservations de la liste : ils lisent celles des autres envies une par une |
| `createdAt`, `updatedAt` | horodatage serveur | |

- « Mes envies » d'un membre a l'identifiant `wishes-{memberId}`, il n'y en a donc qu'une. Elle est créée à la première envie ajoutée, et ne se supprime pas.
- Une liste `own` liste toujours son bénéficiaire et les adultes responsables d'un enfant parmi les `viewerIds`. Une liste `surprise` ne liste jamais son bénéficiaire, et son créateur n'en est pas le bénéficiaire.
- **Qui tient les listes d'un membre** : le membre lui-même, ou les adultes responsables d'un enfant sans l'appli (PRD, récit 7). Un enfant sans l'appli ne se connecte jamais, donc rien ne lui est caché côté serveur.
- **Lire** : toute la famille pour « Mes envies » ; les `viewerIds` pour les autres ; le bénéficiaire d'une liste surprise une fois `revealed` vrai.
- **Créer** : une liste `own` ou « Mes envies » pour un membre dont on tient les listes ; une liste `surprise` pour n'importe quel autre membre.
- **Modifier** (titre, occasion, date, `viewerIds`) et **supprimer** : le créateur, et pour une liste `own` ou « Mes envies », celui qui tient les listes du bénéficiaire. Une liste révélée ne se modifie plus.

- **« Idées de la famille »** (récit 9 ter, PRD rév. 209) : `ideas-{memberId}`, une par membre, permanente comme « Mes envies » (`occasion`, `date` null, `viewerIds` vide). Toute la famille la lit et y ajoute des idées, **sauf la personne**, qui ne la lit jamais, même en « Voir comme ». N'importe qui d'autre la crée à la première idée. Ses idées ont toujours `visibleToBeneficiary` faux. Elle remplace les listes surprises derrière l'interrupteur « Liste unique ».

Requêtes de l'appli, toutes acceptées par les règles : `viewerIds array-contains moi`, `kind == 'wishes'`, `beneficiaryId == moi` avec `revealed == true` pour retrouver les surprises révélées, et `kind == 'ideas'` avec `beneficiaryId != moi` (index composé `kind` + `beneficiaryId`).

### `giftLists/{listId}/items/{itemId}`

| Champ | Type | Description |
|---|---|---|
| `title` | texte, 1 à 80 caractères | |
| `url` | texte `http(s)://` (500 au plus) ou null | Lien facultatif |
| `price` | nombre de 0 à 100 000 ou null | Prix indicatif, en euros |
| `note` | texte (500 au plus) ou null | Taille, couleur… |
| `imageUrl` | texte `https://` (1 000 au plus), null ou absent | Facultatif : image lue dans l'aperçu d'un lien partagé (carte PRODUIT-34). Familia ne stocke aucune image |
| `photo` | texte, null ou absent | Facultatif (PRD, récit 44, module « Plus de photos ») : la photo envoyée par l'auteur, `giftLists/{listId}/{shared\|hidden}/{memberId}/{photoId}` sans « .jpg ». `shared` pour un article que la personne fêtée voit, `hidden` pour une idée qui lui est cachée : Storage ne lui donne jamais un fichier de `hidden` avant la révélation. Le serveur retire la photo avec l'article ou la liste |
| `authorId`, `authorName` | `memberId`, texte | Qui l'a ajouté, jamais modifiés |
| `visibleToBeneficiary` | booléen | Vrai seulement si l'auteur tient les listes du bénéficiaire et que la liste n'est ni une surprise ni « Idées de la famille ». Les règles l'imposent |
| `occasion` | `christmas` \| `birthday`, null ou absent | Récit 9 ter : l'occasion pour laquelle une envie est notée. Null ou absent : « Quand tu veux » |
| `alreadyBought` | booléen ou absent | Récit 68 (interrupteur « Déjà acheté ») : « Je l'ai déjà acheté, une participation me ferait plaisir ». Seulement sur « Mes envies », sur une envie que la personne voit. Personne ne la réserve ; on y participe. Reste vrai tant que `contributedTotal` n'est pas 0 |
| `contributedTotal` | entier positif ou absent | Récit 68 : total des participations en euros ronds. Jamais écrit par l'auteur : chaque participant le change de sa propre part, dans le même lot d'écritures que sa part |
| `coBeneficiaryId` | `memberId`, null ou absent | « Cadeau commun avec… » (récit 73), sur « Mes envies » seulement : un autre membre du foyer de la personne, enfants compris. La liste le nomme dans `coBeneficiaryIds` dans le même lot. L'envie apparaît aussi en bas de ses envies, sous « Cadeaux communs » (requête `coBeneficiaryId == lui` avec `visibleToBeneficiary == true` sur les « Mes envies » de son foyer). Une fois posé, il ne change plus et ne s'enlève plus : sinon ce membre lirait sa réservation. Si l'envie est supprimée, sa réservation reste cachée à tous ceux qui partagent une envie de la liste |
| `createdAt`, `updatedAt` | horodatage serveur | |

- **Lire** : ceux qui voient la liste. Le bénéficiaire ne lit que `visibleToBeneficiary == true` (l'appli filtre sa requête ainsi) jusqu'à la révélation.
- **Ajouter** : ceux qui voient la liste, tant qu'elle n'est pas révélée.
- **Modifier, supprimer** : l'auteur, tant que l'article n'est pas réservé et que la liste n'est pas révélée. Exception : le côté du bénéficiaire peut toujours modifier ou retirer ses propres articles, car un refus lui apprendrait que l'article est réservé. La Cloud Function prévient alors le réservant (PR des fonctions).
- **Cadeau commun avec…** (récit 73) : celui avec qui l'envie est partagée, ou le parent d'un enfant qui la partage, la modifie aussi, réservée ou non, sans changer `coBeneficiaryId`, `authorId` ni `visibleToBeneficiary`. Il ne la supprime pas. Il ne la réserve pas, n'y prend pas de part et n'y participe pas ; il ne lit ni sa réservation ni ses parts, comme le bénéficiaire. À la révélation, l'envie offerte va aussi dans son « On m'a offert », en `received/with-{bénéficiaire}-{itemId}`, et il est prévenu.

### `giftLists/{listId}/claims/{itemId}`

La réservation d'un article. Son identifiant est celui de l'article, donc un article n'est réservé qu'une fois.

| Champ | Type | Description |
|---|---|---|
| `type` | `solo` \| `shared` | « Je le prends » ou cadeau commun |
| `holderId`, `holderName` | `memberId`, texte | Le réservant, ou le responsable du cadeau commun |
| `createdAt` | horodatage serveur | |
| `sharesTotal`, `sharesCount` | nombre, entier | Cadeau commun : total et nombre des parts, tenus par une Cloud Function (absents tant qu'aucune part n'a changé) |
| `occasion` | `birthday` \| `christmas`, facultatif | « Mes envies » seulement (PRD rév. 186) : le prochain anniversaire ou le prochain Noël du bénéficiaire après la réservation, choisi par le réservant depuis son carnet. Absent, c'est celui des deux qui vient en premier. L'envie est dévoilée le lendemain. Les parts d'un cadeau commun suivent le choix du responsable |
| `revealAfter` | texte `AAAA-MM-JJ`, facultatif | Écrit par la copie « Liste unique » seulement : la date de la liste d'origine. La réservation est alors dévoilée le lendemain de cette date, quelle que soit son `occasion` |

- **Lire** : ceux qui voient la liste, sauf le bénéficiaire avant la révélation.
- **Réserver** : ceux qui voient la liste, sauf le bénéficiaire. Un enfant réserve seul, jamais en cadeau commun (carte PRODUIT-19).
- **Modifier** : le réservant, seulement `occasion`, sur « Mes envies ». Une Cloud Function (`onGiftClaimUpdated`) remet alors à jour le carnet du réservant et des participants.
- **Relâcher** : le réservant seulement, tant que la liste n'est pas révélée. Les parts d'un cadeau commun relâché sont effacées par une Cloud Function.

### `giftLists/{listId}/claims/{itemId}/shares/{memberId}`

Une part d'un cadeau commun, une par adulte. Aucun paiement ne passe par l'appli.

| Champ | Type | Description |
|---|---|---|
| `amount` | nombre de 0 (exclu) à 10 000 | Part déclarée, en euros |
| `memberName` | texte | Prénom de celui qui participe |
| `received` | booléen | Faux à la création. Le responsable le passe à vrai quand il a reçu la part |
| `updatedAt` | horodatage serveur | |

- **Lire** : la part elle-même, par son auteur ; toutes les parts, par le responsable du cadeau commun. Personne d'autre, même après la révélation (PRD rév. 151) : les autres participants voient le total sur la réservation.
- **Rejoindre** : un adulte qui voit la liste, pour lui-même, sur un cadeau commun.
- **Modifier** : le membre change son montant ; le responsable marque la part reçue ou non. Personne d'autre.
- **Retirer** : le membre ou le responsable.

### `giftLists/{listId}/items/{itemId}/contributions/{memberId}` (récit 68)

Une participation à une envie déjà achetée, une par adulte. Ce n'est pas une surprise : rien n'est caché puis dévoilé. Aucun paiement ne passe par l'appli.

| Champ | Type | Description |
|---|---|---|
| `amount` | entier de 1 à 10 000 | Participation en euros ronds |
| `memberName` | texte | Prénom de celui qui participe |
| `updatedAt` | horodatage serveur | |

- **Lire** : sa propre participation, par son auteur seul (récit 93). Qui tient les listes de la personne ne lit jamais un montant : il voit le total `contributedTotal` sur l'envie et les prénoms de `contributors`. Les autres ne voient que le total.
- **Participer, changer, retirer** : un adulte qui ne tient pas les listes de la personne, pour lui-même, sur une envie `alreadyBought`, en changeant `contributedTotal` du même montant dans le même lot.
- Une envie retirée ou marquée « Reçue » perd ses participations et leurs prénoms sur le serveur (`onGiftItemWritten`) ; « Je le prends » est refusé sur une envie déjà achetée.

### `giftLists/{listId}/items/{itemId}/contributors/{memberId}` (récit 93)

Le prénom de ceux qui participent à une envie déjà achetée, sans montant. Écrit dans le même lot que la participation.

| Champ | Type | Description |
|---|---|---|
| `memberName` | texte | Prénom de celui qui participe |
| `updatedAt` | horodatage serveur | |

- **Lire** : l'auteur, et qui tient les listes de la personne.
- **Écrire** : l'auteur seul, tant que sa participation existe ; **supprimer** : l'auteur, en même temps que sa participation.
- Une participation prise avant le récit 93 n'a pas de prénom ici : son auteur l'écrit la première fois qu'il la revoit dans l'appli.

### `giftLists/{listId}/received/{itemId}` (« On m'a offert », PRD, récit 10 bis)

Une envie offerte, sortie de « Mes envies » le lendemain de l'occasion de son bénéficiaire. Seule la liste `wishes-{memberId}` en a. Derrière l'interrupteur `config/app.features.wishesReveal`, en plus de `features.gifts`.

| Champ | Type | Description |
|---|---|---|
| `title`, `url`, `imageUrl` | texte | Repris de l'article |
| `givers` | liste de textes | Prénoms de ceux qui l'ont offerte : le responsable, puis les participants. Jamais les montants |
| `giverIds` | liste de `memberId` | Les mêmes donateurs, pour leur envoyer le « Merci » (PRD rév. 189) |
| `joint` | booléen | Vrai pour un cadeau commun |
| `occasion` | `birthday` ou `christmas` | L'occasion de la réservation |
| `year` | nombre | Année de l'occasion |
| `thanked` | booléen | Faux à la création, vrai quand le bénéficiaire a dit merci |
| `thankedAt` | horodatage serveur | Présent une fois le merci dit |
| `revealedAt` | horodatage serveur | |
| `self` | booléen, facultatif | Vrai pour « Je l'ai reçue » (rév. 232) : la personne l'a marquée elle-même, sans donneur. `occasion` et `year` sont alors nuls |
| `photo` | texte, facultatif | Avec « Plus de photos » (rév. 237) : la photo de l'envie, copiée par le serveur avant la suppression de l'article, à `giftLists/{listId}/received/{itemId}/photo` (+ `.jpg` et `-thumb.jpg`). Lue par tous les membres, alors que le document n'est lu que par ceux qui gardent les listes (écart accepté, voir `security-audit.md`). Écrite par le serveur seul, et effacée avec la liste. Absente si la copie a échoué. Aussi pour une envie marquée « Je l'ai reçue » : le déclencheur de la suppression la copie avant d'effacer l'ancienne |

- **Lire** : le bénéficiaire, et les adultes qui gardent ses listes (un enfant sans l'appli n'a rien de dévoilé).
- **Modifier** : le bénéficiaire, seulement pour passer `thanked` à vrai avec `thankedAt`.
- **Créer** : le serveur, à la révélation. Et « Je l'ai reçue » (rév. 232) : celui qui garde les listes de la personne, pour une envie qu'elle voit, dans le même lot que la suppression de l'envie, avec `self: true`, sans donneur, `thanked` faux. Une réservation de cette envie est annulée par le serveur, qui prévient son réservant (« … a déjà reçu … ») sans rien dire à la personne.
- **Supprimer** : le serveur seul.
- **« Tu l'as offert ? »** : le matin de la révélation, le réservant de chaque envie dévoilée est invité à passer son carnet à « Offert », sauf s'il l'a déjà fait.

### Cloud Functions des cadeaux (`firebase/functions/src/gifts.ts`)

| Fonction | Quand | Ce qu'elle fait |
|---|---|---|
| (ancienne `revealGifts`) | Supprimée le 03/12/2026 | Depuis la bascule vers les surprises (25/11), plus rien n'est révélé. Le seul reste, l'effacement unique des anciennes réservations (`resetOldReservationsOnce`), passe par `birthdayGiftReminders` à 10 h. `revealGiftLists` et `revealWishes` (`wishesReveal.ts`) ne servent plus qu'à leurs tests |
| `birthdayGiftReminders` | Chaque jour à 10 h, heure de Paris | Efface d'abord une seule fois les anciennes réservations (repère dans `config`). À J-21 d'un anniversaire, prévient tous les adultes sauf le fêté, avec ses envies. À J-14, recommence si aucun article de ses listes n'est réservé (récit 10) |
| `onGiftItemWritten` | Un article est modifié ou supprimé | S'il était réservé, prévient le réservant et les participants (jamais le bénéficiaire), et met à jour leur carnet. Une suppression efface aussi la réservation et ses parts |
| `onGiftShareWritten` | Une part est ajoutée, modifiée ou retirée | Recalcule `sharesTotal` et `sharesCount` sur la réservation, et met à jour le carnet du participant |
| `onGiftClaimCreated` | Une réservation est faite | La reprend dans le carnet de son auteur |
| `onGiftClaimDeleted` | Une réservation est relâchée | Efface les parts du cadeau commun, et la retire du carnet de son auteur |
| `onReceivedGiftUpdated` | Le bénéficiaire dit « Merci » dans « On m'a offert » | Prévient chaque donateur, une seule fois : « X te dit merci ! » (canal gifts, PRD rév. 189) |
| `onGiftListDeleted` | Une liste est supprimée | Efface ses articles, réservations, parts et cadeaux reçus |
| `onMemberDeletedGifts` | Un membre est retiré | Efface les listes dont il est le bénéficiaire, et son carnet |

Une notification des cadeaux porte `listId` dans ses données à la place de `eventId`. Le bénéficiaire ne reçoit jamais de notification sur ses cadeaux, sauf celle de la révélation.

Tant que le module n'est pas allumé pour la famille (`config/app.features.gifts` différent de `true`), ces fonctions ne préviennent que l'admin principal (`config/family.ownerMemberId`), le seul à qui l'appli montre déjà le module. La révélation et le nettoyage se font quand même.

Limite connue : les règles ne vérifient pas que chaque identifiant de `viewerIds` est un membre (cela coûterait une lecture par personne). L'appli ne propose que des membres de la famille.

### `surprises/{surpriseId}` (brief Cadeaux et Surprise du 25/11)

Une surprise préparée pour une personne, le bénéficiaire, par ses membres. **Le bénéficiaire ne la lit jamais**, ni avant, ni le jour J, ni après, même s'il est l'admin principal : aucune exception dans les règles.

| Champ | Type | Règle |
|---|---|---|
| `beneficiaryId` | string | un membre qui existe ; ne change jamais |
| `title` | string | 1 à 60 caractères |
| `occasion` | string | `christmas`, `birthday` ou `other` |
| `date` | string | AAAA-MM-JJ |
| `memberIds` | string[] | 1 à 30, jamais le bénéficiaire, toujours le créateur |
| `creatorId`, `creatorName` | string | un adulte (PRODUIT, 25/11) ; ne changent jamais |
| `status` | string | `preparing` (la suite arrive avec « C'est offert ») |
| `createdAt`, `updatedAt` | timestamp | heure du serveur |

Lecture : les membres seulement (requête `memberIds array-contains`). Le créateur change les réglages et les membres. Un autre membre avec l'appli (adulte ou enfant avec l'appli) s'ajoute lui-même, et rien d'autre (« Rejoindre »), sans pouvoir la lire avant. Le créateur la supprime. « Prête » et « À confirmer » ne sont pas stockés : ils se déduisent des membres et de la date.

### `openSurprises/{surpriseId}`

`{beneficiaryId, title, creatorName, updatedAt}`, écrit par le créateur dans le même lot que la surprise (les valeurs sont vérifiées contre elle), supprimé avec elle. Lisible par toute la famille sauf le bénéficiaire : à la création d'une surprise, l'appli prévient qu'il en existe déjà une pour la même personne et propose « Rejoindre ».

### `notebooks/{memberId}/entries/{entryId}` (récit 9 bis, « Mon carnet de cadeaux »)

Ce que le membre prévoit d'offrir. Seul ce membre lit et écrit son carnet : ni la personne qui recevra, ni l'admin principal, ni quelqu'un qui agit pour lui. Le carnet n'est pas dans l'export.

| Champ | Type | Description |
|---|---|---|
| `source` | `idea`, `claim` ou `share` | Une idée privée, une réservation « Je le prends », ou une part d'un cadeau commun (ou un cadeau commun dont le membre est responsable) |
| `listId`, `itemId` | texte | Seulement pour `claim` et `share` : l'article repris. L'identifiant est alors `gift_{listId}_{itemId}` |
| `personId` | texte ou null | Le membre à qui offrir, ou null pour une personne hors famille |
| `personName` | texte de 1 à 40 caractères | Son prénom |
| `occasion`, `year` | comme une liste, et entier de 2020 à 2100, ou null | L'occasion. Celle d'une liste reprise vient de la liste ; pour « Mes envies », le membre la choisit |
| `title`, `url`, `price` | comme un article | Le prix d'une réservation est celui de l'article ; celui d'une part, le montant du membre |
| `note` | texte de 500 caractères au plus, ou null | Pour soi |
| `status` | `idea`, `bought`, `wrapped` ou `given` | Idée, Acheté, Emballé, Offert |
| `movedTo` | texte, facultatif | Écrit par la copie « Liste unique » : l'identifiant de l'entrée du cadeau copié. L'appli ne montre que l'une des deux |
| `createdAt`, `updatedAt` | horodatage serveur | |

- **Idée privée** : le membre la crée, la modifie et la retire. Elle ne réserve rien.
- **Réservation ou part reprise** : écrite par la fonction, qui garde le titre, le lien, le prix et la personne à jour. Le membre ne change que `status`, `occasion`, `year` et `note`, et ne la retire pas : elle part quand la réservation ou la part est retirée.

### `migrations/singleList/items/{listId}_{itemId}` (récit 9 ter, « Liste unique »)

Depuis le 23/11, l'appli n'a plus d'interrupteur « Liste unique » : elle est toujours allumée, et l'ancien onglet Cadeaux est retiré. `config/app.features.singleList` reste à `true` dans Firestore, car les fonctions la lisent encore (copie, révélation, rappels d'anniversaire) : ne pas l'effacer.

Écrit par la fonction seule, jamais lu par l'appli. Quand l'interrupteur `singleList` s'allume, chaque article d'une liste d'occasion non révélée est copié, sans rien effacer : dans « Mes envies » s'il est visible par la personne (avec l'occasion de sa liste si c'est Noël ou un anniversaire), sinon dans ses « Idées de la famille ». La copie a l'identifiant `from-{listId}-{itemId}` ; sa réservation, ses parts et les entrées de carnet des offrants suivent. Cette marque, écrite dans le même lot, empêche toute seconde copie : rallumer l'interrupteur ne copie que les nouveaux articles. Champs : `listId`, `itemId`, `target`, `copiedId`, `copiedAt`.

### `migrations/singleList/lists/{listId}` (récit 9 ter, « Liste unique »)

Écrit par la fonction seule, jamais lu par l'appli. Une liste n'est copiée que si tous ceux qui liraient sa copie la voient déjà (ses `viewerIds` couvrent toute la famille sauf la personne, les enfants sans l'appli mis à part). Sinon elle reste telle quelle : `status: 'skipped'`, `reason: 'audience'`, `missing` (le nombre de membres qui la verraient en plus). Une liste copiée porte `status: 'copied'`, ou `'partial'` si un article a échoué (il est repris au prochain allumage) : tant que l'interrupteur est allumé, la révélation du matin des anciennes listes la laisse de côté dans les deux cas, puisque ses cadeaux sont dévoilés un par un depuis « Mes envies » et les idées. Champ commun : `at`.

Juste après la copie, dans la même passe (l'ancienne `onSingleListSwitched`, PRODUIT-58, supprimée le 03/12/2026 : la copie est faite depuis le 19/11), le serveur efface les listes `copied` dont chaque article a sa copie (et sa photo quand il en avait une). Sans copie, aucune marque `copied` : rien n'est effacé. L'ancien interrupteur `oldListsCleanup` n'existe plus (sa fonction est supprimée depuis le 03/12/2026). La marque passe d'abord à `status: 'deleted'` (`deletedAt`) : les articles effacés ne préviennent alors personne, et les anciennes entrées de carnet (`movedTo`) partent aussi. Une liste gardée reçoit `cleanup` : `'item not copied'` ou `'photo not copied'`.

### `notebooks/{memberId}/budgets/{budgetId}`

Ce que le membre compte dépenser pour une personne et une occasion : `personId` (ou null), `personName`, `occasion`, `year`, `amount` (de 0 exclu à 100 000 euros), `updatedAt`. Seul le membre le lit et l'écrit.

« Mon budget » (PRD, récit 57, interrupteur `giftBudget`) : le budget d'une occasion entière, à l'identifiant `total_{occasion}_{year}`, porte `total: true`, `personId` et `personName` à null, une occasion et une année. Seul un adulte l'écrit ; comme tout le carnet, personne d'autre ne le lit, l'admin principal non plus. La jauge additionne, pour l'occasion montrée, le prix de mes réservations et le montant de mes parts (quel que soit leur état), et le prix des idées privées marquées achetées, emballées ou offertes : c'est ainsi qu'on note un achat fait hors de l'appli (« Ajouter un achat fait ailleurs »), sans réservation et sans rien révéler. Au-delà du montant, elle passe en orange, sans alerte.

### `events/{eventId}/bring/{itemId}` (« Qui apporte quoi », PRD, récit 4 bis)

Une chose à apporter à l'événement. Visible dans l'événement une fois le module `bring` allumé.

| Champ | Type | Description |
|---|---|---|
| `label` | texte (1 à 60 caractères) | Ce qu'il faut apporter. Ne change plus : une ligne fausse se retire |
| `authorId` | `memberId` | Qui a ajouté la ligne |
| `takerId`, `takerName` | `memberId` et texte, ou null | Qui s'en charge, et son prénom à ce moment-là ; null tant que la ligne est libre |
| `recipeId` | texte (1 à 64), facultatif | Une recette du carnet jointe à l'ajout (« Joindre une recette », module `recipes`). Absent sans recette ; ne change plus ensuite |
| `many` | booléen, facultatif | « Plusieurs personnes peuvent en apporter » (récit 155). Fixé à l'ajout, ne change plus. Absent : une seule personne |
| `takerIds` | liste de `memberId` (30 au plus), avec `many` | Ceux qui l'apportent ; `takerId` et `takerName` restent null. Comptée prise dès le premier |
| `createdAt`, `updatedAt` | horodatage serveur | |

Droits : tous les membres avec l'appli (enfants compris) lisent, ajoutent une ligne (libre ou prise par eux) et prennent une ligne libre, pour eux ou pour un enfant dont ils répondent (« Pour qui ? », récit 155 : `takerName` est alors le prénom de l'enfant). Une ligne prise se libère seulement par celui qui l'a prise, ou l'adulte qui répond pour lui (19/12 : « seul un membre ayant sélectionné un article peut le libérer »). Sur une ligne « plusieurs possibles », chacun s'ajoute ou se retire (lui ou son enfant), un à la fois, et personne d'autre ne retire un preneur. La ligne se retire par son auteur ou ceux qui gèrent l'événement (« Modifier »), seulement tant que personne ne l'a prise. Répondre « Je viens » avant de prendre est une règle de l'écran, pas des règles Firestore.

Serveur : le rappel de la veille (`dayBeforeReminder`) ajoute « Tu apportes : … » quand le module est allumé (chacun des preneurs d'une ligne « plusieurs possibles » aussi), et prévient aussi celui qui a pris une ligne sans avoir répondu « Je viens » (pas s'il a dit non). La liste part avec l'événement ; ce qu'un membre retiré avait pris redevient libre, et il quitte les preneurs des lignes « plusieurs possibles » (`releaseBringOf`, index `bring.takerId` et `bring.takerIds` en groupe de collections).

### `events/{eventId}/bringOut/{memberId}` (« Non concerné », 19/12)

Un membre a répondu « Non concerné » à la liste « À apporter » de l'événement. La liste quitte son « Ma journée » (Accueil) et le rappel de J-2 ne le prévient pas ; pour les autres, la liste ne change pas (même compteur « 3 sur 7 pris ») et on lit « Non concernés : … » sous les lignes (jamais quelqu'un qui apporte quand même quelque chose).

| Champ | Type | Description |
|---|---|---|
| `saidBy` | `memberId` | Qui l'a dit (le membre, ou l'adulte qui répond pour lui) |
| `updatedAt` | horodatage serveur | |

Droits : lu par tous les membres ; écrit et retiré (« Annuler ») par le membre ou l'adulte qui répond pour lui. Part avec l'événement.

Accueil : tant que je viens (« Je viens » ou « Peut-être »), qu'il reste une ligne libre, que je n'apporte rien (ni un enfant sans l'appli dont je réponds) et que je n'ai pas dit « Non concerné », la ligne « 🧺 À apporter : … » est dans les choses à répondre de « Ma journée ».

### `bringLists/{eventId}` (« À apporter » dans la gazette, récit 155)

Écrit par les fonctions seulement (`functions/src/bringLists.ts`), lu par les membres de la famille. Un document par événement qui a au moins une ligne : la carte « À apporter » de la gazette naît avec la première ligne. Une autre famille a les siens sous `families/{fid}/bringLists/`.

| Champ | Type | Description |
|---|---|---|
| `date` | texte `AAAA-MM-JJ` | Le jour de l'événement, suivi quand il change. L'appli lit les listes dont la date est aujourd'hui ou plus tard : la carte quitte la gazette le lendemain |
| `lines`, `taken` | nombres | Lignes de la liste, et lignes prises |
| `firstAt` | horodatage | Quand la première ligne a été ajoutée : la place de la carte dans la gazette, qui ne remonte pas d'elle-même |
| `announced` | booléen | La notification unique de la liste est partie (10 minutes après la première ligne) |
| `pending`, `hasPending` | liste de `{ kind, label, memberId }` (50 au plus), booléen | Ce que les invités ont fait depuis le dernier résumé de l'organisateur (pris, plus moi, rajouté) |
| `summaryAt` | horodatage | Le dernier résumé de l'organisateur : un par heure au plus |
| `j2Done`, `resurfacedAt` | booléen, horodatage | Le rappel de J-2 est fait ; s'il restait des choses libres, la carte remonte une fois à `resurfacedAt` |
| `updatedAt` | horodatage serveur | |

Notifications (`sendBringNotices`, dans `arrivalReminder` tous les quarts d'heure, sans nouvelle tâche planifiée), jamais pour ce qu'on a fait soi-même :
- une seule à la création, 10 minutes après la première ligne (les lignes ajoutées entre-temps comptées), à ceux qui ont répondu « Je viens » ou « Peut-être » et ont l'appli, sauf ceux qui ont écrit les lignes : « Raclette du 26 déc. : qui apporte quoi ? » ; la nuit attend 8 h (`deliver`) ;
- à l'organisateur, un résumé au plus par heure : « 3 sur 7 pris », qui apporte quoi, ce qui a été rajouté, les « Plus moi » ;
- à J-2 dès 9 h, s'il reste des choses libres : la carte remonte une fois (`resurfacedAt`) et ceux qui ont dit « Je viens » sans rien prendre (organisateur exclu) reçoivent « il reste n choses à apporter » (canal Rappels).

Serveur : `onBringWritten` (`events/{eventId}/bring/{itemId}`) réécrit le document à chaque ligne ajoutée, prise, libérée ou retirée, et le supprime avec la dernière ligne ; `onEventUpdated` reporte une nouvelle date ; la suppression de l'événement le supprime.

### `events/{eventId}/comments/{commentId}` (commentaires, PRD, récit 28)

Un commentaire sous un événement. Visible dans l'événement une fois le module `comments` allumé.

| Champ | Type | Description |
|---|---|---|
| `text` | texte (1 à 500 caractères) | Le commentaire |
| `authorId`, `authorName` | `memberId` et texte | Qui l'a écrit, et son prénom à ce moment-là (le commentaire reste signé après son départ) |
| `createdAt` | horodatage serveur | |
| `expireAt` | horodatage | 365 jours après l'écriture, posé par le téléphone (les règles acceptent 360 à 370 jours). Firestore efface le commentaire à cette date (TTL, groupe de collections `comments`) |
| `editedAt` | horodatage serveur, absent tant que le texte n'a pas changé | Affiche « modifié » |
| `mentionIds` | liste de `memberId`, facultative, 20 au plus, sans doublon | Les membres nommés « @Prénom » dans le texte (l'admin, 19/11). Chacun reçoit une fois, directement, « X t'a nommé dans un commentaire » (pas pour les recettes) |

Droits : tous les membres lisent et écrivent les leurs. Seul l'auteur change le texte et les membres nommés (et rien d'autre). L'auteur, l'admin principal et un chef du foyer de l'auteur retirent un commentaire. L'appli montre les 30 plus récents, puis 30 de plus à chaque « Voir les commentaires plus anciens ».

### `events/{eventId}/commentMutes/{memberId}`

« Ne plus être prévenu des commentaires » de cet événement : un seul champ `mutedAt` (horodatage serveur). Seul ce membre le lit, le crée et le retire.

Serveur (`firebase/functions/src/comments.ts`) : un nouveau commentaire prévient l'auteur de l'événement, ceux qui ont déjà commenté et ceux qui ont répondu « Je viens » ou « Peut-être » (les parents pour un enfant sans appli), jamais celui qui écrit ni ceux qui ont coupé, sur le canal `comments`. Tant que le module est éteint, seul l'admin principal est prévenu. Les commentaires et les « ne plus être prévenu » partent avec l'événement. Pour un membre retiré, ses « ne plus être prévenu » partent, ses commentaires restent jusqu'à leur expiration.

## Bonnes nouvelles (PRD, récit 32)

Une Bonne nouvelle a un texte court, une à trois photos et peut nommer des membres. Toute la famille la voit (quand les cercles de la rév. 124 arriveront, la vérification d'audience ira dans la règle de lecture et dans le dossier Storage).

### `goodNews/{postId}`

| Champ | Type | Description |
|---|---|---|
| `text` | texte, 1 à 500 caractères | Obligatoire, pas seulement des espaces |
| `photoIds` | liste de 1 à 3 identifiants (`[A-Za-z0-9_]`, 40 au plus) | Le nom des photos dans Storage, dans l'ordre d'affichage |
| `authorId`, `authorName` | `memberId`, texte | Qui a publié, et son prénom à ce moment-là (l'auteur peut quitter la famille) |
| `forMemberId` | `memberId` | De qui c'est la nouvelle : l'auteur, ou pour un adulte un enfant de son foyer |
| `householdId` | `householdId` | Le foyer de `forMemberId`, pour la modération des chefs de famille |
| `mentionIds` | liste de `memberId` (20 au plus) | Les membres nommés |
| `reactions` | table `memberId` → `heart` \| `clap` \| `party` \| `laugh` \| `wow` \| `thumbsUp` | Une réaction par membre (❤️ 👏 🎉 😂 😮 👍), rangée par nom |
| `hiddenByIds` | liste de `memberId` (21 au plus) | Les membres concernés qui ont choisi « Masquer pour moi » (PRD rév. 158) : ils ne la voient plus dans le fil ni sur l'Accueil, les autres si |
| `createdAt`, `updatedAt` | horodatage serveur | `updatedAt` change quand l'auteur modifie, pas pour une réaction |
| `forChallenge` | `AAAA-MM`, facultatif | Compte pour le défi lancé par un foyer ce mois-là (récit 35 bis). Fixé à la publication, l'auteur ne le change pas en modifiant |
| `littleOnes` | `true`, facultatif | « Les petits » (récit 43, module `littleOnes`) : le dessin ou la réussite d'un jeune enfant, publié pour lui par un adulte responsable. Seulement quand `forMemberId` n'est pas l'auteur, jamais écrit à `false`, fixé à la publication. Le fil des Bonnes nouvelles a un filtre « Les petits » |
| `commentCount` | entier, facultatif | Le nombre de commentaires (récit 67), tenu par le serveur seul : l'appli ne l'écrit jamais, une création qui le porte est refusée |

Le fil se lit par `orderBy('createdAt', 'desc')` et pages de 20 ; la carte d'accueil prend les 3 dernières des 14 derniers jours (même requête, filtrée par l'appli).

Photos dans Storage : `goodNews/{authorId}/{postId}/{photoId}.jpg` (1600 px au plus, environ 300 Ko, 512 Ko au plus) et `{photoId}-thumb.jpg` (400 px, environ 30 Ko, 64 Ko au plus). L'appli envoie les photos avant d'écrire le document.

Droits :

- **Lire** : tous les membres, photos comprises.
- **Publier** : un membre avec l'appli, pour lui (un enfant aussi, sans validation, carte AVIS-12) ; un adulte, pour un enfant de son foyer. Le document naît sans réaction.
- **Réagir** : chacun pose, change ou retire sa propre réaction, rien d'autre.
- **Masquer pour moi** : le membre concerné (`forMemberId`) ou un membre nommé, ado compris, ajoute ou retire son propre identifiant dans `hiddenByIds`, rien d'autre. Le document naît sans personne qui le masque.
- **Modifier** : l'auteur seul, pour le texte, les photos et les membres nommés.
- **Retirer** : l'auteur, les adultes responsables de l'auteur ou de l'enfant concerné (carte AVIS-12), un chef de famille de `householdId` et l'admin principal.
- **Photos** : chacun envoie seulement dans son dossier, un JPEG de la bonne taille, jamais en remplacement d'une photo existante. L'auteur peut les supprimer ; pour un retrait par quelqu'un d'autre, c'est la Cloud Function qui efface les photos.
- Limite connue : comme pour les coups de main, les identifiants de `mentionIds` ne sont pas vérifiés un par un ; l'appli ne propose que des membres.

Cloud Functions (`functions/src/goodNews.ts`) :

| Fonction | Déclencheur | Rôle |
|---|---|---|
| `onGoodNewsCreated` | création | Prévient toute la famille qui a l'appli, sauf l'auteur et ceux qui ont coupé `goodNews`. Quand un enfant publie, ses adultes responsables reçoivent « Camille a publié une Bonne nouvelle », même s'ils ont coupé les autres (carte AVIS-12). Canal `goodNews`, donnée `goodNewsId`. |
| `onGoodNewsUpdated` | modification | Efface dans Storage les photos que l'auteur a retirées. À la première nouvelle réaction, note dans `goodNewsDigests/{postId}` l'envoi groupé prévu une heure plus tard. |
| `sendReactionDigests`, appelée par `arrivalReminder` | toutes les 15 min | Envoie à l'auteur les avis groupés arrivés à échéance : « Inès et 3 autres ont réagi à ta Bonne nouvelle » (PRD rév. 174). Chaque personne n'est nommée qu'une fois. Canal `comments`, hors résumé du jour. |
| `onGoodNewsDeleted` | suppression | Efface toutes les photos, quel que soit l'auteur du retrait, et l'avis groupé en attente. |
| `reportOrphanGoodNewsPhotos`, appelée par `arrivalReminder` | toutes les 30 minutes, agit le dimanche entre 4 h 00 et 4 h 29 | Liste dans les journaux les photos de `goodNews/` reliées à aucune bonne nouvelle (envoi annulé, vignette échouée), plus de 24 h après leur envoi, avec leur taille. Lecture seule : rien n'est supprimé avant le 21/11. Pas de tâche planifiée à part : Cloud Scheduler n'en offre que 3 gratuites. |

### `goodNews/{postId}/comments/{commentId}` (récit 67)

| Champ | Type | Description |
|---|---|---|
| `text` | texte, 1 à 500 caractères | Texte seul |
| `authorId`, `authorName` | `memberId`, texte | Qui a écrit, et son prénom à ce moment-là |
| `createdAt` | horodatage serveur | |
| `editedAt` | horodatage serveur, facultatif | Posé quand l'auteur change le texte |
| `mentionIds` | liste de `memberId`, facultative, 20 au plus, sans doublon | Les membres nommés « @Prénom » dans le texte (l'admin, 19/11). Chacun reçoit une fois, directement, « X t'a nommé dans un commentaire » (pas pour les recettes) |

Pas de date d'expiration : les commentaires restent tant que la nouvelle existe et partent avec elle (`onGoodNewsDeleted`). Tous les membres les lisent et écrivent les leurs, un enfant avec l'appli aussi, sans validation (PRODUIT-102). L'auteur change le texte ; l'auteur, l'auteur de la nouvelle, un adulte responsable de l'auteur, un chef de famille du foyer de la nouvelle et l'admin principal le retirent. `goodNews/{postId}/commentMutes/{memberId}` (`mutedAt`) : « Ne plus être prévenu », écrit et lu par ce membre seul.

Cloud Functions (`functions/src/goodNewsComments.ts`) : `onGoodNewsCommentWritten` ajoute 1 à `commentCount` et prévient l'auteur de la nouvelle, la personne concernée et ceux qui ont déjà commenté, jamais celui qui écrit, ni ceux qui ont choisi « Ne plus être prévenu » ou masqué la nouvelle (canal `comments`, donnée `goodNewsId`). Tant que le module `newsFeed` est éteint, seul l'admin principal est prévenu. `onGoodNewsCommentRemoved` retire 1, sans descendre sous 0 ni recréer une nouvelle retirée.

`goodNewsDigests/{postId}` (fonctions seules, aucune règle ne l'ouvre à l'appli) : `authorId`, `dueAt` (horodatage, absent quand rien n'attend) et `notifiedIds` (ceux déjà nommés).

Le seul endroit où se décide l'audience est `goodNewsAudience` : c'est là que se branchera la fonction des cercles.

## Coups de main (PRD, récits 13 à 18)

Spec : « Spec Familia : coups de main » (tenue par [PRODUIT]), avec les cartes PRODUIT-8, PRODUIT-22 et PRODUIT-23.

### `helpRequests/{requestId}`

| Champ | Type | Description |
|---|---|---|
| `kind` | `childcare` \| `ride` \| `other` | Garde, trajet, autre |
| `title` | texte, 1 à 80 caractères | Obligatoire |
| `date` | texte `AAAA-MM-JJ` | Obligatoire, pas dans le passé à la création ni quand on la change |
| `startTime`, `endTime` | texte `HH:mm` ou null | Facultatives ; la fin après le début |
| `place` | texte (120 au plus) ou null | Lieu facultatif |
| `placeKind`, `placeHouseholdId` | comme un événement, facultatifs | « Où » comme les événements (récit 74, l'admin 20/11) : absent pour « Autre » (les demandes d'avant), `address` pour une adresse, `household` pour « Chez un foyer » avec son foyer. `place` garde le texte affiché (le nom du foyer) |
| `note` | texte (1 000 au plus) ou null | Note facultative |
| `mentionIds` | liste de `memberId`, facultative, 20 au plus, tous dans `notifyIds` | Les personnes prévenues nommées « @Prénom » dans la note (l'admin, 19/11). Chacune nouvellement nommée reçoit « X t'a nommé dans « Titre » », directement |
| `photo` | texte ou absent/null | Facultatif (l'admin 16/11 : un QR code, ce qu'il faut récupérer) : la base `helpRequests/{requestId}/{memberId}/{photoId}` de deux fichiers Storage, `.jpg` (500 Ko au plus) et `-thumb.jpg`, envoyés avant la demande dans le dossier de qui écrit. Seuls ceux de `viewerIds` les lisent (pas même l'admin principal, limite de deux lectures de Storage). Le serveur les efface avec la demande |
| `authorId`, `authorName` | `memberId`, texte | Le demandeur et son prénom au moment de la demande, jamais modifiés |
| `forMemberId` | `memberId` | Le membre aidé : le demandeur, ou un de ses enfants pour un adulte |
| `notifyIds` | liste de `memberId`, 1 à 30 | Les personnes prévenues, jamais le demandeur. Pour un enfant, ses adultes responsables y sont toujours (sauf s'il est lui-même le demandeur) |
| `viewerIds` | liste de `memberId` | Toujours `[authorId]` suivi de `notifyIds` : sert à la requête de l'onglet (`array-contains`) |
| `status` | `open` \| `taken` \| `cancelled` | Ouverte, prise, annulée. Une demande annulée le reste |
| `volunteerId`, `volunteerName` | `memberId` et texte, ou null | Le volontaire et son prénom |
| `volunteerNote` | texte (200 max), ou null, facultatif | Le mot du volontaire à l'auteur, posé avec « Je m'en occupe » ou plus tard par lui seul, effacé quand il se retire |
| `declinedBy` | `memberId` ou null | « Je ne peux pas » de la seule personne prévenue (carte PRODUIT-22). Remis à null quand le demandeur élargit |
| `thankedAt` | horodatage serveur ou null | Le « Merci » du demandeur, une seule fois |
| `createdAt`, `updatedAt` | horodatage serveur | `createdAt` jamais modifié, `updatedAt` à chaque écriture |

« Dupliquer » (carte PRODUIT-23) crée simplement une nouvelle demande avec les mêmes personnes prévenues : il n'y a pas de demande récurrente.

Droits :

- **Lire** : le demandeur et les personnes prévenues (`viewerIds`), donc aussi les adultes responsables de l'enfant aidé (carte PRODUIT-8). L'admin principal lit toutes les demandes, pour la sauvegarde et pour « modifier toutes » ; l'onglet ne lui montre pourtant que celles où il est dans `viewerIds`. Un chef de famille n'a pas de droit en plus.
- **Créer** : un membre avec l'appli, pour lui ; un adulte, aussi pour un de ses enfants ; l'admin principal, pour n'importe qui. La demande naît ouverte, sans volontaire.
- **« Je m'en occupe »** : un adulte prévenu, jamais le demandeur, sur une demande ouverte. Avec le réseau, l'appli l'écrit dans une transaction : de deux volontaires en même temps, seul le premier l'emporte, l'autre voit « déjà prise ». Sans réseau, ou s'il ne répond pas en 5 secondes, la même écriture attend sur le téléphone (« En attente du réseau ») et part une seule fois à son retour ; la règle (demande encore ouverte) la refuse alors si quelqu'un l'a prise entre-temps, et la demande montre ce volontaire.
- **Se retirer** : le volontaire seulement ; la demande redevient ouverte.
- **« Je ne peux pas »** : la seule personne prévenue, sur une demande ouverte.
- **Modifier, élargir, annuler, « Merci », supprimer** : l'admin principal, le demandeur, et un adulte responsable du demandeur ou de l'enfant aidé. Le volontaire reste parmi les personnes prévenues ; le « Merci » n'existe que pour une demande prise.
- Limite connue : les règles ne vérifient pas `notifyIds` identifiant par identifiant, ni que chaque membre existe, ni qu'il est adulte : il faudrait lire jusqu'à 30 documents, au-delà de la limite de 10. Elles vérifient seulement la taille, l'absence du demandeur et la présence des adultes responsables d'un enfant. L'appli ne propose que des adultes de la famille, et un enfant prévenu par erreur pourrait seulement lire la demande, pas la prendre.
- Les règles de mise à jour sont regroupées en une seule, dont chaque cas commence par des vérifications légères, pour rester loin de la limite de 1 000 expressions par écriture.

Écrans (onglet « Entraide », titre « Entraide », DESIGN-33) : la liste des demandes où l'on est dans `viewerIds` (à prendre, puis déjà prises), le formulaire (type, titre, date, heures, lieu, note, pour qui, qui prévenir avec « Tout le monde » et un raccourci par foyer, dernières personnes recochées) et le détail avec « Je m'en occupe », « Je ne peux pas », « Me retirer », « Dire merci », « Dupliquer », « Modifier » et « Annuler ». Une demande passée quitte la liste le lendemain, sauf pour qui peut encore dire merci (7 jours). Le badge de l'onglet compte les demandes ouvertes que l'on peut prendre.

Cloud Functions (`functions/src/helpRequests.ts`), qui ne préviennent que les personnes concernées (AVIS-7). Un toucher sur la notification ouvre la demande (`helpRequestId`).

| Fonction | Quand | Qui est prévenu |
|---|---|---|
| `onHelpRequestWrite` | Création | Les personnes prévenues |
| | « Je m'en occupe » | Le demandeur et les adultes responsables de l'enfant aidé, sauf le volontaire |
| | Retrait du volontaire | Le demandeur, les adultes responsables et les personnes prévenues |
| | « Je ne peux pas » | Le demandeur |
| | Élargissement | Les nouvelles personnes prévenues seulement |
| | Date, heure ou lieu changés sur une demande prise | Le volontaire |
| | Annulation | Le volontaire, s'il y en a un |
| | « Merci » | Le volontaire, même après la date |
| (ancienne `helpRequestStillOpen`) | Supprimée le 03/12/2026 | L'Entraide est retirée depuis le 30/11 : sa part de 18 h (souvenirs, récap du dimanche) est passée dans `dayBeforeReminder` |
| (ancienne `onMemberDeletedHelp`) | Supprimée le 03/12/2026 | Plus rien à faire depuis le retrait de l'Entraide |

Une demande passée ne prévient personne, sauf pour le « Merci ». La sauvegarde de l'admin principal inclut les demandes (`helpRequests`).

## Bons plans et bonnes adresses (PRD, récit 45)

Dans l'onglet Entraide, derrière l'interrupteur « Bons plans » (`config/app.features.goodDeals`).

### `goodDeals/{dealId}`

| Champ | Type | Description |
|---|---|---|
| `kind` | `deal` ou `address` | Un bon plan (éphémère) ou une bonne adresse (durable). Ne change jamais |
| `title` | texte | Le titre du bon plan ou le nom de l'adresse, de 1 à 80 caractères |
| `text` | texte | La phrase du bon plan, ou « pourquoi je la recommande », 500 caractères au plus (peut être vide) |
| `link` | texte ou `null` | Un lien `http(s)://`, 500 caractères au plus |
| `place` | texte ou `null` | Le lieu du bon plan, ou la ville de l'adresse, 80 caractères au plus |
| `phone` | texte ou `null` | Le téléphone d'une adresse (chiffres, espaces, `+ . ( ) -`). Toujours `null` sur un bon plan |
| `category` | texte ou `null` | Une adresse : `health`, `home`, `car`, `kids`, `outings` ou `other`. `null` sur un bon plan |
| `endsAt` | horodatage ou `null` | La fin d'un bon plan, après maintenant et dans 92 jours au plus. `null` sur une adresse |
| `photo` | texte ou `null` | Un bon plan : la base de sa photo dans Storage, `goodDeals/{dealId}/{memberId}/{photoId}` (`.jpg` et `-thumb.jpg`). `null` sur une adresse |
| `interestedIds` | liste de `memberId` | « Ça m'intéresse » sur un bon plan : chacun ajoute ou retire seulement son id, enfants compris |
| `recommendedIds` | liste de `memberId` | « Je recommande aussi » sur une adresse : chaque adulte sauf l'auteur ajoute ou retire seulement son id |
| `authorId`, `authorName` | texte | L'adulte qui l'a publiée et son prénom, qui ne changent jamais |
| `createdAt`, `updatedAt` | horodatage | Heure du serveur |

Droits : tous les membres lisent tout. Seuls les adultes publient. L'auteur et l'admin principal modifient et retirent. Un bon plan terminé peut encore être modifié, mais sa fin ne recule pas dans le passé.

Serveur (`firebase/functions/src/goodDeals.ts`), dans la tâche de 18 h des coups de main : le résumé des bons plans publiés dans les dernières 24 h et pas encore terminés (« Nouveau bon plan » ou « 2 nouveaux bons plans »), sur le canal Coups de main, via `deliver()`. Une adresse n'envoie rien. Tant que l'interrupteur est éteint, seul l'admin principal le reçoit. La même tâche supprime les bons plans terminés depuis plus de 30 jours, et `onGoodDealDeleted` supprime leur photo.

## On se prête (PRD, récit 51)

Dans l'onglet Entraide, derrière l'interrupteur « On se prête » (`config/app.features.lending`). Jamais d'argent ni de caution.

### `lendItems/{itemId}`

Ce que toute la famille lit. Le nom de celui qui a demandé ou qui a l'objet, et les dates, n'y sont pas : ils sont dans `lendLoans/{itemId}` (EXPERT-9, PRD rév. 268).

| Champ | Type | Description |
|---|---|---|
| `name` | texte | Le nom de l'objet, de 1 à 60 caractères |
| `note` | texte | Une note (« à rendre propre »), 300 caractères au plus (peut être vide) |
| `category` | texte | `kitchen`, `diy`, `baby`, `sport`, `travel` ou `other` |
| `photo` | texte ou `null` | La base de sa photo dans Storage, `lendItems/{itemId}/{memberId}/{photoId}` (`.jpg` et `-thumb.jpg`) |
| `ownerId`, `ownerName` | texte | L'adulte qui le prête et son prénom, qui ne changent jamais |
| `lent` | booléen | `true` dès qu'il est demandé ou prêté. Les autres voient « Prêté », sans nom ni date |
| `createdAt`, `updatedAt` | horodatage | Heure du serveur |

### `lendLoans/{itemId}`

La demande, puis le prêt, d'un objet. Il n'existe que tant que l'objet n'est pas libre. Seuls le propriétaire, l'emprunteur et l'admin principal (pour l'export, et pour « Voir comme ») le lisent. L'appli lit les siens avec une seule requête sur `parties`.

| Champ | Type | Description |
|---|---|---|
| `ownerId` | texte | Le propriétaire de l'objet |
| `parties` | liste de textes | `[ownerId, borrowerId]` |
| `status` | `asked` ou `lent` | Demandé, ou prêté |
| `borrowerId`, `borrowerName` | texte | Celui qui a demandé ou qui l'a, et son prénom |
| `from`, `until` | horodatage ou `null` | Les dates facultatives de la demande, dans l'année, le retour pas avant le début |
| `askedAt`, `lentAt` | horodatage ou `null` | Heure du serveur de la demande et du « D'accord » |
| `remindedAt` | horodatage ou `null` | Écrit par le serveur seul, au rappel |
| `updatedAt` | horodatage | Heure du serveur |

Droits : tous les membres lisent les objets, mais pas les prêts. Seuls les adultes ajoutent un objet, libre (`lent` à `false`). Le propriétaire et l'admin principal modifient l'objet lui-même (`lent` ne change pas) et le retirent. « Je voudrais l'emprunter » : un adulte qui n'est pas le propriétaire, sur un objet libre, en son nom. Le prêt est créé (`asked`) et `lent` passe à `true` dans le même lot d'écritures. « D'accord » : le propriétaire (`lent`). « Pas cette fois » (le propriétaire), une demande retirée (l'emprunteur), puis « Rendu » (l'un ou l'autre) : le prêt est supprimé et `lent` repasse à `false`, dans le même lot. Un enfant voit la liste et ne demande pas.

Serveur (`firebase/functions/src/lendItems.ts`) : `onLendLoanChanged` prévient directement le propriétaire d'une demande, puis celui qui a demandé de la réponse. Une demande retirée, « Rendu » et un prêt qui part avec son objet ne préviennent personne. `onLendItemChanged` reste vide, sous son ancien nom, pour que la publication n'ait pas de fonction à supprimer. Dans la tâche de 18 h des coups de main, un seul rappel doux part à l'emprunteur 3 jours après la date de retour (`remindedAt`). Le canal est Coups de main, et un tap ouvre l'objet (`lendItemId`). `onLendItemDeleted` supprime le prêt et la photo. Un membre retiré de la famille (`onMemberDeletedHelp`) : ses objets sont supprimés avec leurs prêts, et ceux qu'il avait demandés ou empruntés redeviennent libres.

Un objet écrit avant le 17/11 (avec `status` et `borrowerId`) se lit comme libre, et l'appli ne peut plus le modifier : il faut le retirer et le remettre. Le module est éteint, donc seul l'admin principal a pu en créer.

## À qui le tour ? (PRD, récit 58), supprimé le 20/11

La fonction n'existe plus : plus d'onglet dans Entraide, plus d'icône dans « Tout Familia », plus de ligne dans Administration > Modules, plus de lien de notification (`turnId`). Une clé `features.turns` restée dans `config/app` est ignorée. `onTurnChanged` est supprimée depuis le 03/12/2026 (« Publier Firebase » déploie avec `--force`, qui retire les fonctions sorties du code). Les règles refusent toute lecture et toute écriture sous `turns/`. Avec l'accord de l'admin (20/11), les données ont été effacées une seule fois, le 20/11 (marque `migrations/turnsErased`, `count` et `at`, restée dans la base). Le code de cet effacement est retiré depuis le 05/12/2026 (AUDIT-11), après vérification de la marque.

## Arbre généalogique (PRD, récit 40)

L'arbre se dessine à partir des membres, des proches sans compte (`kin`) et de leurs liens (`kinLinks`). Tout membre le lit. L'admin principal et chaque chef de famille le modifient en entier : proches, photos et liens de tous les foyers de leur famille (DEV-1, 17/12, remplace la limite au foyer du chef de la rév. 195). Un adulte qui n'est pas chef ne le modifie pas. Il est derrière le module « Arbre généalogique » (`genealogy`), à ne pas confondre avec l'arbre des feuilles du récit 35.

### `kin/{kinId}`

Un proche sans compte : un arrière-grand-parent, un défunt, ou un parent vivant qui n'est pas dans l'appli. Il ne reçoit rien et ne compte pas parmi les membres.

| Champ | Type | Description |
|---|---|---|
| `firstName` | texte | De 1 à 40 caractères |
| `lastName` | texte, facultatif | 40 caractères au plus |
| `living` | booléen | `true` pour un proche vivant |
| `born`, `died` | texte, facultatif | Une année `AAAA` ou un jour `AAAA-MM-JJ`. `died` seulement si `living` est `false` |
| `note` | texte, facultatif | Quelques mots, 500 caractères au plus |
| `householdId` | texte | Le foyer qui l'a ajouté : ses chefs le modifient |
| `updatedBy`, `updatedAt` | texte, horodatage | Qui l'a écrit en dernier, et l'heure du serveur |

### `kinLinks/{linkId}`

Un lien entre deux personnes de l'arbre, membres ou proches. Son identifiant est `{kind}_{aId}_{bId}`, donc un même lien n'existe jamais deux fois. Un lien ne se modifie pas : on le retire, puis on le refait.

| Champ | Type | Description |
|---|---|---|
| `kind` | texte | `parent` (`aId` est un parent de `bId`) ou `partner` (deux conjoints, dans l'ordre alphabétique) |
| `aId`, `bId` | texte | Deux personnes différentes, qui existent |
| `updatedBy`, `updatedAt` | texte, horodatage | Qui l'a écrit, et l'heure du serveur |

Un proche et son premier lien partent dans le même batch. Quand un proche est supprimé, `onKinDeleted` retire ses liens et sa photo. Quand un membre est retiré, `onMemberDeletedKin` retire ses liens et ses mots.

### `kinPhotos/{kinId}` (récit 79)

La photo d'un proche sans compte, faite comme une photo de profil (même format que `memberPhotos`).

| Champ | Type | Description |
|---|---|---|
| `jpeg` | bytes | Photo carrée de 512 px au plus, 150 Ko au maximum dans les règles |
| `updatedAt` | horodatage | Heure du serveur |

- **Qui la change :** ceux qui peuvent modifier le proche, donc l'admin principal et les chefs de son foyer. Elle part dans le même batch que la fiche du proche.
- **Qui la lit :** toute la famille. L'appli la mêle aux photos de profil (les identifiants ne se croisent pas) : le fruit de l'arbre, la fiche, l'affiche et les liens du profil la montrent, sinon l'initiale.
- **Quand le proche est retiré**, `onKinDeleted` retire aussi sa photo.

### `kinWords/{memberId}`

Les mots qu'un membre a choisis pour les personnes de l'arbre (« bonus-maman », « Mamie Jeanne »…), au lieu d'un mot imposé (avis [EXPERT] n° 14). Lui seul les lit et les écrit.

| Champ | Type | Description |
|---|---|---|
| `words` | table | Identifiant de la personne vers son mot, 60 au plus |
| `updatedAt` | horodatage | Heure du serveur |

## Capsule temporelle (PRD, récit 39)

### `capsules/{capsuleId}`

Un message pour plus tard : un texte et jusqu'à 3 photos, pour des membres choisis, scellé jusqu'à un jour donné.

| Champ | Type | Description |
|---|---|---|
| `text` | texte | Le message, de 1 à 4 000 caractères |
| `photoCount` | entier | De 0 à 3. Storage : `capsules/{authorId}/{capsuleId}/{n}.jpg` (512 Ko au plus) et `{n}-thumb.jpg` (64 Ko au plus), envoyées avant la capsule |
| `recipientIds` | liste de textes | Les destinataires, de 1 à 13, sans doublon |
| `openAt` | texte | Le jour d'ouverture, `AAAA-MM-JJ`, entre un mois et cinq ans après l'écriture |
| `openedFor` | liste de textes | Vide jusqu'à l'ouverture, puis la copie de `recipientIds`, écrite par le serveur seul |
| `openedAt` | horodatage | Ajouté par le serveur à l'ouverture |
| `authorId`, `authorName` | texte | L'auteur et son prénom |
| `createdAt` | horodatage | Heure du serveur |

Droits : jusqu'au jour dit, seul l'auteur lit la capsule. Les destinataires ne savent même pas qu'elle existe, et l'admin principal ne la lit pas non plus. Le jour venu (heure de Paris), à partir de 8 h, la tâche des 30 minutes (`openDueCapsules`, `functions/src/capsules.ts`) copie les destinataires dans `openedFor` et les prévient une fois (canal `capsules`), si le module « Capsules » est allumé. Ensuite, ils la lisent avec `openedFor array-contains <leur id>`, photos comprises. Une capsule ne se modifie jamais. Son auteur la supprime tant qu'elle est scellée (PRD rév. 187 : ouverte, elle devient un souvenir de ses destinataires), et `onCapsuleDeleted` efface alors ses photos. Si l'appli n'arrive pas à sceller la capsule après avoir envoyé des photos, elle les efface elle-même.

### `capsuleLeftovers/{memberId}`

Ce qu'un auteur retiré de la famille a laissé de scellé (PRD rév. 184). Écrit par le serveur (`onMemberDeletedCapsules`), seulement s'il reste au moins une capsule scellée.

| Champ | Type | Description |
|---|---|---|
| `memberName` | texte | Le prénom du membre retiré |
| `count` | entier | Ses capsules encore scellées. Il baisse à chaque ouverture, et la fiche disparaît à zéro |
| `deleteAsked` | booléen | `false`, puis `true` quand l'admin principal confirme |
| `updatedAt` | horodatage | Heure du serveur |

Droits : l'admin principal lit la fiche, jamais les capsules, et ne peut que passer `deleteAsked` à `true`. Le serveur (`onCapsuleLeftoversUpdated`) supprime alors les capsules encore scellées de ce membre, photos comprises, puis la fiche. Si le membre est revenu entre-temps, rien n'est supprimé. Sans cette demande, les capsules s'ouvrent à leur date comme prévu. Un destinataire retiré ne reçoit rien.

## Carnet de recettes (PRD, récit 38)

### `recipes/{recipeId}`

| Champ | Type | Description |
|---|---|---|
| `title` | texte | Le nom de la recette, de 1 à 80 caractères |
| `originMemberId` | `memberId` ou `null` | De qui vient la recette, quand c'est un membre de la famille |
| `origin` | texte | Sinon, qui l'a transmise, librement (« Mamie Jeanne »), 80 caractères au plus. Vide avec `originMemberId` |
| `servings` | entier ou `null` | Le nombre de parts, de 1 à 50 |
| `ingredients` | texte | Un ingrédient par ligne, de 1 à 3 000 caractères |
| `steps` | texte | Une étape par ligne, de 1 à 6 000 caractères |
| `tags` | liste de textes | 6 au plus (« dessert », « Noël ») |
| `story` | texte, facultatif | Sa petite histoire pour le livre de recettes (récit 47), 600 caractères au plus |
| `minutes` | entier, facultatif | Le temps qu'elle prend, de 1 à 1 440 minutes (liste v2, 30/11/2026), affiché « 45 min » ou « 1 h 30 » |
| `childInPhotos` | booléen, facultatif | Ancien champ « Un enfant est sur une des photos », retiré de l'appli le 17/11/2026 : plus écrit ni lu, les règles l'acceptent encore pour les anciennes recettes |
| `authorId`, `authorName` | texte | Le membre qui l'a écrite et son prénom, qui ne changent jamais |
| `createdAt`, `updatedAt` | horodatage | Heure du serveur |

Droits : tous les membres lisent toutes les recettes, et chacun écrit les siennes. L'auteur et l'admin principal les modifient et les retirent. Le module se montre avec l'interrupteur « Carnet de recettes ». Le partage envoie la recette en texte, sans photo. Depuis la fiche d'un membre, « Voir ses recettes » montre celles dont il est l'origine. Une étiquette est un texte de 1 à 24 caractères. Si le membre nommé dans `originMemberId` quitte la famille, la recette garde son id et reste modifiable.

### `members/{memberId}/settings/recipes` (liste v2)

Les « ♥ Favorites » du membre : `favoriteIds` (liste d'ids de recettes, 500 au plus) et `updatedAt` (heure du serveur). Seul le membre lit et écrit ce document. L'id d'une recette retirée peut y rester : l'appli l'ignore.

### `recipes/{recipeId}/photos/{authorId}_{slot}`

Les photos du plat, sur le modèle des photos d'un voyage (`authorId`, `authorName`, `slot`, `createdAt`), avec 3 places par personne (`slot` de 1 à 3). Les fichiers sont dans Storage, à `recipes/{recipeId}/{authorId}/{slot}.jpg` (512 Ko au plus) et `{slot}-thumb.jpg` (64 Ko au plus), envoyés avant la fiche.

Droits : tous les membres les voient. L'auteur de la recette et l'admin principal les ajoutent et les retirent. Quand la recette est supprimée, la fonction `onRecipeWritten` (partie `partRecipeDeleted`) efface ses photos et ses commentaires, les fiches comme les fichiers. Chaque partie est tentée même si une autre échoue.

### `recipes/{recipeId}/comments/{commentId}`

| Champ | Type | Description |
|---|---|---|
| `text` | texte | Le commentaire, de 1 à 500 caractères, jamais modifié |
| `authorId`, `authorName` | texte | Le membre qui l'a écrit et son prénom |
| `createdAt` | horodatage | Heure du serveur |
| `mentionIds` | liste de `memberId`, facultative, 20 au plus, sans doublon | Les membres nommés « @Prénom » dans le texte (l'admin, 19/11). Chacun reçoit une fois, directement, « X t'a nommé dans un commentaire » (pas pour les recettes) |

Droits : tous les membres lisent les commentaires et en écrivent en leur nom. Son auteur, l'auteur de la recette ou l'admin principal retire un commentaire.

## Voyages (V3, récits 11 à 15)

### `trips/{tripId}`

| Champ | Type | Description |
|---|---|---|
| `title` | texte | Le nom du voyage, de 1 à 80 caractères |
| `startDate`, `endDate` | texte | Le départ et le retour, `AAAA-MM-JJ`, le retour au plus tôt le jour du départ |
| `participantIds` | liste de textes | Les membres qui partent (1 à 13, sans doublon), dont toujours le créateur |
| `readerIds` | liste de textes | Les membres qui suivent le voyage (1 à 40). Ils comprennent toujours les participants |
| `creatorId`, `creatorName` | texte | Le créateur et son prénom à la création, qui ne changent jamais |
| `currency` | texte, facultatif | « Monnaie » (récit 105, règle 42) : code ISO à 3 lettres majuscules (`THB`). Absent : l'euro. Changé seulement par le créateur ou l'admin principal, sans toucher au reste. Le taux du jour n'est pas stocké : l'appli le lit chez ExchangeRate-API (open.er-api.com, base EUR, seul l'euro est demandé) et le garde sur le téléphone avec sa date |
| `kind` | texte, facultatif | « Type de voyage » (demande du 29/11) : `croisiere` ou `roadtrip`. Absent : un voyage classique. Choisi dans le formulaire du voyage, affiché dans la pastille de la couverture et de la liste (« Voyage programmé · Croisière ») |
| `shipName` | texte, facultatif | Le nom du navire d'une croisière (récit 125), de 1 à 60 caractères. Refusé si `kind` n'est pas `croisiere` : l'appli l'efface quand le type change |
| `createdAt`, `updatedAt` | horodatage | Heure du serveur |

Droits : seul un membre de `readerIds` lit le voyage, et l'admin principal (pour « Voir comme » : l'appli cherche les voyages que le membre vu suit ; ses étapes, lieux, mots, couvertures, photos, notes vocales et films aussi, côté Firestore seulement : Storage ne peut pas reconnaître l'admin sans lire un troisième document, donc les fichiers d'un voyage qu'il ne suit pas ne s'affichent pas en « Voir comme »). Documents, valise, liste « à emporter » et alertes restent privés. L'appli le cherche avec `readerIds array-contains <son id>`, car les règles refusent toute requête plus large. Par défaut, tous les membres proposés par `tripAudience()` sont cochés, et le créateur décoche qui ne doit pas le voir (récit 12). La liste est figée au moment où elle est enregistrée : un membre ajouté plus tard à la famille ne voit pas les anciens voyages, sauf si le créateur le coche. Seul un adulte crée un voyage (PRD rév. 131) : un enfant y participe quand un adulte l'ajoute, et il dit alors « bien arrivé » et remplit les étapes. Le créateur et l'admin principal le modifient et le suppriment. Le créateur peut ajouter comme participant n'importe quel membre de la famille, de tous les foyers, enfants compris, car plusieurs foyers partent souvent ensemble (PRD rév. 190). L'appli propose aussi « Ajouter toute la famille » et « Ajouter tout le foyer … ».

### `trips/{tripId}/steps/{stepId}`

| Champ | Type | Description |
|---|---|---|
| `type` | texte | `flight`, `train`, `bus` (récit 112), `car`, `boat` (récit 125), `lodging` ou `activity` |
| `place` | texte | Le lieu, de 1 à 120 caractères |
| `departDate`, `departTime` | texte | Le départ, `AAAA-MM-JJ`, et son heure `HH:MM` ou `null` |
| `arriveDate`, `arriveTime` | texte ou `null` | L'arrivée prévue, au plus tôt le jour du départ |
| `note` | texte ou `null` | 1 000 caractères au plus |
| `remindAt` | horodatage ou `null` | L'arrivée prévue plus 3 heures, calculée sur le téléphone avec son fuseau horaire. `null` sans heure d'arrivée |
| `arrivedAt`, `arrivedBy`, `arrivedByName` | horodatage, textes ou `null` | « Bien arrivé » : l'heure du serveur, le membre et son prénom |
| `updatedAt` | horodatage | Heure du serveur |

Droits : les lecteurs du voyage lisent ses étapes. Chaque participant les ajoute, les modifie et les supprime, et l'admin principal peut en supprimer une. « Bien arrivé » est signé du membre qui le touche, à l'heure du serveur, et efface `remindAt`. Un participant peut l'annuler. Aucune position n'est enregistrée : les règles refusent tout champ en plus.

**Rappel du départ** (récit 112, AUDIT-31 ; `firebase/functions/src/departures.ts`) : un vol, un train, un bus ou un bateau est rappelé aux participants qui ont l'appli, la veille dès 19 h et le jour même 3 h avant (à la demi-heure d'avant, jamais avant 6 h, 7 h sans heure de départ ; rien le matin si le départ est avant 9 h), à l'heure du lieu de départ. « Demain, retour : vol AF 1235 à 18 h 05 » : le numéro est lu dans `note`, « retour » vient du dernier jour du voyage ou de la ville du premier départ. Canal `trips`, réglage « Voyages » respecté, jamais retenu la nuit ni par le plafond de 3 par heure. `data` porte `tripId` et `stepId` : l'appli ouvre le trajet par-dessus le voyage. Une seule fois par étape et par rappel (`remindersSent/depart_{eve|morning}_{tripId}_{stepId}`).

### `trips/{tripId}/items/{itemId}`

La liste « À prévoir » du voyage (récit 13) : ce qu'il faut apporter ou réserver, et qui s'en occupe.

| Champ | Type | Description |
|---|---|---|
| `label` | texte, 1 à 80 caractères | « Crème solaire », « Réserver la voiture » |
| `assigneeId` | `memberId` ou null | Un participant qui s'en occupe, ou personne |
| `assigneeName` | texte ou null | Son prénom, gardé pour que la ligne reste lisible s'il quitte le voyage. Null avec `assigneeId` |
| `done` | booléen | Coché quand c'est fait |
| `updatedAt` | horodatage serveur | |
| `photoId` | texte ou null, facultatif | La photo de la réponse, jamais pour « Passer ». Storage : `weeklyQuestions/{weekId}/{memberId}/{photoId}.jpg` (512 Ko au plus) et `{photoId}-thumb.jpg` (64 Ko au plus), envoyées par le membre avant la réponse. Tous les membres lisent les photos. |

Droits : les lecteurs du voyage lisent la liste. Les participants, enfants compris, ajoutent, cochent, modifient et retirent les lignes. L'admin principal peut retirer une ligne. La personne en charge est forcément un participant. La suppression du voyage supprime sa liste sur le serveur. Tests : `firebase/tests/trips.test.mjs`.


### `trips/{tripId}/words/{stepId}` (récit 88, « Le mot de l'étape »)

Un mot court par étape, au plus (l'identifiant est celui de l'étape), avec jusqu'à 4 photos de l'album du voyage.

| Champ | Type | Description |
|---|---|---|
| `text` | texte, 1 à 280 caractères | Le mot |
| `photoIds` | liste de 4 textes au plus, sans doublon | Les photos de l'album (`{auteur}_{place}`), dans l'ordre choisi. Une photo retirée de l'album disparaît du mot à l'affichage |
| `authorId`, `authorName` | `memberId`, texte | Le participant qui l'a écrit, son prénom gardé |
| `hearts` | table `memberId` → `true` | Les cœurs. Chaque lecteur met ou retire le sien, rien d'autre |
| `createdAt`, `updatedAt` | horodatages serveur | |

Droits : les lecteurs du voyage le lisent. Un participant l'écrit, pour une étape qui existe ; seul son auteur change le texte et les photos ou le retire (l'admin principal aussi, pour le retirer). Le mot part avec son étape et avec son voyage (`onStepDeletedWord`, `onTripWritten`).

#### `trips/{tripId}/words/{stepId}/comments/{commentId}`

Les commentaires du mot, de la même forme que ceux d'un événement (`text` de 1 à 500 caractères, `authorId`, `authorName`, `createdAt`, `mentionIds` facultatif, `editedAt`), sans date d'expiration : ils partent avec le mot. Chaque lecteur du voyage commente et change ou retire le sien ; l'auteur du mot et l'admin principal retirent aussi. `commentMutes/{memberId}` : « Ne plus être prévenu », comme pour un événement.

### `trips/{tripId}/bags/{memberId}` (récit 62, « Ma valise », module `packingList`)

La valise d'un participant pour ce voyage : une liste à cocher privée. Seuls le membre et ceux qui s'occupent de lui (la valise d'un enfant : ses adultes responsables et le chef de famille de son foyer, `caresFor`) la lisent et l'écrivent, et seulement pour un participant du voyage. L'admin principal ne la lit que s'il est chef de famille du foyer de l'enfant ; « Voir comme » ne la lit pas. Supprimée avec le voyage, quand le membre est retiré du voyage (fonction `onTripParticipantsChanged`), et avec le membre quand il est retiré de la famille.

| Champ | Type | Description |
|---|---|---|
| `items` | liste (80 au plus) de `{ label, done }` | Les règles bornent la liste à 80. L'appli garantit le reste : `label` de 1 à 60 caractères, `done` booléen, et elle ignore à la lecture une ligne mal formée. Toute la liste est réécrite à chaque changement |
| `updatedAt` | horodatage serveur | |
| `updatedBy` | `memberId` | Qui l'a changée en dernier : le membre ou l'un de ses adultes |

Une valise jamais ouverte n'existe pas : l'appli montre la liste de départ du membre (`members/{memberId}/settings/packing`), sinon la liste par défaut, et le premier changement l'écrit. Pour un enfant, c'est toujours la liste par défaut.

### `members/{memberId}/settings/packing` (récit 62)

La liste de départ de « Ma valise », modifiable par le membre seul (« Garder comme ma liste de départ »). Lue et écrite par lui seul.

| Champ | Type | Description |
|---|---|---|
| `labels` | liste de textes (80 au plus) | Les objets, sans case cochée. Les règles bornent la liste, l'appli garantit les 60 caractères par objet |
| `updatedAt` | horodatage serveur | |

`members/{memberId}/settings/notifications.packingReminder` (booléen, facultatif) : `false` coupe le rappel de la veille du départ quand il reste des objets non cochés.
### `trips/{tripId}/alerts/{memberId}` (récit 105, « Prévenir ma famille », **retiré le 01/12/2026**)

La fonction « Prévenir ma famille » a été retirée à la demande de l'admin. Les règles n'acceptent plus aucune écriture dans `alerts` et plus aucune fonction ne prévient les suiveurs. Les anciens documents (`authorId`, `authorName`, `createdAt`) ne sont pas effacés à part : personne ne les lit, et ils partent encore avec le voyage ou avec le membre retiré.

Les numéros d'urgence de l'écran « Sécurité » sont une table fixe dans l'appli (`feature/trips/safety/EmergencyNumbers.kt`), jamais pour la France. Le pays d'une étape est lu par le géocodeur du téléphone à partir de son point : rien de nouveau n'est stocké.

### `trips/{tripId}/documents/{docId}` (récit 105, « Documents », règle 41)

| Champ | Type | Rôle |
|---|---|---|
| `ownerId`, `ownerName` | texte | Le participant qui l'a ajouté et son prénom au moment de l'ajout |
| `title` | texte, 1 à 80 caractères | Le nom donné au document, proposé d'après le nom du fichier |
| `kind` | `ticket`, `booking` ou `paper` | Billet, réservation ou papier (passeport, visa…) |
| `file` | texte | `{docId}.pdf`, `{docId}.jpg` ou `{docId}.png`, selon `contentType` |
| `contentType` | `application/pdf`, `image/jpeg` ou `image/png` | |
| `size` | entier, 1 octet à 5 Mo | |
| `sharedWith` | liste d'identifiants, 1 à 40, sans doublon | Qui le lit (DESIGN-105) : toujours le propriétaire, seul s'il est privé (par défaut), plus les participants qu'il choisit. Que des participants |
| `createdAt` | horodatage serveur | La liste va du plus récent au plus ancien (triée sur le téléphone) |

Fichier dans Storage : `trips/{tripId}/documents/{ownerId}/{file}`, 5 Mo au plus, envoyé avant le document qui le nomme et jamais remplacé. Privé par défaut (DESIGN-105, décision de l'admin du 24/11) : un document n'est lu que par ceux de `sharedWith`, et seulement tant qu'ils partent ; jamais par ceux qui suivent le voyage, un passeport peut en être un. L'appli ne demande que les documents partagés avec le lecteur (`array-contains`), seule demande que les règles acceptent. Storage lit le fichier pour ceux de `sharedWith` du document qui le nomme, si ce document est bien celui du propriétaire du dossier (`ownerId`) : une seule lecture en plus de `memberEmails`, limite de deux lectures. Un voyageur retiré du voyage est retiré des `sharedWith` des documents des autres (`unshareDocuments`, dans `onTripParticipantsChanged`) ; ses propres documents restent les siens. Seul le propriétaire change `sharedWith` (« Partager… »), rien d'autre n'est modifié. Les documents d'avant ont reçu une fois `sharedWith` = les participants du voyage (le 24/11, marque `migrations/documentsShared` ; code retiré le 05/12/2026, AUDIT-11). Le propriétaire, le créateur du voyage ou l'admin principal supprime le document ; Storage ne laisse supprimer le fichier qu'au propriétaire et au créateur (limite de deux lectures) ; `onTripDocumentDeleted` efface de toute façon le fichier d'un document retiré, par l'admin ou par une suppression interrompue. Le téléphone ouvre un document dans le dossier de cache `documents/`, vidé à chaque visite de l'écran. Absent de « Voir comme ». La suppression du voyage efface les documents et le dossier. La suppression d'un membre efface ses documents (et donc leurs fichiers) et son alerte de chaque voyage. Tests : `firebase/tests/trips.test.mjs`, `firebase/tests/storage.test.mjs` et `firebase/functions/test/trips.test.ts`.

### `trips/{tripId}/traces/{day}_{memberId}` (récit 151, « Tracer ma journée »)

Un document par personne et par jour du voyage, jamais un par minute : `memberId`, `day` (AAAA-MM-JJ), `points` (un seul texte « lat,lng,minute;… », 5 décimales, la minute du jour ; 60 000 signes au plus), `km`, `startMinute` (la minute du début, « Depuis 9 h 12 »), `updatedAt`. Les points sont gardés sur le téléphone (`filesDir/traces/`) et envoyés par lots de 10, toute la journée chaque fois, puis à l'arrêt. Privé : seul son auteur le lit, l'écrit et le supprime (pour de bon), même l'admin principal ne le lit pas ; seuls ceux qui partent en écrivent, l'appli ne le propose qu'aux adultes. Le partage en fait une copie, ci-dessous. Tests : `firebase/tests/tripTraces.test.mjs`.

### `trips/{tripId}/sharedTraces/{day}_{memberId}` (récit 151, « Partager mon tracé », écran F)

La copie partagée d'un tracé, sans l'heure de chaque point : `memberId`, `name` (prénom), `day`, `line` (« lat,lng;… », 800 points au plus pris à intervalles réguliers, 30 000 signes au plus), `km`, `fromMinute` et `toMinute` (début et fin), `stops` (30 étapes au plus : `name`, `lat`, `lng`, sans heure), `sharedAt`. Lue par ceux qui suivent le voyage (`readsTripOf` : jamais les invités d'une autre famille), écrite par son auteur seul s'il part, retirée par lui (« Retirer le partage ») ou par l'admin principal. « Supprimer mon tracé » retire la copie puis le tracé. La suppression d'un membre (`deleteMemberData`) efface ses tracés et ses copies. Montrée en dernière image de la story du jour (écran G), dans la carte « Aujourd'hui » de la page du voyage et, le lendemain du retour, dans « Le trajet complet » au-dessus du film de fin (lot 3). Aucun autre champ n'est accepté (`onlyKeys`).

### `trips/{tripId}/places/{placeId}` (récit 103, hébergements, restaurants et spots d'une destination)

| Champ | Type | Rôle |
|---|---|---|
| `stepId` | texte | La destination (une étape du voyage) sous laquelle le lieu est programmé ; ne change jamais |
| `kind` | texte | `lodging` (hébergement), `restaurant` ou `spot` |
| `name` | texte | 1 à 120 caractères |
| `address` | texte ou null | L'adresse trouvée par une recherche, 200 caractères au plus |
| `lat`, `lng` | nombres ou null | Le point du lieu, tous deux ou aucun |
| `arriveTime` | texte ou null | Heure d'arrivée « HH:mm », facultative (règle 21) |
| `note` | texte ou null | Notes sur plusieurs lignes, 600 caractères au plus |
| `cost` | nombre ou null | Coût pour le groupe, dans la monnaie du voyage, de 0 à 1 000 000 (budget, règle 40) |
| `day` | texte, absent | Récit 122 : le jour d'un restaurant ou d'un spot dans le séjour, « yyyy-MM-dd » ; absent = « À caser ». Jamais pour un hébergement |
| `checkIn`, `checkOut` | texte, absents | Récit 122 : les nuits d'un hébergement, de `checkIn` au matin de `checkOut` (après `checkIn`) ; absents = tout le séjour. Seulement pour un hébergement |
| `updatedAt` | horodatage | Heure du serveur |

Récit 122 : ces trois champs sont facultatifs, écrits seulement quand ils ont une valeur, pour qu'une version de l'appli qui ne les connaît pas écrive encore. Un jour hors du séjour (séjour raccourci) se lit « À caser », sans réécriture ; des nuits hors du séjour se lisent « tout le séjour ».

Droits : ceux qui suivent le voyage (`readerIds`) lisent, les participants ajoutent, modifient et suppriment, sous une destination qui existe ; l'admin principal peut aussi supprimer. Un nom changé retire l'adresse et le point (c'est un autre lieu). `onStepDeletedPlaces` supprime les lieux d'une destination supprimée ; la suppression du voyage les emporte tous. Tests : `firebase/tests/tripPlaces.test.mjs` et `firebase/functions/test/tripPlaces.test.ts`.

### `trips/{tripId}/covers/_own` (récit 124 b, la photo du voyage ajoutée à la main)

La photo principale d'un voyage est seulement celle ajoutée à la main (demande du 29/11 soir) : aucune photo n'est cherchée. Sans ce document, le paysage dessiné.

| Champ | Type | Rôle |
|---|---|---|
| `photo` | texte | La base des fichiers envoyés d'abord dans Storage : `trips/{tripId}/cover/{memberId}/{photoId}` (`.jpg`, 1600 px, et `-thumb.jpg`), dans le dossier de l'expéditeur |
| `credit` | texte | « Photo de » et le prénom de l'expéditeur |
| `byId` | texte | L'expéditeur (lui-même) |
| `updatedAt` | horodatage | Heure du serveur |

Droits : ceux qui suivent le voyage lisent ; l'admin principal, le créateur ou un chef de famille qui part envoient, remplacent et retirent. Les anciens documents d'« Autre photo » (sous l'id d'une destination ou `_trip`) ne sont plus écrits ni lus par l'appli ; un participant ou l'admin principal peut les supprimer, et la suppression du voyage les emporte. `deleteSharedBy` retire le `_own` d'un membre retiré et son dossier. Tests : `firebase/tests/tripCovers.test.mjs`, `firebase/tests/storage.test.mjs`.

### `trips/{tripId}/covers/{stepId}` (récit 140, la photo choisie pour une étape)

Les mêmes champs que `_own`. Sans ce document, l'étape garde la photo trouvée automatiquement (Wikipédia). Avec lui, sa photo passe avant, sur la liste des étapes et en haut de la page de l'étape.

| Champ | Type | Rôle |
|---|---|---|
| `photo` | texte | Soit une photo du téléphone envoyée d'abord dans Storage, `trips/{tripId}/stepcover/{stepId}/{memberId}/{photoId}` (`.jpg` et `-thumb.jpg`, dans le dossier de l'expéditeur), soit une photo de l'album du voyage, `trips/{tripId}/{authorId}/{slot}` |
| `credit` | texte | « Photo de » et le prénom de qui l'a choisie |
| `byId` | texte | Qui l'a choisie |
| `updatedAt` | horodatage | Heure du serveur |

Droits : ceux qui suivent le voyage lisent ; un participant choisit, remplace ou retire (« Remettre la photo automatique ») la photo d'une étape qui existe ; l'admin principal peut aussi la retirer. Dans Storage, l'expéditeur supprime son fichier, et n'importe quel membre peut supprimer un fichier que l'étape ne nomme plus. `onStepDeletedWord` supprime le document et le dossier `stepcover/{stepId}/` d'une étape supprimée ; la suppression du voyage emporte tout. Une photo de l'album reste dans l'album. Tests : `firebase/tests/tripCovers.test.mjs`, `firebase/tests/storage.test.mjs`, `firebase/functions/test/trips.test.ts`.

### `members/{memberId}/travelPlaces/{placeId}` (récit 107, destinations ajoutées à la main au carnet de baroudeur)

| Champ | Type | Rôle |
|---|---|---|
| `name` | texte | 1 à 80 caractères (« Lisbonne ») |
| `country` | texte ou null | Le pays en français, 60 caractères au plus ; null quand le téléphone ne le trouve pas |
| `countryCode` | texte ou null | Code ISO à deux lettres majuscules (« PT ») |
| `lat`, `lng` | nombres | Le point, pour l'icône sur le planisphère |
| `date` | texte « yyyy-MM-dd » | Le premier jour du voyage, jamais dans le futur (l'appli demande un jour passé), pas avant 1900 |
| `days` | entier, 1 à 365 | Le nombre de jours |
| `tripId` | texte, facultatif | « Ajouter un voyage » (26/11) : l'id du premier lieu, commun à tous les lieux d'un même voyage ; absent pour un lieu ajouté seul |
| `tripName` | texte, facultatif, 1 à 80 | Le nom du voyage (« Le tour des îles ») ; absent : le premier lieu |
| `companionIds` | liste d'ids, facultatif, 12 au plus | « Avec qui ? » (récit 123 suite) : les membres venus, jamais l'auteur ; seulement sur les lieux de l'auteur |
| `sharedById`, `sharedByName` | texte | Seulement sur une copie écrite par le serveur : qui a partagé le voyage (« avec Camille ») |
| `createdAt` | horodatage | Heure du serveur |

Un voyage fait hors de l'appli (règle 38) : ni étape, ni kilomètre, ni photo. Privé : seul son membre le lit, l'ajoute et le supprime, l'admin principal compris ; jamais modifié. « Modifier le voyage » (26/11) remplace donc ses lieux : les anciens sont supprimés et les nouveaux écrits dans un même lot, en gardant le `tripId` (récit 123 suite). Absent de « Voir comme ».

**Accompagnants (récit 123 suite).** La function `onTravelPlaceWritten` (`functions/src/travelPlaces.ts`) copie chaque lieu qui a des `companionIds` dans le carnet de chaque accompagnant, en `members/{accompagnant}/travelPlaces/{auteur}_{lieu}`, avec `tripId` = `{auteur}_{tripId}` et `sharedById`/`sharedByName`. Elle ne copie que vers un membre qui a l'appli, et le voyage d'un enfant ne va qu'à ses parents ou à d'autres enfants. Un membre sans l'appli peut être choisi (demande du 29/11) : son prénom s'affiche sur le voyage, sans copie. Quand il a l'appli (compte lié, ou enfant passé avec l'appli), la function `onMemberWritten` (partie `partMemberCarnet`) lui copie les voyages qui le citent (requête de groupe `travelPlaces` sur `companionIds`, index dans `firestore.indexes.json`). Les copies suivent le lieu : elles sont modifiées et supprimées avec lui, ou quand l'accompagnant est retiré. Une copie ne déclenche rien, donc il n'y a pas de boucle. Le carnet reste privé, car chacun ne lit que le sien. Le client ne peut jamais écrire de copie (`sharedById` est refusé). L'accompagnant peut retirer la copie de son carnet : il écrit alors `members/{lui}/travelPlaceLeft/{auteur}_{tripId}` (`createdAt` seul, privé), et le serveur ne la recopie plus. `deleteMemberData` efface les copies d'un auteur supprimé et ses marques `travelPlaceLeft`. La suppression du membre l'efface (`deleteMemberData`). Tests : `firebase/tests/travelPlaces.test.mjs`.

### `albumPhotos/{key}` et `albums/{albumKey}` (Albums v2, récit 130)

Les albums regroupent les photos sans jamais copier un fichier. Le serveur (`functions/src/albumIndex.ts`) tient une ligne `albumPhotos/{key}` par photo montrée dans Albums, et un document `albums/{albumKey}` par album.

- Clés d'album : `events:{eventId}`, `trips:{tripId}`, `moments:AAAA-MM` (toute photo publiée sans événement ni voyage, par mois de Paris), `whoisit:all` (toutes les photos des « Qui est-ce ? », quel que soit leur mois ; l'admin, 30/12), `custom:{albumId}` (« ＋ Nouvel album », PR 4).
- Clé d'une ligne : `event~{eventId}~{photoId}`, `trip~{tripId}~{photoId}`, `post~{postId}~{photoId}`, `whoisit~{postId}~photo`.
- Ligne : `albumKey` (l'album d'aujourd'hui), `originKey` (l'album de départ, où elle revient si l'album où on l'a déplacée disparaît), `source` (event, trip, post, whoisit), `sourcePath` (le document d'origine), `path` et `thumbPath` (les fichiers), `authorId`, `authorName`, `shotAt` (prise de vue, sinon ajout : l'ordre de la grille), `createdAt`, `threadId` (J'aime et commentaires : `photo:events:e1:m1_3` pour une photo d'événement ou de voyage, le fil de la publication ou du « Qui est-ce ? » sinon), et, écrits par le serveur, `visibility` (`family`, ou `trip` avec `readerIds` : « seulement ces lecteurs », pour un voyage et pour un événement « pour quelques membres », un coup de main, où ce sont les membres nommés, les adultes responsables d'un enfant nommé et l'admin principal) et `movable`. Un album qui ne prend plus de déplacement (voyage devenu surprise, événement devenu « quelques membres ») rend les photos déplacées chez lui et reprend les siennes.
- Album : `kind`, `refId`, `title`, `date`, `month`, `photoCount`, `cover` (`thumbPath`, `authorName`), `lastShotAt`, `visibility`, `readerIds`, `movable`. La liste des albums lit ces documents seulement, jamais les photos.
- « Changer la couverture » (récit 136) : `coverPhotoKey` facultatif sur `albums/{albumKey}`, la clé d'une ligne `albumPhotos` de cet album. Tout adulte qui voit l'album l'écrit ou le retire (retour à la couverture automatique), jamais un enfant, jamais pour un voyage surprise (`trips` non `movable`) ; le dernier choix l'emporte, sans notification. Le serveur (`onAlbumCoverChosen`, puis `refreshAlbum` à chaque lecture de l'album) met cette photo dans `cover` tant qu'elle est dans l'album ; sinon (supprimée, déplacée) il retire `coverPhotoKey` et reprend la plus récente.
- « ＋ Nouvel album » (Q3) : un membre crée `albums/custom:{id}` (`kind` custom, `title` de 1 à 60 caractères, `date` et `month` du jour, `photoCount` 0, `visibility` family, `movable` vrai, `creatorId` lui-même, `createdAt`). Toute la famille le voit. Son créateur le renomme (`title` seul). Son créateur ou l'admin principal le supprime, et les photos qu'on y avait déplacées retournent à leur album de départ (`onCustomAlbumDeleted`). Le serveur tient son nombre et sa couverture.
- Supprimer une photo de Moments (Q4) : qui peut la retirer (auteur, adulte responsable de l'enfant auteur, admin principal) supprime sa ligne `albumPhotos`. Le serveur la retire alors de sa publication, avec ses deux fichiers, et supprime la publication s'il ne lui reste ni photo ni texte. Une photo d'événement ou de voyage part avec son propre document, celle d'un « Qui est-ce ? » avec sa devinette.
- Entrées : chaque photo d'album d'événement ou de voyage à sa création ; les photos d'une publication de la gazette, dans Moments de son mois ; la photo d'un « Qui est-ce ? » à son dévoilement (récit 131 : sa date passée), dans l'album `whoisit:all`, dont le jour est celui de sa photo la plus récente. Celles déjà rangées dans Moments y passent une fois, à « Publier Firebase » (`scripts/who-is-it-album.mjs`, marque `config/rattrapages.whoIsItAlbum`) ; une photo déplacée à la main reste où elle est. Les photos d'avant Albums v2 et les « Qui est-ce ? » d'avant la v2 sont entrés une fois, le 30/11 (marques `config/albumIndexV1` et `config/whoIsItRevealV2` ; code retiré le 05/12/2026, AUDIT-11).
- Sorties : la ligne part avec son document d'origine (photo, publication, « Qui est-ce ? »). Un événement ou un voyage supprimé renvoie les photos qu'on y avait déplacées dans leur album de départ ; ses propres photos partent avec lui, même déplacées ailleurs.
- Déplacer (PR 4) : le téléphone change `albumKey` (signé `movedBy`, `movedAt`), s'il peut retirer cette photo (son auteur, un adulte responsable de l'enfant auteur, l'admin principal ; DEV-ALBUMS-2), vers Moments d'un mois, un événement, ou un album qui accepte des photos ; vers `whoisit:all`, seulement une photo de « Qui est-ce ? ». Jamais dans ou hors d'un voyage que toute la famille ne suit pas (`movable` faux). Une photo sortie d'un voyage vient donc d'un voyage suivi par tous, dont chacun lit déjà les fichiers. L'événement n'a pas besoin d'avoir déjà un album : la feuille « Déplacer » propose aussi les événements passés sans photos (douze derniers mois, lus dans `events` à son ouverture seulement), et le serveur crée l'album à la première photo.
- Tests : `firebase/tests/albums.test.mjs`, `functions/test/albumIndex.test.ts`.

### `trips/{tripId}/photos/{authorId}_{slot}`

Les photos du voyage (récit 15). Chaque participant a 30 places, numérotées de 1 à 30. L'identifiant du document est l'auteur suivi de la place, par exemple `m1_7`. Ainsi, les règles limitent les photos à 30 par personne sans avoir à les compter.

| Champ | Type | Description |
|---|---|---|
| `authorId`, `authorName` | texte | L'auteur et son prénom, gardé s'il quitte le voyage |
| `slot` | entier de 1 à 30 | La place, la même que dans l'identifiant |
| `createdAt` | horodatage serveur | Les photos s'affichent de la plus récente à la plus ancienne |
| `takenAt` | horodatage, facultatif | Le moment de la prise de vue, lu par le téléphone dans l'EXIF du fichier choisi (DateTimeOriginal) avant de le réencoder. Jamais avant 2001 ni plus d'un jour après l'heure du serveur (marge pour l'horloge du téléphone). Absent pour les photos envoyées avant le 17/11/2026, sans EXIF ou prises dans les 10 dernières minutes (`createdAt` donne alors le même jour). Sert à « Il y a N ans » (récit 36). Seule la date est gardée, jamais le lieu. Même champ pour les albums d'événement et les photos de recette. |
| `stepId` | texte, facultatif | L'étape depuis laquelle la photo a été ajoutée (récit 104, règle 31) : un identifiant simple d'une étape existante de ce voyage. Sans lui, ou si l'étape a été supprimée, l'appli range la photo sous la destination de son jour (`takenAt`, sinon `createdAt`), ou dans « sans étape ». |

Photos dans Storage : `trips/{tripId}/{authorId}/{slot}.jpg` (1600 px au plus, environ 300 Ko, 512 Ko au plus) et `{slot}-thumb.jpg` (400 px, environ 30 Ko, 64 Ko au plus), sans données EXIF, donc sans lieu. L'appli envoie les deux fichiers avant d'écrire le document. Si un envoi a été coupé, l'auteur peut renvoyer une place dont le document n'existe pas.

Vidéos des albums (événements et voyages) : les places 31 et 32 de chaque personne sont ses deux vidéos. Le document porte en plus `videoMs` (durée, 1 à 90 000 ms, obligatoire pour 31 et 32, interdit de 1 à 30). Il est écrit avant les fichiers : `{slot}.mp4` (H.264 720p, 20 Mo au plus) et `{slot}-thumb.jpg` (64 Ko au plus), envoyés ensuite en arrière-plan. La ligne de `albumPhotos` d'une vidéo a `path` vers le `.mp4` et `videoMs`.

Droits : les lecteurs du voyage voient les photos, dans Firestore comme dans Storage. Chaque participant, enfant compris, ajoute les siennes. Supprimer une photo (récit 121) : son auteur, les adultes responsables de l'enfant qui l'a ajoutée et l'admin principal, jamais la photo d'un autre adulte, même pour le créateur du voyage. L'auteur et l'admin retirent les fichiers d'abord, puis le document ; un adulte responsable retire le document seul (Storage ne sait pas qui s'occupe d'un enfant). `onTripPhotoDeleted` retire toujours ensuite les deux fichiers, la photo des « mots de l'étape » qui la citent et la carte de la gazette de ce jour (`album:trips:{tripId}:{jour}`) quand il n'y reste plus de photo. Une photo n'est jamais modifiée : une fois son document écrit, ses fichiers ne peuvent plus être renvoyés. Tests : `firebase/tests/trips.test.mjs` et `firebase/tests/storage.test.mjs`.

### `trips/{tripId}/voiceNotes/{noteId}` (récit 104, règle 35)

Les notes vocales de l'ajout rapide, enregistrées pendant le voyage sous la destination du jour.

| Champ | Type | Description |
|---|---|---|
| `authorId`, `authorName` | texte | L'auteur et son prénom |
| `stepId` | texte | La destination (une étape existante de ce voyage, identifiant simple) |
| `seconds` | entier de 1 à 120 | La durée |
| `createdAt` | horodatage serveur | Les notes s'affichent de la plus ancienne à la plus récente |

Fichier dans Storage : `trips/{tripId}/voice/{authorId}/{noteId}.m4a`. C'est de l'AAC mono à 48 kb/s, soit environ 720 Ko pour 2 min. Le fichier fait 2 Mo au plus et son type doit être `audio/mp4`. Il est envoyé avant la fiche et n'est jamais remplacé. Les lecteurs du voyage l'écoutent, et chaque participant ajoute les siennes. L'auteur, ou qui gère le voyage, retire une note : `onTripVoiceNoteDeleted` efface alors son fichier. Supprimer l'étape supprime ses notes (`onStepDeletedWord`), et supprimer le voyage supprime tout. Aucune notification n'est envoyée. Le micro n'est demandé que la première fois, au moment d'enregistrer.

### `tripPhotoBursts/{tripId}` (récit 104, règle 34)

Les photos d'un voyage qui attendent d'être annoncées. Aucune notification ne part par photo. `onTripPhotoCreated` ajoute 1 au compteur de l'auteur dans `counts` (`memberId` : nombre), garde `firstAt` (la première photo de la rafale) et pose `dueAt` 10 min après cette photo, jamais plus de 45 min après `firstAt`. Toutes les 15 min, `goodNewsReactionDigests` appelle aussi `sendTripPhotoDigests`. Celle-ci envoie par `deliver()` (plafond de 3 par heure, nuit, résumé du soir) une notification « Corse : 5 nouvelles photos » / « Par Lou et Sam. » aux lecteurs du voyage qui ont l'appli (`readerIds` seulement). Quand il n'y a qu'un auteur, il ne la reçoit pas. Ensuite, le document est supprimé si rien n'est arrivé pendant l'envoi. Sinon, le reste attend la rafale suivante. Le document part avec le voyage. Les fonctions seules le lisent et l'écrivent.

### Cloud Functions des voyages

- `onTripStepUpdated` : au premier « bien arrivé » d'une étape, chaque lecteur qui a l'appli reçoit « Arrivée à Ajaccio », sauf celui qui l'a touché. Le texte nomme tous les participants, sans accorder « arrivé » à un prénom.
- `arrivalReminder`, toutes les 30 minutes : les étapes dont `remindAt` est passé et qui n'ont pas de « bien arrivé ». Les participants qui ont l'appli reçoivent un rappel, puis `remindAt` est effacé pour qu'il ne parte qu'une fois. La famille n'est pas alertée. La requête porte sur tous les `steps` (index de groupe de collections dans `firestore.indexes.json`).
- `onTripWritten` : un voyage supprimé emporte ses étapes, sa liste, ses photos et leurs fichiers dans Storage (tout le dossier `trips/{tripId}/`).

Les notifications des voyages portent `tripId` au lieu de `eventId` : un appui ouvre le voyage.

## Souvenirs (PRD, récit 34)

Une liste fixe de souvenirs, gagnés par ses propres gestes (`functions/src/souvenirs.ts`) : première Bonne nouvelle, 10 réactions données, 5 coups de main rendus, premier « bien arrivé », première réponse et 10 réponses à la question de la semaine, un an dans Familia. Les clés ne changent jamais : l'appli dessine chaque souvenir à partir de sa clé (composant SouvenirMedal de [DESIGN]). Pas de score, pas de total, pas de classement (carte EXPERT-3). Aucun souvenir ne vient des réservations de cadeaux.

### `members/{memberId}/souvenirs/{key}`

| Champ | Type | Description |
|---|---|---|
| `key` | texte | La clé du souvenir |
| `earnedAt` | horodatage | Quand il a été gagné |
| `shown` | booléen | `false` à l'arrivée. Le membre le passe à `true` pour le montrer sur sa fiche |

Droits : le serveur seul crée et supprime. Le membre lit ses souvenirs et change `shown`, rien d'autre. La famille lit un souvenir seulement s'il est montré : une requête doit filtrer `shown == true`.

### `souvenirCounters/{memberId}` et `souvenirMarks/{markId}`

`souvenirCounters` garde les gestes comptés (`reactions`, `helpGiven`, `weeklyAnswers`), que seul le membre lit, pour afficher « Encore 5 coups de main ». `souvenirMarks` note chaque geste compté (`reaction-{postId}-{memberId}`, `weekly-{weekId}-{memberId}`, `help-{requestId}`), pour qu'un geste défait puis refait compte une fois. Personne ne les écrit depuis l'appli, et personne ne lit les marques. Quand un membre part, ses souvenirs, son compteur et ses marques sont effacés (carte EXPERT-1).

Les souvenirs sont donnés par les fonctions qui existent déjà, sans nouvelle tâche planifiée : `onGoodNewsCreated` (première Bonne nouvelle), `onGoodNewsUpdated` (réactions), `onTripStepUpdated` (premier « bien arrivé »), `onWeeklyAnswerWritten` (réponses), `helpRequestStillOpen` à 18 h (les coups de main pris de la veille, et un an après la création de la fiche du membre). Une notification « Nouveau souvenir » (canal `souvenirs`, donnée `souvenirKey`) part une fois, seulement si le module `souvenirs` est allumé, si le membre a l'appli et s'il n'a pas coupé `souvenirs` dans ses réglages. Module éteint, les souvenirs sont quand même gardés. `onMemberDeletedAnswers` retire aussi les souvenirs, le compteur et les marques d’un membre parti.

## Le résumé du jour (PRD, carte AVIS-14)

Module `digest` (Administration > Modules, « Résumé du jour »). Tant qu'il est éteint, tout part tout de suite, comme avant.

Une fois allumé, ces notifications attendent le résumé :

- les souvenirs, sauf le tout premier de chaque membre ;
- « L'arbre du défi grandit » (la Bonne nouvelle de Familia, elle, paraît tout de suite) ;
- la question de la semaine.

La tâche de toutes les 30 minutes envoie le résumé une fois par jour, à partir de 18 h, sur le canal `weekly`. Il ressemble par exemple à « Aujourd'hui dans Familia : nouveau souvenir, question de la semaine, défi à 60 %, 12 nouvelles feuilles. ». La jauge et les feuilles n'accompagnent qu'une nouvelle qui attend : elles ne font jamais partir un résumé seules.

Les événements, les Bonnes nouvelles, les vœux et « Rejoignez-moi » restent instantanés.

### `engagementDigests/{memberId}`

| Champ | Type | Sens |
|---|---|---|
| `pending` | bool | Quelque chose attend. |
| `souvenirs` | liste de clés | Les souvenirs gagnés depuis le dernier résumé. |
| `challengeDone` | `AAAA-MM` ou `null` | Le défi du mois a fait grandir l'arbre. |
| `weekly` | `AAAA-MM-JJ` ou `null` | La question de la semaine publiée. |
| `albums` | liste d'ids d'événements | Les albums d'hier où le membre est invité à mettre ses photos (récit 41). |
| `sentDay` | `AAAA-MM-JJ` | Le dernier jour où le résumé est parti, une fois par jour au plus. |
| `leavesSeen` | int | Les feuilles de l'arbre au dernier résumé, pour dire combien ont poussé depuis. |

Seules les fonctions s'en servent, aucune règle ne l'ouvre. Il est effacé avec le membre. Chaque réglage (`souvenirs`, `tree`, `weekly`) est vérifié au moment où la nouvelle entre dans le résumé.

À savoir avant d'allumer le module (relecture de #100) : le résumé arrive sur le canal Android « Question de la semaine » (`weekly`). Un membre qui a coupé ce canal dans les réglages d'Android ne reçoit plus ses souvenirs. Il faudra le dire dans l'aide, ou donner au résumé son propre canal.

## L'arbre de la famille et le défi du mois (PRD, récit 35)

Un arbre commun grandit avec les gestes de tous, et un défi par mois a sa jauge (`functions/src/tree.ts`). Le serveur seul écrit. Rien ne dit qui a le plus contribué (carte EXPERT-3).

### `familyTree/current`

| Champ | Type | Sens |
|---|---|---|
| `leaves` | int | Les feuilles de l'arbre. Le nombre ne baisse jamais. |
| `bloomedMonths` | liste de `AAAA-MM` | Les mois où au moins une personne a participé au défi : l'arbre porte ses fruits et gagne un animal. |
| `updatedAt` | horodatage | Le dernier changement. |

Les paliers visibles sont à 20, 60, 120, 250, 500 et 1000 feuilles (`TREE_LEVELS`). L'appli dessine l'arbre de son palier et l'habille selon la saison.

Une feuille s'ajoute pour chacun de ces gestes :

- une Bonne nouvelle, pour son auteur ;
- une réaction, pour celui qui réagit ;
- une réponse « Je viens » à un événement, pour la personne qui vient ;
- un coup de main pris, pour le volontaire ;
- un « bien arrivé », pour celui qui l'envoie ;
- une photo dans l'album d'un événement (récit 41), pour son auteur, une fois par emplacement (`onEventPhotoCreated`).

Chaque geste compte une seule fois, et chaque personne apporte au plus 5 feuilles par jour, pour éviter la triche. Les votes et les vœux du récit viendront avec leurs modules.

### `challenges/{AAAA-MM}`

| Champ | Type | Sens |
|---|---|---|
| `title`, `emoji` | texte | Par exemple « 20 photos de Noël », 🎄. |
| `measure` | `photos` \| `goodNews` \| `linked` | Ce qui fait avancer la jauge : les photos des Bonnes nouvelles du mois, le nombre de Bonnes nouvelles, ou (défi d'un foyer) les Bonnes nouvelles avec photo liées au défi par `forChallenge`. |
| `target`, `progress` | int | L'objectif et la jauge, qui s'arrête à l'objectif. |
| `achievedAt` | horodatage ou `null` | Le moment où le défi a été réussi. |
| `choiceId` | texte | L'entrée de la liste des défis (`CATALOG` dans `tree.ts`, `ChallengeCatalog.kt` dans l'appli : 16 défis). |
| `source` | `default` \| `admin` \| `household` | Le défi par défaut du mois, celui choisi par l'admin principal, ou celui publié par un foyer (récit 35 bis ; `choiceId` vaut alors `null` et `householdId` nomme le foyer). |
| `month`, `createdAt` | texte, horodatage | Le mois, et la création. |

Le défi est créé la première fois qu'il sert, à partir du choix de l'admin principal s'il y en a un, sinon du défi publié par le foyer du mois, sinon du défi par défaut du mois. La tâche de 18 h le crée aussi, pour qu'il soit là dès le 1er du mois.

### `challengePicks/{AAAA-MM}`

Le choix de l'admin principal dans Administration, pour ce mois ou le suivant : `choiceId` (une entrée de la liste) et `pickedAt` (l'heure du serveur). Seul l'admin principal le lit et l'écrit, et personne ne l'efface. La fonction `onChallengePicked` l'applique à `challenges/{mois}` : elle crée le défi s'il n'existe pas encore, ou le remplace tant que personne n'a fait avancer la jauge. Une fois la jauge partie, le défi reste jusqu'à la fin du mois, pour qu'aucune photo ne compte pour rien, et l'appli l'indique.

### `challengeRotation/current` (récit 35 bis)

L'ordre dans lequel les foyers lancent le défi, un mois chacun : `householdIds` (1 à 20 foyers, dans l'ordre), `startMonth` (`AAAA-MM`, le mois du premier) et `updatedAt` (l'heure du serveur). Le foyer d'un mois est `householdIds[(mois - startMonth) % taille]`. La famille le lit, seul l'admin principal l'écrit depuis Administration (« Ordre des foyers » : il monte ou descend les foyers ; un premier ordre commence le mois suivant, un ordre déjà là reprend au foyer du mois). Supprimer un foyer le retire de l'ordre, et les suivants avancent d'un mois. Sans ordre, aucun foyer ne prépare de défi.

### `householdChallenges/{AAAA-MM}` (récit 35 bis)

| Champ | Type | Sens |
|---|---|---|
| `householdId` | `householdId` | Le foyer dont c'est le tour ce mois-là. |
| `status` | `draft` \| `published` \| `skipped` | En préparation, publié, ou « Passer notre tour ». |
| `kind` | `photo` \| `outing` \| `cooking` \| `kindness` \| `creative` | Le genre de défi choisi à l'étape 1. |
| `title`, `emoji` | texte (60 au plus), emoji | Par exemple « 15 photos de nos balades », 📸. |
| `illustration` | `sun` \| `heart` \| `leaf` \| `star` \| `camera` \| `pot` | Le dessin de la carte. |
| `target` | int, 3 à 50 | L'objectif : le nombre de Bonnes nouvelles avec photo liées au défi. |
| `note` | texte (140 au plus), facultatif | Le mot du foyer, affiché dans « Comment ça marche » quand on touche le défi (récit 65, interrupteur `challengeDetails`). Absent sans mot. |
| `updatedBy`, `updatedAt` | `memberId`, horodatage serveur | Le dernier qui l'a touché. |

Tout le foyer du mois le prépare, enfants compris, pour le mois en cours ou le suivant. Seul un adulte du foyer le publie ou passe le tour. Une fois publié ou passé, il ne change plus depuis l'appli et personne ne l'efface ; l'admin principal peut toujours imposer un autre défi par `challengePicks`. Toute la famille le lit.

La fonction `onHouseholdChallengeWritten` l'applique quand il passe à `published` : pour le mois en cours, il remplace le défi tant que personne n'a fait avancer la jauge et que l'admin principal n'a rien choisi ; pour le mois suivant, il servira à créer le défi le 1er. Rien ne change tant que le module `tree` est éteint. Rien de publié le 1er : le défi par défaut prend le relais, sans prévenir la famille.

Sept jours avant son mois, la tâche de 18 h prévient le foyer (ses membres avec l'appli, sauf ceux qui ont coupé `tree`) : « C'est à vous de lancer le défi de janvier ! Préparez-le ensemble dans l'appli, ou passez votre tour. » Une seule fois (`treeMarks/hostReminder-{AAAA-MM}`), pas si le foyer a déjà publié ou passé, ni quand le module `tree` est éteint.

Quand l'objectif est atteint :

- l'arbre fleurit (`bloomedMonths`) ;
- si le module `tree` est allumé, toute la famille qui a l'appli reçoit « Défi réussi ! » (canal `tree`), sauf ceux qui ont coupé `tree` ;
- Familia publie une Bonne nouvelle `goodNews/challenge-{AAAA-MM}`, une seule fois. Son auteur est `familia`, elle n'a pas de photo, elle porte `challengeMonth` et ne nomme personne. Pour le défi d'un foyer, elle et la notification citent le foyer hôte par son nom (« …, lancé par les Martin »), sans nommer de membre (récit 35 bis, avis [EXPERT] n° 6).

Module éteint, l'arbre et la jauge avancent quand même, mais rien n'est envoyé ni publié.

Droits : la famille lit `familyTree`, `challenges`, `challengeRotation` et `householdChallenges`. Personne n'écrit `familyTree` ni `challenges` depuis l'appli : `challengePicks` et `challengeRotation` sont ouverts à l'admin principal seul, `householdChallenges` au foyer du mois.

`treeMarks/{markId}` (`goodNews-{postId}`, `reaction-{postId}-{memberId}`, `rsvp-{eventId}-{memberId}`, `help-{requestId}`, `arrival-{tripId}-{stepId}`, `albumPhoto-{eventId}-{photoId}`, `challenge-{postId}`) et `treeDays/{memberId}_{AAAA-MM-JJ}` (`count`) servent aux fonctions seules. Aucune règle ne les ouvre. Un TTL sur `expireAt` les efface 40 jours après. Quand un membre part, ses marques et ses jours sont effacés (carte EXPERT-1), mais ses feuilles restent à la famille.

Fonctions : il n'y a pas de nouvelle tâche planifiée. Ces déclencheurs, qui existent déjà, ajoutent la feuille ou font avancer la jauge : `onGoodNewsCreated`, `onGoodNewsUpdated`, `onHelpRequestWrite`, `onTripStepUpdated` et `helpRequestStillOpen` (le défi du mois). Un seul déclencheur est nouveau : `onRsvpWritten` (`events/{eventId}/rsvps/{memberId}`), pour « Je viens ». Une erreur de l'arbre n'arrête jamais ce que faisait le déclencheur.

## Les défis du mois (PRD, récit 35 ter, 30/11)

Remplace le défi choisi par l'admin (`challengePicks`), le foyer hôte (`challengeRotation`, `householdChallenges`) et la jauge (`challenges`) : ces collections ne sont plus lues ni écrites, leurs données restent. Un défi par mois pour toute la famille, sans classement ni compte par personne.

### `defiList/{id}`
La liste de l'Administration : `title` (60 car.), `sentence` (200), `emoji`, `color` (une des 8 teintes sombres : forest, plum, ocean, berry, night, rust, teal, cocoa), `button` (texte du bouton, 40), `participation` (`photoOrWord` ou `news`), `rank` (l'ordre), `proposedMonth` (AAAA-MM une fois lancé, sinon null), `createdAt`, `updatedAt`. Remplie une fois par le serveur avec la liste de départ (12 défis, Noël d'abord ; marqueur `config/defiListSeeded`). Seul l'admin principal crée, modifie, ordonne et supprime ; il peut remettre `proposedMonth` à null (« Remettre les défis déjà proposés »), jamais le fixer. Toute la famille la lit (tuile « Le mois prochain »).

### `defis/{AAAA-MM}`
Écrit par les fonctions seules, lu par la famille : la copie du défi (`listId`, `title`, `sentence`, `emoji`, `color`, `button`, `participation`), `participantIds` (chaque membre une fois, dès sa première publication liée), `posts` (nombre de publications), `bloomedAt` (dès le premier membre avec l'appli qui participe), `remindedAt` (le 15), `endedAt` (le 1er du mois suivant), `startedAt`. Sous-collection `posts/{postId}` fermée : une marque par publication comptée.

Déroulé (tâche de 30 minutes `arrivalReminder`, pas de nouvel onSchedule) : le 1er à partir de 9 h (ou au premier passage après), le premier défi de la liste encore non proposé, dans l'ordre `rank`, devient `defis/{mois}` ; liste vide = aucun défi. Une publication de la gazette porte `defi: "AAAA-MM"` (pastille « 🏆 Défi » de Publier, fixée à la création) : `onGazettePostCreated` compte son auteur. Dès la première personne qui participe (24/12, avant : 2/3 des membres), `familyTree.bloomedMonths` reçoit le mois, et la Bonne nouvelle « L'arbre grandit grâce au défi » et le résumé du jour préviennent la famille (`celebrateChallenge`). `growMissedMonths` rattrape, à la même tâche, le mois en cours et le mois précédent où quelqu'un avait participé sous l'ancienne règle (sans annonce pour le mois précédent). Le 15, ceux qui n'ont pas participé le trouvent dans leur résumé du jour (`engagementDigests.defiReminder`), sauf réglage `tree` coupé.

## Image du jour et Ce jour-là (PRD, récit 139)

### `thisDay/{AAAA-MM-JJ}`
Écrit par les fonctions seules, lu par la famille, supprimé après 30 jours (contenu Wikimedia seulement, accord de l'admin du 02/12). Vient du flux du jour de Wikipédia en français (`https://fr.wikipedia.org/api/rest_v1/feed/featured/AAAA/MM/JJ`) : `imageUrl` (la vignette de Commons à 1 280 px, une des tailles standard de Wikimedia, ou l'image entière si elle est plus petite ; jamais copiée dans Storage), `imageWidth` et `imageHeight` (la taille de l'original, pour sa forme), `caption` (la description en français, sinon la légende du fichier en français, sinon le nom du fichier : jamais vide), `author`, `license`, `licenseUrl`, `pageUrl` (la page du fichier sur Commons), `events` (trois événements de la date, `year` et `text`, du plus ancien au plus récent), `eventsUrl` (la page « 2 décembre » de Wikipédia, pour le crédit), `source` (`wikipedia-fr`), `day`, `createdAt`. Seules les adresses https de Wikimedia (et de Creative Commons pour la licence) sont gardées.

Déroulé (tâche de 30 minutes `arrivalReminder`, pas de nouvel onSchedule) : à partir de 6 h à Paris, le premier passage sans document du jour lit le flux (15 s, 3 Mo au plus, en-tête `User-Agent` générique avec l'adresse du projet, rien de la famille). Ce même passage supprime d'abord les jours de plus de 30 jours (la carte part avec). Un échec ou un flux vide n'écrit rien : nouvel essai au passage suivant, jusqu'à minuit. Un jour sans réponse n'a pas de document, donc pas de carte (jamais la veille répétée). Ni notification (DEV-1 du 18/12 : pas de sonnerie chaque matin), ni résumé du jour, ni interrupteur.

## Notre année dans la gazette (récit 154)

### `yearTiles/{AAAA}`
Écrit par les fonctions seules, lu par la famille : `year`, `createdAt`. Un document par année et par famille (une autre famille a le sien sous `families/{fid}/yearTiles/`, jamais celui d'une autre). La tuile « Notre année 2026 » de la gazette, datée du 31/12, ouvre l'écran Notre année (récit 55, dans Albums depuis le récit 143). Ses J'aime vivent sur le fil `gazetteThreads/year:{AAAA}` ; ni commentaire ni mention (les règles refusent les commentaires de ce fil).

Déroulé (tâche de 30 minutes `arrivalReminder`, pas de nouvel onSchedule) : le 31/12 à partir de 6 h à Paris, à partir de 2026, le premier passage crée le document (`create` : un passage en même temps ne fait pas de doublon) ; les passages suivants du jour le trouvent et s'arrêtent ; les autres jours, rien n'est lu. Depuis le 18/12, la tuile écrite prévient la famille (voir « Chaque tuile prévient la famille »). L'appli la montre du 31/12 au 10/01, comme la carte de Notre année dans Albums.

## Chaque tuile prévient la famille (l'admin, 18/12)

Les publications des membres préviennent déjà la famille (récit 147), comme les événements, « À apporter », les sondages, les anniversaires, les actualités et, pour qui suit un voyage, sa story, ses films et ses photos. `functions/src/gazetteTiles.ts` ajoute les tuiles qui arrivaient sans bruit :

| Tuile | Déclencheur | Qui est prévenu | Une seule fois par |
|---|---|---|---|
| Envies (« Inès a ajouté une envie ») | `onGiftItemWritten`, envie créée d'une liste `wishes`, montrée à sa personne | tous sauf sa personne et qui l'a écrite | personne et jour |
| Recette | `onRecipeWritten`, création seulement | tous sauf l'auteur | recette |
| « Qui est-ce ? » | `onWhoIsItCreated` | tous sauf l'auteur | photo |
| Photos de l'album d'un événement | `onEventPhotoCreated` | ceux que l'événement concerne (et son auteur), sauf qui ajoute | album et jour |
| Mot de l'étape | `onTripWordCreated` (`trips/{t}/words/{stepId}`) | les lecteurs du voyage (`readerIds`), sauf l'auteur | étape |
| Défi du mois lancé | `arrivalReminder` (`runDefis`) | toute la famille | mois |
| « Notre année » | `arrivalReminder` (`writeYearTile`) | toute la famille | année |

L'Image du jour reste sans notification (DEV-1, 18/12). Toujours parmi les membres qui ont l'appli, jamais un enfant sans l'appli. Canal `comments`, marque `newPost` : la nuit (22 h à 8 h) attend 8 h, jamais retenue par le plafond de 3 par heure, et elle suit « Nouvelles publications » (récit 153), jamais l'interrupteur des commentaires. Qui a choisi « Une fois par jour » n'est pas sonné : la tuile vient dans le résumé de 18 h (`sendGazetteDigest`, « Une publication de Camille et 2 autres nouveautés »). Donnée `gazetteThreadId` = la clé de la tuile (`wishes:{id}:{jour}`, `recipe:{id}`, `whoisit:{id}`, `album:events:{id}:{jour}`, `word:{trip}:{étape}`, `defi:{AAAA-MM}`, `year:{AAAA}`) : un appui ouvre la tuile, la marque `gazette:{clé}` remplace la précédente sur le téléphone. Chaque famille passe ses propres déclencheurs et tâches : une tuile ne sonne jamais dans une autre famille.

### `gazetteTileNotices/{clé}`
Écrit et lu par les fonctions seules (aucune règle ne l'ouvre à l'appli) : `at`, `threadId`, `title`, `body`, `recipientIds`. Sa clé fait sonner une tuile une seule fois (une 2e envie du jour, un déclencheur rejoué) ; le résumé de 18 h le lit. Gardé 3 jours, puis supprimé par le résumé.

## Question de la semaine (PRD, récit 37)

Chaque lundi à 9 h (heure de Paris), le serveur publie une question tirée de la banque de départ (`functions/src/questionBank.ts`, 60 questions validées par l'admin principal, [banque](https://claude.ai/artifact/SX2LFwekq2v8GzGeRJC8wF)). La première sort le lundi 30/11/2026, et c'est la première de la banque. Une question de saison sort d'abord pendant sa saison ; sinon le tirage se fait parmi les questions pas posées depuis 330 jours, toujours le même pour un lundi donné. Rien ne sort tant que le module `weeklyQuestion` est éteint dans `config/app.features`.

### `weeklyQuestions/{weekId}`

`weekId` est la date du lundi, `AAAA-MM-JJ`. Le document est écrit seulement par les Cloud Functions.

| Champ | Type | Description |
|---|---|---|
| `weekId` | texte | La date du lundi, aussi rangée en champ pour les requêtes |
| `text` | texte | La question |
| `bankId` | texte (`q01` à `q60`) | Sa place dans la banque, pour ne pas la reposer trop tôt |
| `proposedByName` | texte ou null | Le prénom du membre qui l'a proposée (« Proposée par Sam », plus tard) |
| `publishedAt` | horodatage | Lundi 9 h |
| `revealAt` | horodatage | 48 h plus tard : à partir de là, tout le monde lit les réponses |
| `answerCount` | entier | Le nombre de réponses, sans « Passer », tenu par le serveur. La carte d'accueil montre ce nombre, jamais les noms (carte EXPERT-3) |

### `weeklyQuestions/{weekId}/answers/{memberId}`

| Champ | Type | Description |
|---|---|---|
| `memberId`, `memberName` | `memberId`, texte | Qui répond, et son prénom à ce moment-là |
| `text` | texte (1 à 500 caractères) ou null | La réponse ; null pour « Passer » |
| `skipped` | booléen | `true` pour « Passer » (avis [EXPERT] n° 8) |
| `updatedAt` | horodatage serveur | |

Droits :

- **Question** : tous les membres la lisent ; personne ne l'écrit depuis l'appli.
- **Répondre ou passer** : chaque membre avec l'appli, enfants compris, pour lui seul, sur une question publiée. Il peut changer ou retirer sa réponse.
- **Lire les réponses** : sa propre réponse toujours ; celles des autres une fois qu'on a répondu ou passé, et pour tous à partir de `revealAt`. Avant, une requête sur `answers` est refusée : l'appli lit seulement la réponse du membre.

Cloud Functions (`functions/src/weeklyQuestion.ts`) :

| Fonction | Déclencheur | Rôle |
|---|---|---|
| `publishWeeklyQuestion`, appelée par `arrivalReminder` | toutes les 30 minutes, agit le lundi à partir de 9 h | Publie la question de la semaine et prévient chaque membre qui a l'appli, sauf ceux qui ont coupé `weekly`. Canal `weekly`, donnée `weeklyQuestionId`. Ne fait rien deux fois le même lundi. Pas de tâche planifiée à part : Cloud Scheduler n'en offre que 3 gratuites. |
| `onWeeklyAnswerWritten` | réponse écrite ou retirée | Recompte `answerCount`, et supprime de Storage la photo qu'une réponse ne nomme plus (photo changée ou retirée, « Passer », réponse retirée ou membre parti). |
| `onMemberDeletedAnswers` | suppression d'un membre | Retire ses réponses (carte EXPERT-1). |

Plus tard : le choix et l'ajout de questions dans Administration, les questions proposées par les membres, la feuille de l'arbre (récit 35) et le regroupement avec les autres rendez-vous en une notification par jour (carte AVIS-14).

## Sondages (PRD, récits 2 bis et 2 ter)

Un adulte pose une question à toute la famille ou aux membres qu'il coche : « Trouver une date » (2 à 5 dates, chacun répond oui, peut-être ou non à chaque date) ou « Choix libre » (2 à 6 réponses, une seule ou plusieurs). Les parents répondent pour leurs enfants. Les réponses sont nommées : tous ceux qui voient le sondage voient qui a répondu quoi. L'entrée est dans la barre du Planning, derrière le module `polls`.

### `polls/{pollId}`

| Champ | Type | Description |
|---|---|---|
| `kind` | `date`, `choice` ou `help` | Le type de sondage. `help` : « Demander un coup de main » (récit 129 bis) |
| `question` | texte (1 à 120 caractères) | Ne change plus une fois posée |
| `options` | liste (2 à 5 dates, 2 à 6 textes ; pour `help`, une seule : la date, ou `any` pour « Peu importe ») | Une date s'écrit `AAAA-MM-JJ` ou `AAAA-MM-JJ HH:MM` ; un texte fait au plus 80 caractères. Ne change plus |
| `multiple` | booléen | Plusieurs réponses permises (choix libre seulement) |
| `askedIds` | liste de `memberId` (1 à 30) | Qui répond |
| `viewerIds` | liste de `memberId` | L'auteur en premier, puis ceux qui répondent et les adultes responsables des enfants interrogés. L'appli lit ses sondages par `array-contains` |
| `eventId` | `eventId` ou null | L'événement d'où le sondage a été lancé (récit 2 quater) : il s'affiche sur sa fiche, ses invités sont cochés au départ. L'événement doit exister à la création ; supprimé, il ferme ses sondages sans les effacer ni envoyer de résultat |
| `closesAt` | horodatage ou null | Fin des réponses : minuit (heure de Paris) après le dernier jour choisi |
| `closed` | booléen | Terminé par l'auteur, ou par le serveur à `closesAt` |
| `chosen` | entier ou null | La date retenue (son rang dans `options`) |
| `createdEventId` | `eventId` ou null | L'événement créé pour la date retenue, par le même membre ; pour `help`, par le serveur quand c'est complet |
| `help` | map, seulement pour `help` | `wanted` (1 à 20 personnes voulues), `details` (500 au plus ou null), `endTime` (`HH:mm` ou null), `place` (120 au plus ou null), `placeKind` (`address`, `household` ou null pour « Autre ») et `placeHouseholdId` (le foyer de « Chez un foyer », qui doit exister), comme le lieu d'un événement (récit 74) |
| `authorId`, `authorName` | `memberId`, texte | L'auteur et son prénom au moment de poser la question |
| `createdAt`, `updatedAt` | horodatage serveur | |

### `polls/{pollId}/votes/{memberId}`

| Champ | Type | Description |
|---|---|---|
| `memberId` | `memberId` | Qui répond (identique à l'id) |
| `answers` | liste de `yes`, `maybe`, `no` (ou `null`) | Coup de main : une seule réponse, `yes` (« Je peux ») ou `no`. Sondage de date : une réponse par date, dans l'ordre. `null` : date ajoutée ou changée depuis le vote (« Modifier le sondage », récit 127, écrit par le serveur seulement) |
| `choices` | liste d'entiers | Choix libre : les rangs choisis (un seul si `multiple` est faux) |
| `votedBy` | `memberId` | Le membre lui-même, ou l'adulte qui répond pour son enfant |
| `out` | `true` | « Pas concerné » (17/12) : à la place de `answers` ou `choices`, un enfant seulement (jamais un adulte ni un coup de main). Il n'est plus attendu et ne compte ni dans ceux qui ont répondu ni dans le total. `remapVotes` le laisse tel quel |
| `updatedAt` | horodatage serveur | |

Droits :

- **Poser** : un adulte (un enfant avec l'appli répond mais ne pose pas).
- **Lire** : ceux de `viewerIds`, et l'admin principal.
- **Répondre** : le membre interrogé ou un de ses adultes responsables, tant que le sondage est ouvert. On peut changer sa réponse.
- **Modifier** (récit 127) : l'auteur ou l'admin principal, tant qu'il est ouvert et sa date pas choisie : `question`, `options` et `closesAt` seulement (jamais `kind`, `multiple` ni `askedIds`). L'appli fige la question dès qu'une réponse existe. Le serveur (`onPollUpdated`, `remapVotes`) déplace chaque vote sur les options gardées : une date changée ou retirée perd ses réponses, un vote sans plus rien est effacé.
- **Pas de lieu** (l'admin, 30/11) : le formulaire n'a plus de bloc « Où » ; `help.place` reste accepté (à `null`) pour les anciens sondages, et l'événement créé n'a jamais de lieu.
- **Coup de main demandé par un enfant** (PRODUIT, 30/11) : un enfant avec l'appli demande un coup de main, et seulement ce type de sondage. Ses adultes responsables sont dans `viewerIds` (les règles l'exigent) : ils le voient et peuvent le supprimer, comme l'admin principal.
- **Coup de main** (récit 129 bis) : jamais modifié. Dès que `wanted` membres ont dit oui, le serveur (`onPollVoteWritten`) le termine (`closed`, `chosen: 0`, `createdEventId`, dans une transaction : une seule fois), crée l'événement `poll-<pollId>` pour le demandeur et ceux qui ont dit oui seulement (`targetType: 'members'`, `memberIds`), les inscrit « Je viens », et envoie UNE notification « c'est complet » (`remindersSent/helpComplete_<pollId>`). Terminé à la main par l'auteur : la même chose avec ceux trouvés (rien s'il n'y en a pas). « Peu importe » : pas d'événement, la notification seulement. Terminé par sa fin (`closesAt`, minuit après le jour demandé) : rien n'est créé. Une fois complet, un `yes` peut encore devenir `no` (« Je ne peux plus ») : le serveur le retire de l'événement et prévient le demandeur seul.
- **Terminer, choisir la date, supprimer** : l'auteur ou l'admin principal. Choisir la date le termine aussi. L'appli crée d'abord l'événement (au nom de celui qui choisit), puis écrit `chosen` et `createdEventId` ; la règle vérifie que cet événement existe et qu'il est bien de lui. Depuis le récit 127, l'événement a pour id `poll-<pollId>` (réessayer reprend le même) ; le serveur inscrit ceux qui ont dit oui ou peut-être à cette date (`rsvps`, avec leur réponse), envoie UNE notification « Date retenue » à ceux d'entre eux qui ont l'appli (sauf celui qui choisit, une seule fois grâce à `remindersSent/pollChosen_<pollId>`), et ne prévient pas de « nouvel événement » pour lui.

Cloud Functions (`functions/src/polls.ts`) :

| Fonction | Déclencheur | Rôle |
|---|---|---|
| `onPollCreatedNotify` | sondage créé | Prévient ceux qui répondent, sauf l'auteur : « Nouveau sondage ». Canal `events`, donnée `pollId`. |
| `onPollUpdated` | sondage terminé | Date choisie : ceux qui ont dit oui sont inscrits « Je viens » à l'événement créé. Choix libre terminé : le résultat part à tous ceux qui voient le sondage, sauf celui qui l'a terminé. Sondage de date terminé par sa fin : l'auteur est invité à choisir la date. |
| `closeDuePolls`, appelée par `arrivalReminder` | toutes les 30 minutes | Termine les sondages dont `closesAt` est passé. Pas de tâche planifiée à part : Cloud Scheduler n'en offre que 3 gratuites. |
| `onPollDeleted` | sondage supprimé | Supprime ses réponses. |
| `onPollVoteWritten` | réponse écrite | Coup de main (récit 129 bis) : complet dès `wanted` oui ; « Je ne peux plus » une fois complet. |
| `onMemberDeletedAnswers` | suppression d'un membre | Retire aussi ses réponses aux sondages (index `votes.memberId` en groupe de collections). |

Plus tard : rattacher un sondage à un événement (`eventId`) et le rappel « À faire pour moi » sur l'Accueil.

## Lieux et « Rejoignez-moi » (PRD, récit 33)

Interrupteur `places`. Un lieu (`core/place/Place.kt`) a toujours une position (`lat`, `lng`), et peut avoir un nom choisi par le membre et une adresse trouvée par le géocodeur Android (gratuit). Il n'y a pas de carte dans l'appli, donc pas de clé d'API : « Itinéraire » passe un lien `geo:` à Google Maps ou Waze. Le même composant servira à une Bonne nouvelle, à un événement et à une étape de voyage. Pour l'instant, le lieu d'un événement (texte libre) gagne seulement un bouton « Itinéraire ».

La position est lue une seule fois, quand le membre touche « Prendre ma position ». L'autorisation demandée est « pendant l'utilisation de l'appli » seulement (`ACCESS_FINE_LOCATION` et `ACCESS_COARSE_LOCATION`, jamais `ACCESS_BACKGROUND_LOCATION`). Le membre peut aussi taper une adresse, ou coller un lien Google Maps : un lien court `maps.app.goo.gl` est ouvert une fois par le téléphone pour lire le lien complet.

### `joinMe/{shareId}`

| Champ | Type | Description |
|---|---|---|
| `authorId`, `authorName` | `memberId` et texte | Qui l'envoie, et son prénom |
| `recipientIds` | liste de `memberId` (1 à 30) | Ceux qui le reçoivent, cochés à chaque fois (personne au départ, carte AVIS-13). Jamais l'auteur |
| `name` | texte (1 à 60) ou null | Le nom du lieu |
| `address` | texte (1 à 200) ou null | L'adresse trouvée par le téléphone |
| `lat`, `lng` | nombres | La position |
| `note` | texte (1 à 200) ou null | Un mot (« On est près du poste de secours ») |
| `createdAt` | horodatage serveur | |
| `expireAt` | horodatage | 2 h après l'envoi, écrit par le téléphone (la règle accepte entre 1 h et 3 h, pour une horloge un peu fausse). Firestore supprime le document ensuite (TTL déclarée dans `firestore.indexes.json`) ; l'appli le cache dès `expireAt` |

Droits : tout membre avec l'appli l'envoie, en son nom. Seuls l'auteur et les destinataires le lisent, pas même l'admin principal. Personne ne le modifie. Seul l'auteur le retire (« Ne plus partager »).

À savoir : Firestore efface les documents expirés avec un retard qui peut aller jusqu'à environ 24 h. Pendant ce temps, un partage expiré reste lisible par l'auteur et les destinataires (les règles ne regardent pas `expireAt` à la lecture). L'appli le cache, mais quelqu'un qui lirait la base directement pourrait encore voir la position.

Cloud Functions (`functions/src/joinMe.ts`) :

| Fonction | Déclencheur | Rôle |
|---|---|---|
| `onJoinMeCreatedNotify` | partage créé | Prévient les destinataires tout de suite, sans regroupement (carte AVIS-14) : « Camille : rejoins-moi », le lieu et le mot. Canal `joinMe` (sonne), donnée `joinMeId` : un appui ouvre l'Accueil. Tant que le module est éteint pour la famille, seul l'admin principal est prévenu, et seulement s'il est coché. |
| `onMemberDeletedAnswers` | suppression d'un membre | Retire aussi les partages qu'il avait envoyés. |

## Annonces de l'admin (PRD, récit 69)

### `announcements/{announcementId}`

| Champ | Type | Description |
|---|---|---|
| `title` | texte (1 à 60) | Le titre de l'annonce, aussi titre de la notification |
| `text` | texte (1 à 300) | Le message, en entier dans l'appli (coupé à 180 caractères sur la notification) |
| `urgent` | booléen | Coché : elle sonne tout de suite, même entre 22 h et 8 h |
| `recipientIds` | liste de `memberId` (1 à 60) | Les membres cochés, par foyer (tous au départ) |
| `authorId`, `authorName` | `memberId` et texte | L'admin principal, et son prénom (« Prénom (admin) » sur l'annonce) |
| `createdAt` | horodatage serveur | |
| `delivery` | `sent`, `morning` ou `refused` | Écrit par le serveur seulement : envoyée, partira à 8 h, ou refusée (module éteint) |

Droits : seul l'admin principal l'écrit, module « Annonces de l'admin » (`adminAnnouncements`) allumé. Chaque membre coché la lit (la notification l'ouvre), l'admin principal les lit toutes (« Déjà envoyées », les 50 dernières). Personne ne la modifie ni ne la retire depuis l'appli.

Cloud Functions (`functions/src/announcements.ts`, audience dans `functions/src/audience.ts`) :

| Fonction | Déclencheur | Rôle |
|---|---|---|
| `onAnnouncementCreatedNotify` | annonce créée | Envoie aux membres cochés qui ont l'appli (`familyMembers` puis `withApp`), jamais à l'auteur. Canal `admin`, `direct` : aucun réglage ne la coupe, ni le plafond de l'heure. Entre 22 h et 8 h, elle attend 8 h dans `quietQueue` pour tout le monde, sauf si « Urgent » est coché. Donnée `announcementId` : un appui ouvre l'annonce en entier. Écrit `delivery`. |
| `onMemberDeletedAnswers` | suppression d'un membre | Retire aussi les annonces qu'il avait envoyées. |

## Utilisation (PRD, récit 1 nonies)

### `usage/{memberId}/days/{day}`

Le temps passé dans l'appli par un membre, un jour donné. Le téléphone le compte (appli au premier plan, partie par partie) et l'envoie lui-même : chaque jour terminé une fois, et le jour en cours au plus toutes les 3 heures. Rien n'est compté tant que le module « Utilisation » est éteint pour la famille.

| Champ | Type | Sens |
|---|---|---|
| `day` | string `AAAA-MM-JJ` | Le jour, identique à l'id du document. |
| `opens` | int (0 à 500) | Les ouvertures de l'appli. Un retour en moins de 5 minutes n'en compte pas une nouvelle. |
| `seconds` | map | Les secondes par partie de l'appli : `home`, `planning`, `gifts`, `help`, `goodNews`, `weeklyQuestion`, `trips`, `family`, `other` (0 à 86 400 chacune). |
| `expireAt` | timestamp | Le jour plus 13 mois. La règle TTL de `firestore.indexes.json` efface le document à cette date. |

Le document ne contient jamais ce que la personne a lu, écrit ou ouvert. Seul le membre écrit ses propres jours. L'admin principal lit les jours de tout le monde, et les adultes responsables d'un enfant (ses `parentIds`) lisent ceux de cet enfant (carte EXPERT-5). Personne ne supprime un jour depuis l'appli : le TTL s'en charge, et la fonction qui suit le retrait d'un membre efface aussi tous ses jours.

## Consommation (PRD, récit 1 sexies)

### `feedback/{feedbackId}` (« Une idée ? Un souci ? », PRD, récit 6 sexies)

| Champ | Type | Description |
|---|---|---|
| `kind` | `idea` ou `problem` | Une idée ou un problème |
| `text` | texte (1 à 1000 caractères) | Ce que le membre a écrit |
| `authorId`, `authorName` | `memberId`, texte | L'auteur et son prénom au moment d'écrire |
| `appVersion`, `android`, `device` | textes (40, 20 et 80 caractères au plus) | Ajoutés tout seuls : la version de l'appli, celle d'Android et le modèle du téléphone |
| `screen` | `family` ou `help` | L'écran d'où le formulaire a été ouvert |
| `createdAt` | horodatage serveur | |
| `status` | `new`, `planned`, `done` ou `declined` | Nouvelle à l'envoi, puis Prévue, Faite ou Pas retenue, choisi par l'admin principal |
| `note` | texte (1 à 300 caractères) ou `null` | Le mot facultatif de l'admin principal pour l'auteur |
| `statusAt` | horodatage serveur ou `null` | Le moment de la dernière réponse |
| `screenshot` | chemin Storage, facultatif | `feedback/{authorId}/{feedbackId}.jpg` : une capture d'écran de 150 Ko au plus, envoyée juste avant la demande. Seuls l'auteur et l'admin principal la voient ; l'appli la supprime avec la demande |

Droits : tout membre envoie en son nom, avec `status` à `new`, et jamais en mode Voir comme. Seuls l'auteur et l'admin principal lisent ; l'auteur retrouve les siens dans « Mes demandes ». L'admin principal ne change que `status`, `note` et `statusAt`. L'auteur ou l'admin principal supprime. Pas d'interrupteur : c'est prêt pour le 21/11.

Cloud Functions (`functions/src/feedback.ts`) :
- `onFeedbackSent` prévient l'admin principal, sauf s'il en est l'auteur, sur le canal `admin` (« Idée de Camille » ou « Souci signalé par Camille », puis le début du texte). Le toucher ouvre « Retours ».
- `onFeedbackAnswered` prévient l'auteur quand l'état change, sauf s'il est l'admin principal, sur le canal `feedback` (« Ta demande est prévue », « faite » ou « n'est pas retenue », puis le mot ou le texte). Le toucher ouvre « Mes demandes ».

- `onFeedbackRemoved` efface la capture d'une demande supprimée, au seul chemin `feedback/{authorId}/{feedbackId}.jpg`, même si l'appli n'a pas pu le faire (hors ligne, ou suppression depuis la console).

Une demande reste quand son auteur quitte la famille : l'admin principal la voit toujours dans « Retours », avec le prénom écrit à l'envoi, et peut la supprimer avec sa capture. L'auteur parti ne la lit plus, car il n'est plus membre. Aucune notification ne part vers lui.

### `appVersions/{memberId}` (« Versions de l'appli », l'admin, 20/12/2026)

| Champ | Type | Description |
|---|---|---|
| `versionCode` | nombre | Le `versionCode` de l'appli de la famille que ce membre a ouverte en dernier |
| `versionName` | texte (40 au plus) | Son nom affiché, par exemple « 1.0.42 » |
| `seenAt` | horodatage du serveur | Le moment de cette ouverture |

Écrit par le téléphone du membre lui-même, à chaque lancement de l'appli de la famille (seulement l’APK de publication, jamais un APK de test). Seul l'admin principal le lit, dans Administration, « Suivi », « Versions de l'appli » : chaque membre qui peut avoir l'appli, sa version, et « Ancienne version » s'il n'a encore rien écrit (une version d'avant cette liste). Personne ne le supprime.

### `crashReports/{reportId}` (« Plantages », PRD, récit 6 sexies, rév. 220)

Une erreur que l'appli n'a pas rattrapée. Il n'y a pas de Crashlytics, rien ne part chez un tiers. Le gestionnaire (`core/crash/CrashCatcher.kt`, installé au tout début de `FamiliaApplication`) écrit le rapport sur le téléphone, puis laisse Android fermer l'appli. Au lancement suivant, une fois le membre connecté, l'appli l'envoie, puis l'oublie. L'id est tiré sur le téléphone : un deuxième envoi est refusé, donc rien n'est compté deux fois. Le téléphone garde 10 rapports au plus.

| Champ | Type | Sens |
|---|---|---|
| `memberId` | string | celui qui a eu le plantage (pour compter les personnes, jamais montré à Claude) |
| `appVersion` / `versionCode` | string (40 max) / int | la version installée |
| `android` / `device` | string (20 max) / string (80 max) | « 14 », « Google Pixel 8 » |
| `screen` | string (80 max) | le nom de l'écran affiché (« Home », « EventDetail »), jamais l'id avec lequel il a été ouvert |
| `trace` | string (1 à 8 000) | la classe de l'erreur, ses causes et les lignes de code, **sans aucun message** : un message peut contenir un texte saisi. Jamais de photo ni de liste |
| `signature` | string, 16 caractères hexadécimaux | la même pour la même erreur au même endroit (la classe de la cause la plus profonde et ses 3 premières lignes dans notre code) : les rapports sont regroupés par elle |
| `crashedAt` | timestamp | le moment du plantage, sur le téléphone (jamais dans le futur) |
| `createdAt` | timestamp serveur | l'arrivée |

Droits : tout membre envoie le sien, en son nom, et jamais en mode Voir comme. Seul l'admin principal lit et supprime. Personne ne modifie un rapport.

Dans Administration › Plantages, chaque sorte de plantage montre le nombre de fois et de personnes, la dernière fois, les versions et l'écran. Le badge compte les sortes encore là. « Copier pour Claude » (`feature/crashes/CrashForClaude.kt`) donne la trace du dernier rapport, sans aucun prénom. « Marquer comme réglé » supprime les rapports de cette sorte : si elle revient, elle compte comme nouvelle. « Faire un essai » ferme l'appli exprès (`CrashTestException`), pour vérifier que tout le chemin marche.

Cloud Function (`functions/src/crashes.ts`) : `onCrashSent` prévient l'admin principal au premier rapport d'une nouvelle sorte, une fois par jour au plus, sur le canal `admin` avec `deliver()` (« Nouveau plantage », puis l'erreur, l'écran et la version). Le toucher ouvre Plantages (`feedback: crashes`). Le jour du dernier envoi est gardé dans `crashNotices/state` (`lastDay`, AAAA-MM-JJ à Paris), que seul le serveur lit et écrit. Il n'y a pas de tâche planifiée.

### `consumption/{day}`

L'usage de la base un jour donné, lu une fois chaque matin à partir de 8 h dans Cloud Monitoring par la tâche des 30 minutes `arrivalReminder` (`checkConsumptionIfDue` de `firebase/functions/src/consumption.ts`), seulement si le document de la veille n'existe pas encore. Seul le serveur l'écrit ; seul l'admin principal le lit, dans Administration › Consommation.

| Champ | Type | Sens |
|---|---|---|
| `day` | string `AAAA-MM-JJ` | Le jour lu (la veille), identique à l'id. |
| `reads`, `writes`, `deletes` | int | Les opérations de la journée, heure de Paris. |
| `storageBytes` | int ou null | La taille de la base ce jour-là, si Monitoring la donne. |
| `monthCost` | number | Le coût estimé du mois jusqu'à ce jour, en euros, au-delà des parts gratuites (prix volontairement hauts). |
| `monthCosts` | map | Le même coût, limite par limite : `reads`, `writes`, `deletes`, `storage`, `photos`, `downloads`, en euros. Absent pour un jour relevé avant le détail : la carte n'affiche alors que le total. |
| `alerts` | liste | Les limites atteintes à 80 % (`reads`, `writes`, `deletes`, `storage`) et `cost` au-delà de 0,50 €. Une alerte n'est envoyée qu'une fois par jour. |
| `checkedAt` | timestamp | L'heure du relevé. |
| `error` | string | `monitoring` quand Monitoring n'a pas pu être lu (rôle « Lecteur Monitoring » manquant, API éteinte, requête refusée : voir `errorDetail`). Les autres champs manquent alors. Un jour en échec est relu toutes les 3 heures. |
| `errorDetail` | string | Avec `error` : ce que Google a répondu (code et message, 300 signes au plus), affiché sous le message de la carte « Consommation ». |

Ces documents sont petits (un par jour) et ne contiennent rien sur la famille.

## Comptes du voyage (PRD rév. 193, récit 16 bis)

**Retiré de l'appli le 01/12/2026** (comptes d'un voyage et d'un événement : la famille passe par Tricount). Plus aucun écran ni notification du soir. Le code de l'appli et l'historique écrit par le serveur (`onExpenseWritten`) sont retirés depuis le 21/12/2026 (VOY-3). Les collections ci-dessous restent telles quelles, avec les dépenses déjà saisies, **en lecture seule** : les règles refusent toute écriture. Elles sont toujours effacées avec leur voyage ou leur événement. La suite décrit les documents tels qu'ils ont été écrits.

Une brique commune : un carnet appartient à un contexte (un voyage aujourd'hui, un événement plus
tard). Il est rangé hors de `trips/` et supprimé avec son voyage (`onTripDeletedAccounts`). Seuls
les adultes participants le lisent. Les montants sont en centimes d'euro entiers.

### `expenseBooks/{containerType}_{containerId}`

`containerType` (`trip` ou `event`), `containerId`, `creatorId` (le créateur du voyage ou l'auteur
de l'événement, qui change les parts, corrige tout et clôture), `shares` (foyer → nombre de parts : la somme des parts de ses membres), `memberShares`
(membre → parts, de 0 à 10 par demi-part, 1 par personne par défaut, enfants compris ; absent d'un
carnet ouvert avant les parts par personne tant que le créateur ne les a pas enregistrées), `closed`, `createdAt`, `updatedAt`. Ouvert par le premier adulte participant qui affiche les comptes.

Les comptes d'un événement (PRODUIT-57, un week-end ou un repas) : partagés par ceux qui ont
répondu « Je viens » (`rsvps/{memberId}.status == 'yes'`) et par l'auteur ; « Peut-être » ne compte
pas. Seuls les adultes parmi eux les lisent. Le
livre est supprimé avec l'événement (`onEventDeletedAccounts`).

### `expenseBooks/{bookId}/expenses/{expenseId}`

`title`, `amountCents` (en euros), `date` (`AAAA-MM-JJ`), `payerId`, `payerHouseholdId`, `category`
(`lodging`, `transport`, `groceries`, `restaurant`, `activity`, `other`), `mode` (`shares`, `equal`,
`amounts`), `householdIds`, `amounts` (foyer → centimes, en mode `amounts` seulement), `currency`,
`originalCents`, `rate` (euros pour une unité, tapé à la main ; 1 en euros), `authorId`,
`authorName`, `createdAt`, `updatedAt`.

### `expenseBooks/{bookId}/expenses/{expenseId}/history/{entryId}`

Écrit par le serveur seul à chaque changement, jusqu'au 21/12/2026 : `action` (`created`, `edited`,
`deleted`), `byId`, `byName`, `title`, `amountCents`, `changed` (les champs modifiés), `at`.

### `expenseBooks/{bookId}/settlements/{settlementId}`

« C'est remboursé », coché par un adulte du foyer qui reçoit : `fromHouseholdId`, `toHouseholdId`,
`amountCents`, `confirmedBy`, `confirmedByName`, `createdAt`.

### `expenseNotices/{bookId}`

La marque de la notification du jour des comptes, retirée le 01/12/2026 : `day` (AAAA-MM-JJ à Paris)
et `at`. Plus rien ne l'écrit ; aucune règle ne l'ouvre aux membres.

## Pensez à moi (PRD, récit 43), retiré le 19/11 (PRODUIT-136)

Plus d'écran, plus d'entrée dans le « + » de l'Accueil, plus de ligne dans Administration > Modules, plus de canal de notification (l'appli supprime le canal `thinkOfMe` du téléphone). Une clé `features.thinkOfMe` restée dans `config/app` est simplement ignorée. Côté serveur, `birthdayGiftReminders` ne lance plus de moment et rien n'est plus envoyé ; `onMomentCheerWritten` reste exporté sans rien faire, car « Publier Firebase » déploie sans `--force`.

Les données restent en base, sans effacement : `moments/{id}` (`forMemberId`, `authorId`, `authorName`, `title`, `day`, `status`, `createdAt`, `startedAt`) et `momentCheers/{momentId}-{authorId}` (`momentId`, `forMemberId`, `authorId`, `authorName`, `text`, `createdAt`). Les règles les ferment à toute écriture nouvelle : elles se lisent comme avant (un moment `pending` seulement par l'ado, l'auteur et les adultes responsables) et se suppriment par leur auteur (ou le membre du moment). Un moment supprimé emporte ses encouragements (`onMomentDeleted`), et `onMemberWritten` supprime ceux d'un membre supprimé.

## La bienvenue (PRD, récit 43)

### `welcomes/{memberId}`

`at` (date). Écrit seulement par les fonctions, illisible par l'appli. Il marque qu'une bienvenue a été donnée, pour qu'elle ne parte qu'une fois.

À la première connexion d'un membre (son `uid` passe de vide à rempli, `onMemberSignedIn`), si le module `welcome` est allumé, la famille qui a l'appli reçoit « Camille vient d'arriver », « Dis-lui bonjour ! » (canal `welcome`, donnée `welcomeOf` : l'appli ouvre la fiche). Rien ne part pour un membre sans foyer, ni pour un membre du foyer de test (`households/{id}.isTest == true`, lu par `functions/src/testHousehold.ts`). Si le module est éteint, rien n'est marqué : la bienvenue n'est pas perdue, mais elle ne partira qu'à une nouvelle première connexion. Quand un membre est supprimé, `onMemberWritten` supprime aussi son `welcomes/{memberId}`.

## « Qui est-ce ? » (PRD, récits 43 et 131)

Module `whoIsIt`. Un membre publie une vieille photo scannée ; la famille devine qui est dessus et en quelle année. v2 (récit 131) : tout se dévoile à une date choisie par l'auteur, à 18 h. Avant, personne ne voit la réponse ni les devinettes des autres : seulement qui a répondu. L'auteur non plus, sauf sur une photo à repères (30/12), où il lit les devinettes pour les valider. Pas de score. « Ne plus me montrer » se garde sur le téléphone, comme pour « Il y a un an ».

### `whoIsIt/{postId}`

`authorId`, `authorName`, `hint` (0 à 140 caractères, par exemple « Un mariage, au printemps »), `createdAt` (heure du serveur), `revealAt` (la date du dévoilement : maintenant ou plus tard, 31 jours au plus ; l'appli propose 18 h), `revealEarly` (booléen, vrai par défaut : dévoilé dès que tous les membres ayant l'appli, auteur à part, ont répondu). Écrits par le serveur seulement : `guessers` (les membres qui ont répondu, triés, jamais ce qu'ils ont répondu) et `revealedAt` (la famille a été prévenue). Une photo sans `revealAt` (publiée avant la v2) compte comme dévoilée.

`faces` (30/12, facultatif) : 1 à 20 repères posés sur les visages, `[{ x, y }]` en fraction (0 à 1) de la photo entière, dans l'ordre de leurs numéros. Écrits à la publication, jamais changés ensuite. Leur présence veut aussi dire que l'auteur valide les réponses, donc qu'il les lit dès qu'elles arrivent. Une photo sans repère garde sa promesse : réponses secrètes jusqu'au dévoilement, même pour son auteur.

Lu par toute la famille. Son auteur corrige `hint` à tout moment, avant comme après le dévoilement (23/12), jamais la photo : les devinettes portent sur elle. Il change aussi `revealAt` (« Dévoiler maintenant » : l'heure du serveur ; repousser : 31 jours au plus) et `revealEarly`, tant qu'elle n'est pas dévoilée. Supprimé comme une publication : son auteur, un adulte qui s'occupe de l'enfant auteur (adulte responsable ou chef de son foyer), l'admin principal ; `onWhoIsItDeleted` supprime alors la réponse, les devinettes et les fichiers.

Au dévoilement, une seule notification à toute la famille, auteur compris (« Les réponses de la photo de Lou sont là », canal `souvenirs`, donnée `gazetteThreadId` = `whoisit:{postId}`), avec les réglages et le calme de la nuit (22 h à 8 h : elle part à 8 h). Trois chemins, une seule notification (`revealedAt`, `functions/src/whoIsItReveal.ts`) : la date passée (tâche `arrivalReminder` des 30 minutes, pas de tâche planifiée à elle), « Dévoiler maintenant » (`onWhoIsItUpdated`), la dernière réponse attendue (`onWhoIsItGuessWritten`, qui tient aussi `guessers`) ou, sur une photo à repères, le dernier jugement de l'auteur (`onWhoIsItAnswerWritten`) : le dévoilement en avance attend que tous aient répondu et que tout soit jugé. À la date, tout se dévoile, jugé ou non. Quand tous ont répondu à une photo à repères et qu'il ne manque que ce jugement, l'auteur seul reçoit une notification, une fois par photo (« Tout le monde a répondu. À toi de valider les réponses. », même canal et même donnée ; `judgeAskedAt`, écrit par le serveur). Une photo d'avant la v2 ne prévient personne.

Dans la gazette, la tuile est à `createdAt`, puis à `revealAt` une fois dévoilée (01/01) : la même tuile remonte une fois, à la date prévue ou en avance. L'appli lit pour cela les photos dont `revealAt` tombe dans la période affichée, même publiées bien avant.

La photo est dans Storage à `whoIsIt/{authorId}/{postId}/photo.jpg` (512 Ko au plus) avec `photo-thumb.jpg` (64 Ko). L'auteur l'envoie avant la publication ; un dossier ne peut jamais servir au billet de quelqu'un d'autre.

### `whoIsIt/{postId}/answer/main`

`who` (1 à 80 caractères), `year` (entier de 1850 à 2100, ou null si on ne sait pas), `personId` facultatif : une personne de l'arbre (un membre ou un proche, récit 40). Sur une photo à repères : `names` (un nom par visage, 80 caractères au plus, vide quand l'auteur ne le connaît pas) et `people` (la personne choisie dans la liste, vide pour un texte libre), autant que de `faces` et dans leur ordre ; `who` garde un résumé en 80 caractères pour les anciennes applis. Les règles refusent une réponse sans `names` sur une photo à repères : une ancienne appli ne peut pas effacer les noms. Écrit par l'auteur, qui peut le corriger à tout moment, même une fois dévoilé. Lu par l'auteur, et par toute la famille une fois dévoilé.

### `whoIsIt/{postId}/answer/verdicts`

Photos à repères seulement. `{ verdicts: { "0": { "p:kin1": true, "t:la maman de paul": false } } }` : pour chaque visage (son rang à partir de 0), ce que l'auteur a jugé juste ou faux. La clé est `p:{personId}` pour une personne choisie dans la liste, sinon `t:{texte}` sans accents, en minuscules, chaque suite d'autres signes que `a-z0-9` remplacée par une espace (le texte tel quel s'il n'en reste rien) : `saidKey` dans `whoIsItReveal.ts` et dans `WhoIsItReview.kt`, avec les mêmes exemples dans leurs tests. Un jugement vaut donc pour tous ceux qui ont dit la même chose, et une réponse changée est à juger de nouveau. La clé `?` marque un visage que l'auteur ne connaissait pas : `true` quand il a retenu le nom d'une réponse (« Trouvé grâce à… »), `false` pour « Personne ne sait ». Sans jugement écrit, l'appli propose juste ou faux quand les deux noms viennent de la liste ; « Valider les réponses » écrit tout, propositions comprises, et c'est ce que le dévoilement en avance attend. À la date, ce qui n'a ni jugement ni proposition porte « À valider ». Écrit par l'auteur seul, à tout moment. Lu comme la réponse : par l'auteur seul jusqu'au dévoilement, même celui qui a répondu ne le voit pas avant.

Albums : « Voir les noms » sur une photo de « Qui est-ce ? » lit `faces` et `answer/main` par le `sourcePath` de sa ligne `albumPhotos` ; les noms ne sont pas recopiés dans l'index.

### `whoIsIt/{postId}/guesses/{memberId}`

`who` (0 à 80 caractères, vide pour « Je ne sais pas »), `year` (entier ou null), `name` (le prénom de celui qui devine), `createdAt` (l'heure de la dernière écriture). Sur une photo à repères, aussi `names` et `people`, comme dans la réponse (vide pour « Je ne connais pas ») ; une ancienne appli n'envoie que `who`, accepté et jamais à juger. Une par membre, à son nom ; l'auteur ne devine pas sa propre photo. Chacun lit la sienne et la change jusqu'au dévoilement ; celles des autres se lisent une fois dévoilé (dès leur arrivée pour l'auteur d'une photo à repères). Après, plus de nouvelle devinette. Une photo d'avant la v2 garde l'ancienne règle : une devinette, jamais changée.

## L'histoire sans fin (PRD, récits 158, 158 bis et 158 ter ; concours de fins du 21/12)

Module `tales`. La famille écrit une histoire une phrase à la fois ; chacun ne voit que les deux dernières phrases, sans leurs auteurs. À 30 phrases ou le 7e jour, chacun écrit une fin, puis la famille vote en secret pour la meilleure (concours de fins, spec `produit/histoire-fin/spec-concours-de-fins.md`). Une seule histoire en cours par famille, jusqu'au dévoilement. Tout passe par la fonction appelable `tale` (`functions/src/tales.ts`) : aucun téléphone n'écrit ces documents, et les phrases cachées, les fins et les votes ne quittent jamais le serveur avec leurs auteurs. Rien dans Quoi de neuf.

### `tales/{taleId}` (lecture : membres ; écriture : serveur seul)
- Le déroulé : `status` = `open` (on écrit) → `ending` (on écrit la fin) → `voting` (on vote) → `revealed`. Dates prévues, avancées quand un temps arrive plus tôt : `endingAt` (9 h à Paris, 7 jours après le jour du lancement), `votingAt` (9 h le lendemain de l'ouverture des fins), `revealAt` (9 h le lendemain de l'ouverture du vote). Une histoire lancée avant le 21/12 n'a que `revealAt` (son 7e jour) : il sert d'`endingAt`. `warned: true` une fois « L'histoire sans fin touche à sa fin » envoyée (27e phrase ou 9 h la veille du 7e jour).
- En cours : `{ count, last, recent, startedAt, updatedAt }` : le nombre de phrases, la dernière phrase et les deux dernières (`recent`, la plus ancienne d'abord ; trois sur une histoire écrite avant le 21/12, le téléphone n'en garde que deux ; absent sur une histoire en cours avant le 20/12 jusqu'à sa prochaine phrase : le téléphone montre alors `last`), sans auteur. Dans la gazette, la tuile remonte à chaque nouvelle phrase (`updatedAt` tant que `status` = `open`), puis à l'ouverture des fins (`endingAt`) et du vote (`votingAt`) ; une fin écrite ou une voix ne la déplace pas.
- On écrit la fin : `endsCount`, le nombre de fins écrites.
- On vote : `ends: [{ key, text }]`, les fins sans auteur, dans un ordre mélangé par le serveur (le téléphone les mélange encore pour son membre).
- Dévoilée : `status: 'revealed'`, `revealedAt`, `lines: [{ text, authorId, authorName, byId?, byName?, hidden? }]` (`authorId` = pour qui la phrase compte ; `byId` = le parent qui a écrit pour un enfant sans appli ; `hidden: true` = masquée par l'admin principal, sans texte ni auteur), `starterId`, `starterName`, `authorCount` (auteurs des phrases et de toutes les fins, choisie ou non), `end?` (la fin choisie par la famille) et `otherEnds?` (les autres, mélangées), chacune `{ text, authorId, authorName, byId?, byName? }`. Aucun nombre de voix, nulle part.
- Remise dans la gazette (158 bis, une fois) : `souvenirAt`, `souvenirById`, `souvenirByName`. La gazette lit les histoires remises depuis sa fenêtre (`souvenirAt >= since`, tuile verte X, même fil `tale:{id}`) ; le menu de Tout Familia lit les 60 dernières histoires.

### `tales/{taleId}/mine/{memberId}` (lecture : ce membre seul ; écriture : serveur seul)
`{ started?, lastAt?, skipped?, skippedEnd?, skippedVote?, end?, endKey?, vote?, kids? }` : « Tu l'as lancée », la place de sa dernière phrase, « Pas cette fois » de Ma journée pour chaque temps (écrire la suite, la fin, voter), « Ta fin » et sa clé, « Ton vote » (la clé d'une fin de `ends`), et pour chaque enfant sans appli dont il écrit les fins : `kids.{childId} = { end?, endKey?, vote? }` (écrit chez chacun de ses parents). À la révélation, `end`, `endKey`, `vote` et `kids` sont effacés de toutes les fiches (audit sécurité F1). L'attente se calcule sur le téléphone : il manque `2` phrases si `lastAt == count`, `1` si `lastAt == count - 1`, sinon on peut écrire.

### `taleLines/{taleId}` (lu par personne)
`{ starterId, lines: [{ text, authorId, byId? }] }` : les phrases cachées.

### `taleEnds/{taleId}` (lu par personne)
`{ ends: { [authorId]: { text, key, byId? } }, votes: { [voterId]: key } }` : les fins et les votes. Effacé au dévoilement : personne ne garde qui a voté pour quoi.

### `taleLock/open` (lu par personne)
`{ taleId, at }` : la dernière histoire commencée. Chaque `start` lit ce document dans sa transaction : deux débuts au même instant se heurtent dessus, le second voit le premier et reçoit `open` (une requête vide lue en transaction ne verrouille rien).

### La fonction `tale`
Entrée `{ familyId, action, … }` ; l'appelant doit être membre de la famille (son adresse Google vérifiée dans ses `memberEmails`), ou l'admin principal pour ce qui lui revient.
- `start { text }` : première phrase (1 à 200 caractères, retours à la ligne remplacés par une espace). Refus `open` si une histoire n'est pas encore dévoilée.
- `write { taleId, text, seen, forId? }` : `seen` = le nombre de phrases affiché ; s'il a changé, refus `moved` avec `count` et `last` (écriture simultanée). Refus `wait` avec `missing` si l'auteur est l'un des deux derniers (158 ter). `forId` : un enfant sans appli dont l'appelant est parent ou chef de foyer. À la 27e phrase, on prévient ; à la 30e, on écrit la fin.
- `writeEnd { taleId, text, forId? }` : sa fin (ou celle de son enfant sans appli), 1 à 200 caractères, modifiable tant que le vote n'est pas ouvert. Dès que chaque membre avec l'appli et chaque enfant sans appli qui a un parent en a une, le vote s'ouvre tout de suite.
- `vote { taleId, key, forId? }` : une voix par membre (le parent vote aussi pour son enfant sans appli), modifiable ; refus `own` pour sa propre fin. Dès que tous ont voté, l'histoire se dévoile.
- `skipToEnd { taleId }` : « Passer à la fin », l'admin principal seul, dès 2 phrases (sinon `tooShort`) : on écrit la fin tout de suite, sans la notification de la veille. `reveal` (envoyé par une appli plus ancienne) fait la même chose. Celui qui a lancé l'histoire n'a plus de bouton à part.
- `skip { taleId }` : « Pas cette fois » du temps en cours.
- `bringBack { taleId }` : remise dans la gazette, une fois (`already` ensuite), sans notification.
- `hide { taleId, index }` : l'admin principal masque une phrase d'une histoire dévoilée.

Réponse `{ ok: true, taleId }` ou `{ ok: false, reason }`. Cinq notifications au plus, comme les tuiles de la gazette (`gazetteTileNotices`, fil `tale:{taleId}`, toutes sous « Calme la nuit ») : « L'histoire sans fin commence » (toute la famille avec l'appli, sauf celui qui l'a lancée), « L'histoire sans fin touche à sa fin », « À toi d'écrire la fin », « Choisis la meilleure fin » et « L'histoire sans fin est prête » (toute la famille). Le passage des 30 minutes (`arrivalReminder`) fait avancer l'histoire dont l'heure est venue : on prévient la veille du 7e jour, on écrit la fin le 7e jour (une histoire d'une seule phrase disparaît alors sans bruit), le vote 24 h plus tard, le dévoilement 24 h après. Aucune fin : dévoilement sans fin ; une seule fin : choisie sans vote, dévoilement tout de suite ; égalité ou aucun vote : tirage au sort, rien ne le signale. J'aime et commentaires (`gazetteThreads/tale:{taleId}`) seulement une fois dévoilée.

## Le planning dans mon agenda (PRD, récit 49)

Module `calendarFeed`, éteint par défaut. Interrupteur éteint : seul l'admin principal a son lien qui marche.

### `calendarFeeds/{memberId}`

`token` (texte, 43 caractères `A-Z a-z 0-9 _ -`, 32 octets tirés au hasard par l'appli), `updatedAt` (heure du serveur). Seul ce membre, adulte, le lit et l'écrit ; un enfant n'en a pas. L'admin principal peut le supprimer, ce qui coupe le lien. Écrire un nouveau `token` coupe l'ancien lien. Le document part avec le membre (`onMemberWritten`).

La fonction HTTP `calendarFeed` (europe-west1, GET `?t=<token>`) cherche le document dont le `token` est celui-là, à la racine puis dans chaque `families/{fid}/calendarFeeds` (le flux ne contient alors que les événements de cette famille), vérifie que le membre existe encore et qu'il est adulte, puis sert les événements du planning qui le concernent, comme sur son Accueil (`concerns` de `logic.ts`), d'un mois avant à un an après aujourd'hui, en `text/calendar`. Jamais une occasion de cadeau ni une réservation. Lien inconnu : 404.

## On y va ensemble (PRD, récit 52)

Module `carpool`, éteint par défaut. Notifications sur le canal `events` (« Planning »), toutes directes (`direct: true`) : un toucher ouvre l'événement.

### `events/{eventId}/rides/{driverId}`

La voiture d'un adulte qui a répondu « Je viens » : `seats` (1 à 8), `from` (ville de départ, 40 caractères au plus, ou null), `leaveAt` (« HH:MM » ou null), `passengers` (ids de membres, jamais plus que `seats`, sans doublon), `createdAt`, `updatedAt`. Aucune position. Chacun monte ou descend pour lui ou pour un enfant dont il est responsable, une personne à la fois. Le conducteur change le reste et fait descendre qui il veut. Le conducteur ou ceux qui gèrent l'événement retirent la voiture.

### `events/{eventId}/rideNeeds/{memberId}`

« J'ai besoin d'une place » : `askedBy`, `updatedAt`. Effacé par le serveur quand ce membre monte dans une voiture.

Côté serveur : `onRideWritten` prévient le conducteur de qui monte ou descend (avec les places restantes), et les passagers quand la voiture est retirée ou que le conducteur les fait descendre (un enfant sans l'appli, par ses adultes). « Je ne viens plus » (`onRsvpWritten`) retire la voiture du membre, le fait descendre de celle où il était, et efface sa demande. Le rappel de la veille ajoute « Tu emmènes A et B », « Tu pars avec C » ou « Noé part avec C ». Monter dans une voiture fait descendre de toute autre voiture du même événement. Un membre qui quitte la famille sort des voitures des événements à venir. Supprimer l'événement supprime ses voitures et ses demandes, sans autre notification que celle de la suppression.

## Mes rappels (PRD rév. 248, récit 56)

Derrière l'interrupteur `myReminders`, éteint par défaut. Interrupteur éteint, seul l'admin principal reçoit ses rappels.

- `members/{memberId}/reminders/{eventId}` : `{ eventId, offsets, updatedAt }`, le choix d'un événement. Une liste `offsets` vide veut dire « pas de rappel », même si la série ou les rappels par défaut en ont.
- `members/{memberId}/reminders/series-{seriesId}` : `{ seriesId, offsets, updatedAt }`, valable pour toutes les fois d'une série. Le choix d'un événement passe avant celui de sa série.
- `members/{memberId}/settings/notifications.defaultReminders` : les rappels donnés aux événements où le membre a répondu « Je viens », quand il n'a rien choisi d'autre.
- `offsets` : `h1` (1 h avant), `h3` (3 h avant), `morning` (le matin à 8 h), `d2` (2 jours avant), `w1` (1 semaine avant). Un événement « Journée » n'a ni `h1` ni `h3`, et ses autres rappels sonnent à 8 h.
- Privé : seul le membre lit ou écrit ses rappels, même pas l'admin principal en « Voir comme ».
- `arrivalReminder` les envoie toutes les 30 minutes sur le canal `reminders`, avec `direct: true` et par `deliver()`. Avec les heures calmes, « 2 jours avant » et « 1 semaine avant » attendent 8 h ; « 1 h avant », « 3 h avant » et « le matin » gardent leur heure. Il n'y a aucune nouvelle tâche planifiée.
- `remindersSent/{membre_événement_rappel_date+heure}`, fermé à l'appli : chaque rappel part une seule fois. Un changement d'heure en fait un nouveau. Le TTL `expireAt` l'efface deux jours après l'événement.
- Un événement supprimé emporte ses rappels.

## La gazette : J'aime et commentaires des cartes (PRD, récits 115 et 116)

### `gazetteThreads/{threadId}`
Une carte de la gazette, par sa clé : la clé de la `FeedCard` où « / » devient « : » (`post:p1`, `help:r1`, `wishes:m3:2026-11-25`, `album:trips:t1:2026-11-20`, `film:t1:f1`). Le document naît au premier J'aime ou au premier commentaire.
- `reactions` : `{ memberId: '❤️' | '😂' | '👏' | '😮' | '😢' | '🎉' }` (six réactions depuis le 04/12), chacun écrit, change ou retire seulement la sienne. Les règles acceptent encore `'💛'` et `'🔥'` d'avant, que l'appli lit comme `'❤️'` (pas de réécriture de la base) ; une réaction compte comme un J'aime partout.
- `commentCount`, `last` (les 2 derniers commentaires : `id`, `authorId`, `authorName`, `text` coupé à 200 caractères, `createdAt`) : tenus par le serveur seul (`onGazetteCommentWritten`, `onGazetteCommentRemoved`).
- `commenterIds` (récit 157, « déjà commenté ») : les ids de ceux qui ont écrit au moins un commentaire, triés, chacun une fois ; tenu par le serveur seul. Pour une carte dont les commentaires vivent ailleurs (`event:{id}` → `events/{id}/comments`, `recipe:{id}` → `recipes/{id}/comments`), c'est le seul champ du fil écrit par le serveur (`onEventCommentCreated`, `onEventCommentRemoved`, `onRecipeCommentWritten`). Les anciens fils sont rattrapés une fois par « Publier Firebase » (`functions/scripts/commenter-ids.mjs`).
- Lecture : qui voit la carte. Toute la famille (une publication seulement tant qu'elle existe), sauf un coup de main (`viewerIds` de la demande, et l'admin principal ; `poll:{pollId}` pour un coup de main demandé par sondage, récit 129 bis : `viewerIds` du sondage, et l'admin principal), les photos et le film d'un voyage (`readerIds` du voyage), et les envies d'un membre, jamais lues par ce membre. Un autre type de carte est refusé.
- Les événements et les recettes gardent leurs propres commentaires : leur fil ne prend que des J'aime. Les mots d'étape (cœurs et commentaires à eux) et les anciennes bonnes nouvelles (retirées au lot 2) n'ont pas de fil.
- Une chose supprimée emporte les fils de ses cartes (`deleteGazetteThreadsOfThing`) : un événement (sa carte et son album), une recette, un coup de main (par sondage aussi, `onPollDeleted`), un bon plan, un voyage (son album et ses films), un film, une publication.
- Un membre retiré emporte ses commentaires, ses J'aime et les fils des cartes qui parlent de lui, ses envies et son anniversaire (`deleteSharedBy`).

### `gazetteThreads/{threadId}/comments/{commentId}`
`text` (1 à 500 caractères), `authorId`, `authorName`, `createdAt`, `mentionIds` (facultatif, 20 au plus), `editedAt` après une modification. Un enfant avec l'appli commente sans validation. Son auteur modifie le texte ; son auteur, un adulte responsable de l'auteur et l'admin principal le retirent.

### `gazettePosts/{postId}` (récits 117, 119 et 121)
Une publication de « ＋ Publier » : `authorId`, `authorName`, `text` (1 000 caractères au plus), `photoIds` (20 au plus, fichiers `gazettePosts/{authorId}/{postId}/{photoId}.jpg` et `-thumb.jpg` dans Storage, 512 Ko et 64 Ko au plus), `videoIds` (facultatif, récit 120 : 2 au plus, chacune comptée comme une photo dans les 20 ; fichiers `{videoId}.mp4`, 20 Mo au plus, et `{videoId}-thumb.jpg`, 64 Ko au plus, dans le même dossier, envoyés après le document et repris après une coupure ; jamais modifiés ensuite), `mentionIds` (20 au plus, jamais l'auteur), `createdAt`, et `editedAt` après une modification (« modifié »). Un mot, des photos, une vidéo, une position, ou plusieurs à la fois. La suppression efface aussi les vidéos et leurs vignettes (`onGazettePostDeleted`).
- « 📍 Dire où je suis » (récit 117) : `loc` {`label` (la ville, 80 caractères au plus), `lat`, `lng`} et `locLive: true`, toujours ensemble à la création. La position se voit 2 h. « Arrêter » (l'auteur, un adulte responsable, le chef de foyer de l'enfant ou l'admin principal) garde seulement `loc.label` et retire `locLive`. Après 2 h, `clearEndedPostPlaces` (appelée par `arrivalReminder`, toutes les 30 min) fait de même ; l'appli cache le point dès les 2 h passées.
- « 📅 Événement » (Albums v2, Q1) : `eventId` facultatif, posé seulement à la création, jamais modifié. Un événement des 7 derniers jours, pas réservé à quelques membres (`isAlbumMoveTarget`). Les photos de la publication vont alors dans l'album `events:{eventId}` au lieu des Moments du mois (`postLines`, `albumIndex.ts`) ; si l'album est supprimé, elles reviennent dans les Moments (`originKey`).
- Lecture : toute la famille. Un enfant avec l'appli publie sans validation.
- Modifier : son auteur seul, le texte et les mentions, jamais les photos.
- Supprimer (récit 121, avec confirmation) : son auteur, un adulte responsable de son auteur, le chef de foyer d'un enfant (règle du 25/11, comme les photos d'album : `caresFor`), l'admin principal. Les commentaires de la gazette suivent la même règle. `onGazettePostDeleted` retire ses photos et miniatures, et son fil `gazetteThreads/post:{postId}` avec ses J'aime et commentaires. Un membre retiré emporte ses publications (`deleteSharedBy`).
- Les photos de plus de 2 ans (PRD 119 d) seront effacées par une tâche planifiée existante, avant novembre 2028.
- Notifications (PR 7 du brief, `gazetteNotices.ts`) : une publication prévient les membres qu'elle nomme, une modification seulement ceux qu'elle nomme en plus (`onGazettePostCreated`, `onGazettePostUpdated`). Un commentaire d'une carte (`onGazetteCommentWritten`) prévient les membres nommés (« t'a nommé dans un commentaire »), l'auteur de la publication (« a commenté ta publication ») et ceux qui avaient déjà commenté (« a aussi commenté »). Jamais l'auteur du commentaire, jamais un enfant sans l'appli, jamais quelqu'un qui ne voit pas la carte (`gazetteThreadViewers`, le pendant de `seesThread`). Canal `comments`, étiquette `gazette:{fil}` (une notification remplace la précédente de la même carte), donnée `gazetteThreadId` (le toucher ouvre le détail de la carte). `deliver` garde la nuit de 22 h à 8 h, mentions comprises (`named`, récit 119), et 3 sonneries par heure au plus.
- Confidentialité (à reprendre le jour où l'appli aura une page dédiée) : « La ville de " Dire où je suis " est trouvée par le géocodeur du téléphone, qui reçoit ta position à ce moment. Le point reste visible 2 h, puis Familia n'en garde que le nom de la ville. »
- Tests : `firebase/tests/gazettePosts.test.mjs`, `firebase/tests/storage.test.mjs`, `firebase/functions/test/gazettePosts.test.ts`, `firebase/functions/test/gazetteNotices.test.ts`.

## Où est l'admin : lieu « avec les enfants » ou autre lieu (PRD, récit 135)

Une seule configuration pour la famille, réglée par l'admin principal dans Administration › Données. Le serveur (`functions/src/custody.ts`) lit l'agenda Google de garde toutes les 30 minutes (`arrivalReminder`) et aussitôt après un changement d'adresse, de titre ou un « Lire maintenant ». Un jour couvert par un événement « journée entière » du titre choisi = lieu `placeWith`, tout autre jour = `placeWithout`. Rien d'autre de l'agenda n'est gardé.

### `custody/config`
Lu par tous les membres, écrit par l'admin principal. `title` (titre des événements, 80 max), `placeWith` et `placeWithout` (60 max), `word` (mot de la bande du Planning, 30 max), `householdId` (foyer qui voit la bande d'office), `memberId` (le membre concerné), `requestedAt` (facultatif, `request.time` : « Lire maintenant »), `updatedAt` (`request.time`). Les enfants de la bande : profil enfant du foyer `householdId` dont `parentIds` contient `memberId`.

### `custody/secret`
`{ url, updatedAt }` exactement. L'adresse secrète iCal (`https://calendar.google.com/calendar/ical/….ics`). Écrite et supprimée par l'admin principal (« Retirer l'adresse »), lue par personne : seul le serveur la lit.

### `custody/days`
Écrit par le serveur seul, lu par tous les membres (les autres foyers le consultent sur la fiche). `days` (AAAA-MM-JJ de J-7 à J+180, jours `placeWith`), `hasUrl`, `readAt` (dernière lecture réussie, ou null), `found` (jours trouvés à partir d'aujourd'hui), `error` (phrase pour l'Administration, ou null ; les jours déjà lus restent en cas d'échec).

### `custody/override`
« Je suis à… » : `{ place: 'with' | 'without', day, updatedAt }` exactement, écrit par le seul membre `memberId`, supprimé par lui ou l'admin principal (« Revenir à l'agenda »). Ne vaut que si `day` est aujourd'hui à Paris ; à minuit l'agenda reprend.
