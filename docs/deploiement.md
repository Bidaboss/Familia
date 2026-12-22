# Déployer les règles et les Cloud Functions

Cette page sert à mettre en ligne la partie serveur de Familia. Il s'agit des règles de sécurité de Firestore et des Cloud Functions qui envoient les notifications (lot 8). Depuis la carte DEV-7, on publie avec le workflow GitHub « Publier Firebase », lancé à la main. Rien ne part en ligne sans toi.

## Ce qu'il faut une fois : la clé de publication

1. Le projet doit être en **offre Blaze**, car les Cloud Functions l'exigent.
2. Ouvre console.cloud.google.com sur le projet Familia, puis **IAM et administration** et **Comptes de service**. Touche **Créer un compte de service**.
   - Nom : `github-deploy`.
   - Rôles (bouton « Ajouter un autre rôle » entre chaque) : **Administrateur Firebase**, **Utilisateur du compte de service**, **Administrateur Cloud Scheduler**, **Administrateur Service Usage** (pour activer les services Google au premier lancement).
   - Touche **OK**.
3. Ouvre le compte `github-deploy`, onglet **Clés**, puis **Ajouter une clé**, **Créer une clé** et **JSON**. Un fichier se télécharge.
4. Dans GitHub, ouvre `Settings`, `Secrets and variables`, `Actions`, puis **New repository secret**. Le nom est `FIREBASE_SECRET_ACCOUNT`, et la valeur est le contenu complet du fichier.
5. Supprime ensuite le fichier de ton téléphone.

Cette clé peut modifier le projet Firebase. Elle ne va que dans ce secret GitHub, jamais dans le dépôt ni dans une discussion. Si elle fuit, supprime-la dans l'onglet **Clés** du compte et crée-en une autre.

## Une fois, au tout premier lancement

Ces étapes ont été faites pour le projet `familia-93286` le 14/11/2026. Il faut les refaire seulement sur un nouveau projet.

1. Active l'API de facturation : https://console.cloud.google.com/apis/library/cloudbilling.googleapis.com, puis **Activer**.
2. Dans **IAM**, puis **Accorder l'accès**, donne ces rôles aux comptes internes de Google (remplace `<numéro>` par le numéro du projet, visible dans les paramètres Firebase) :
   - `service-<numéro>@gcp-sa-pubsub.iam.gserviceaccount.com` : **Créateur de jetons du compte de service** ;
   - `<numéro>-compute@developer.gserviceaccount.com` : **Demandeur Cloud Run** et **Destinataire d'événements Eventarc**.
3. Au premier lancement, les fonctions liées à la base peuvent échouer avec « Permission denied while using the Eventarc Service Agent ». Google met quelques minutes à préparer ce service : relance simplement 5 minutes plus tard.

### Nettoyer les anciennes images des fonctions (une fois)

À chaque publication, Google range une image de chaque fonction dans Artifact Registry. Sans règle de nettoyage, les anciennes s'empilent et finissent par coûter (au-delà de 0,5 Go gratuit). Depuis le 03/12/2026, « Publier Firebase » règle lui-même une politique qui efface les images de plus d'un jour (`firebase functions:artifacts:setpolicy --location europe-west1 --days 1`, dernière étape du workflow). Il faut seulement donner une fois à `github-deploy` le droit de le faire :

1. Ouvre https://console.cloud.google.com/iam-admin/iam?project=familia-93286 (connecte-toi avec le compte Google du projet).
2. Dans la liste, trouve la ligne `github-deploy@familia-93286.iam.gserviceaccount.com`, puis touche le crayon (« Modifier le compte principal ») au bout de la ligne.
3. Touche **Ajouter un autre rôle**, tape `Artifact Registry` dans la case, puis choisis **Administrateur Artifact Registry**.
4. Touche **Enregistrer**.

À la publication suivante, l'étape « Clean up the old images of the functions » écrit « Successfully set up cleanup policy » (ou « A cleanup policy already exists » les fois d'après). Sans le rôle, elle affiche seulement un avertissement jaune : la publication, elle, est faite. Ensuite, l'avertissement « Unhandled error cleaning up build images » peut encore apparaître : il est sans effet, la politique s'en charge.

## Les tâches planifiées : 3, pas plus

Google Cloud Scheduler offre 3 tâches gratuites par compte de facturation, puis 0,10 $ par tâche et par mois. Depuis le 03/12/2026, Familia en a exactement 3 (`functions/src/index.ts`) :

- `arrivalReminder`, toutes les 15 minutes : les réactions groupées et les photos groupées des voyages, puis, à :00 et :30, tout ce qui tournait toutes les 30 minutes (rappels, résumé du jour, sondages, défis, garde…).
- `birthdayGiftReminders`, chaque jour à 10 h : anniversaires et surprises.
- `dayBeforeReminder`, chaque jour à 18 h : rappel de la veille, souvenirs, récap du dimanche.

Une nouvelle tâche périodique va dans l'une des trois, dans son propre `try/catch` pour qu'une erreur n'arrête pas les autres. Une fonction retirée du code est supprimée chez Google à la publication suivante (`--force`) : inutile de la laisser vide.

## Publier

Depuis la V1 (05/12/2026), **rien ne part tout seul après une fusion** : c'est toi qui publies, quand tu le décides. Le workflow « Publication automatique » existe encore mais ne fait plus rien, sauf si la variable de dépôt `PUBLICATION_AUTO` vaut `on` (pour le rallumer : **Settings**, **Secrets and variables**, **Actions**, onglet **Variables**, `PUBLICATION_AUTO` = `on`).

Toujours dans cet ordre : **d'abord Firebase, puis l'APK**. Une nouvelle version de l'appli peut avoir besoin d'une nouvelle règle ou d'une nouvelle fonction ; l'inverse n'arrive pas.

### Depuis le téléphone, pas à pas

1. La PR doit être fusionnée dans `main`, avec sa CI verte (elle a déjà testé les règles et les fonctions).
2. Ouvre `github.com/Bidaboss/Familia` dans Chrome (pas l'appli GitHub, qui ne lance pas les workflows). Si la page est trop petite, menu ⋮ de Chrome, coche **Version pour ordinateur**.
3. Touche l'onglet **Actions**. À gauche (ou dans le menu **All workflows**), choisis **Publier Firebase**.
4. Touche le bouton **Run workflow**, laisse la branche `main`, puis touche le bouton vert **Run workflow**.
5. Attends la coche verte, environ 5 à 10 minutes (rafraîchis la page). Si c'est une croix rouge, voir « Taille des règles Firestore » plus bas ; relancer 15 minutes plus tard suffit souvent.
6. Reviens dans **Actions**, choisis **APK de publication**, puis **Run workflow** sur `main`, et le bouton vert. Laisse la case **« Mise à jour obligatoire »** décochée : elle ne sert que si l'ancienne version ne peut vraiment plus marcher (on te le dira). Cochée, ceux qui n'ont pas mis à jour voient un écran qui leur demande de le faire avant tout.
7. Attends la coche verte, environ 8 minutes. Le nouvel APK est dans le stockage Firebase et chacun voit « Nouvelle version disponible » en ouvrant l'appli.

- Si la PR n'a touché que l'appli (rien sous `firebase/`), tu peux sauter les étapes 3 à 5. Si elle n'a touché que `firebase/`, tu peux sauter les étapes 6 et 7. Dans le doute, lance les deux : « Publier Firebase » sans changement ne casse rien, et « APK de publication » refuse poliment s'il n'y a rien de nouveau.
- Exception rare : une PR qui dit **[apk-d-abord]** demande l'ordre inverse (l'APK d'abord, puis Firebase), parce qu'une règle nouvelle bloquerait l'ancienne version de l'appli.

### Détails

- Les règles de Storage (`storage.rules`) partent avec le reste, vers le bucket par défaut `familia-93286.firebasestorage.app` (US-WEST1, Oregon, activé le 15/11/2026, vérifié dans la console le 17/11).
- Les fonctions tournent en **Europe (europe-west1)**. C'est réglé dans le code (`functions/src/index.ts`).
- Au premier déploiement, Firebase active lui-même les services nécessaires (Cloud Functions, Cloud Build, Cloud Scheduler pour le rappel de 18 h). S'il échoue en signalant une API pas encore activée, attends 2 minutes et relance.

## Taille des règles Firestore

Google refuse d'activer des règles trop grosses, sans le dire : « Publier Firebase » échoue alors avec un faux « 409, Release … cloud.firestore already exists » (29 et 30/11/2026). Le seuil n'est pas publié. Mesuré en jetons de code, commentaires exclus : 37 776 passaient, 37 913 étaient refusés. Les fonctions ne comptent qu'une fois.

- La CI mesure la taille (`scripts/taille-regles.mjs`) et échoue au-delà de 33 000 jetons, soit environ 4 900 sous le refus mesuré de Google (37 913). Le 03/12/2026 (carte AUDIT-1), les règles sont passées de 34 179 à environ 29 600 jetons en retirant les contrôles de forme. Le 11/12/2026 (carte AUDIT-14), de 30 933 à 30 215 en factorisant les motifs répétés, et le plafond est passé de 31 000 à 33 000.
- **Ce que vérifient les règles :** les droits (qui lit, qui écrit, foyer, enfants, auteur, champs qu'un autre ne peut pas changer, dates du serveur avec `isNow`), les limites qui protègent le coût (longueur des textes, taille des listes, nombre de photos) et la sécurité des liens et chemins (`https://`, chemins de photos). **Ce qu'elles ne vérifient plus :** le type des champs ordinaires (`is string`, `is int`…), les textes non vides, les formats d'heure, de pays ou de devise, les bornes des nombres sans effet sur les droits ni le coût (prix, coordonnées, durées), et la liste exacte des champs des documents sans champ réservé au serveur. L'appli écrit toujours des documents bien formés ; une nouvelle règle n'ajoute pas ces contrôles.
- Garder `onlyKeys` (ou `exactKeys`) quand un document porte un champ que seul le serveur écrit (totaux, notes, dates de traitement) : sinon un téléphone pourrait le remplir.
- Avant d'ajouter des règles, réutiliser les formes courtes en tête de `firestore.rules` : `nd()`, `onlyKeys`, `exactKeys`, `only`, `hasExactly`, `changedOnly`, `isNow`, `same`, `byMe`, `wasByMe`, `myName`, et pour lire un document de la famille `fp`, `fhas`, `fdoc` (chemin sous `fd()`), `mdoc`, `mhas` (fiche d'un membre), `me()`, `tripOf`, `guestOf`. Une règle d'invité d'un voyage reste sur sa propre ligne `allow read: if guestOf(tripId);`, jamais jointe à la règle des membres par `||`. Attention : chaque appel de fonction compte dans la limite de 1 000 expressions évaluées par écriture (un lot compris) ; les règles les plus chargées (fiche d'un membre, story du jour) en sont proches, donc ne pas envelopper `me()` ni les contrôles de ces règles dans une fonction de plus. Si la limite approche, factoriser un motif répété dans une fonction.
- La publication compacte les règles (sans commentaires ni indentation, `scripts/compacter-regles.mjs`), et la CI les teste sous cette forme.
- Si la publication échoue encore, le journal affiche la vraie réponse de Google (`scripts/diagnostic-release.mjs`). Attention : ce script redemande vraiment l'activation, mais seulement pour un ruleset identique aux règles compactées de ce main. Quand ces règles sont en ligne, les essais suivants publient le reste (index, storage, fonctions, hébergement) sans elles.
- Google refuse aussi par intermittence (503 sur les règles, 429 de quota sur les fonctions, 30/11/2026) : la publication fait 6 essais espacés de 2 minutes.
- **Un run rouge peut laisser les nouvelles règles en ligne avec les anciennes fonctions.** Pour régler ça, relance « Publier Firebase » depuis main (onglet Actions, « Run workflow ») une fois Google calmé, par exemple 15 minutes plus tard.

## Contrôle de la prod (AUDIT-16)

À la fin de « Publier Firebase », l'étape **Check the photos in production** lit de vraies photos de la prod avec le compte d'un membre du **foyer de test**, comme le ferait un téléphone : une photo de la gazette d'un autre membre, la couverture et une photo d'album d'un voyage qu'il suit, la photo de profil d'un autre membre (attendues lisibles), et une photo du carnet cadeaux d'un autre membre (attendue **refusée**). Le 06/12 et le 07/12, des règles Storage étaient passées par l'émulateur puis avaient cassé l'affichage en vrai.

- **Coche verte** : « Contrôle de la prod : N lecture(s) conformes ».
- **Croix rouge** : une ligne « ÉCHEC » dit quelle lecture a changé. Remets `firebase/storage.rules` (ou `firestore.rules`) de la publication précédente (onglet **Code**, le fichier, **History**, version d'avant), fusionne, puis relance « Publier Firebase ».
- **Avertissement jaune** « Contrôle de la prod non fait » : le secret manque, ou Google a refusé de préparer le compte de test. La publication est faite quand même.

Le compte de test n'a pas de mot de passe : le compte de service de la publication le crée (adresse marquée vérifiée) et s'y connecte lui-même. Il ne lit que ce qu'un membre de ce foyer peut lire, et le script refuse toute adresse qui n'est pas celle d'un membre du foyer de test. Le journal n'affiche aucun nom.

### Le mettre en place, une seule fois (depuis le téléphone)

Attends d'abord que tous les téléphones aient la version qui cache le foyer de test (Administration, « Versions de l'appli ») : une appli plus ancienne le montrerait. L'ordre compte : une fois le foyer marqué, l'appli ne le montre plus, donc on crée tout avant de le marquer.

1. **Le foyer et le membre de test.** Dans l'appli, Administration, Famille, **Ajouter un foyer**, par exemple « Essais ». Ajoute ensuite un adulte dans ce foyer, par exemple « Contrôle », avec une adresse inventée qui n'est pas un vrai compte Google, par exemple `controle.familia@example.com`. Personne ne se connectera avec. Ajoute-le comme suiveur d'un voyage qui a des photos : sans ça, les deux lectures de voyage sont sautées.
2. **Le cacher, tout de suite après.** Ouvre console.firebase.google.com dans Chrome, projet Familia, puis **Firestore Database**, collection `households`. Touche le foyer de l'étape 1, puis **Ajouter un champ** : nom `isTest`, type **boolean**, valeur **true**, **Enregistrer**. **Attendu :** le foyer et son membre disparaissent de l'appli ; il reste une ligne « Foyer de test » dans Administration, Famille. Il ne reçoit aucune notification et personne ne l'attend. Pour le modifier plus tard, remets `isTest` à `false`, change ce qu'il faut dans l'appli, puis remets `true` (renommer le foyer dans l'appli efface le champ : dans ce cas, ajoute-le de nouveau).
3. **Le secret.** Sur github.com, ouvre le dépôt Familia, puis **Settings**, **Secrets and variables**, **Actions**, **New repository secret**. Nom : `SMOKE_EMAIL`. Valeur : l'adresse de l'étape 1. **Add secret**.
4. Lance « Publier Firebase ». **Attendu :** l'étape **Check the photos in production** est verte. Si elle dit « Le rôle Administrateur Firebase Authentication manque peut-être » : console.cloud.google.com, **IAM et administration**, **IAM**, crayon sur la ligne `github-deploy`, **Ajouter un autre rôle**, **Administrateur Firebase Authentication**, **Enregistrer**, puis relance.

Une lecture n'a lieu que si un tel fichier existe en prod : si le membre de test ne suit aucun voyage, les deux lectures de voyage sont sautées. Modifier ce voyage dans l'appli garde le membre de test parmi ses suiveurs.

## La page des liens partagés (récit 31)

« Publier Firebase » publie aussi le dossier `firebase/hosting` sur Firebase Hosting, à l'adresse `https://familia-93286.web.app`. Cette page ne contient aucune donnée de la famille : elle lit seulement le type d'élément dans le lien (« Un événement de la famille ») et propose d'ouvrir l'appli. Hosting est gratuit jusqu'à 10 Go par mois, et la page pèse quelques ko.

- **Le lien d'installation** n'est jamais sur la page : elle dit de le demander à la personne qui a envoyé le message. L'afficher serait une décision de l'admin.
- **L'ouverture directe de l'appli** (App Links) passe par `firebase/hosting/.well-known/assetlinks.json`, qui donne l'empreinte SHA-256 de la clé de publication. Elle est publique par nature : c'est celle qu'affiche le résumé de « APK de publication ». Si la clé change un jour, remplace cette empreinte.
- **Vérifier :** ouvre `https://familia-93286.web.app/.well-known/assetlinks.json` dans un navigateur. **Attendu :** le fichier s'affiche avec `fr.familia.app`.

## Publier depuis un ordinateur (secours)

Depuis le dossier `firebase`, avec Node.js 22 :

```
npm ci
npm ci --prefix functions
npx firebase login
npx firebase deploy --only firestore:rules,firestore:indexes,functions
```

Le projet Familia (`familia-93286`) est déjà choisi dans `firebase/.firebaserc`.

## Vérifier après le déploiement

1. Dans la console Firebase, ouvre **Functions** : cinq fonctions apparaissent, `onEventCreated`, `onEventUpdated`, `onEventDeleted`, `onMemberWritten` et `dayBeforeReminder`.
2. Ajoute un événement depuis un téléphone. L'autre téléphone reçoit « Nouvel événement » en quelques secondes.
3. Le soir, à 18 h, ceux qui ont répondu « Je viens » ou « Peut-être » à un événement du lendemain reçoivent le rappel.

## Vérifier l'alerte de budget

Familia doit rester gratuite. L'alerte à 1 € te prévient bien avant tout coût réel.

1. Ouvre console.cloud.google.com, puis **Facturation** puis **Budgets et alertes**.
2. Vérifie qu'un budget « Familia » existe, avec un montant de 1 € et des alertes à 50 %, 90 % et 100 %, envoyées sur ton adresse.
3. S'il n'existe pas, crée-le avec ces valeurs.

## Alerte de consommation (récit 1 sexies)

Chaque matin à partir de 8 h, la tâche des 30 minutes (`arrivalReminder`, qui sert aussi aux voyages et à la question de la semaine) lit une seule fois dans Cloud Monitoring les lectures, écritures et suppressions de la veille, et la taille de la base. Elle les range dans `consumption/<jour>`, que la carte « Consommation » d'Administration affiche. Elle te prévient par une notification (canal « Administration ») à 80 % d'une limite gratuite, ou quand le coût estimé du mois dépasse 0,50 €. L'alerte de budget à 1 € par e-mail reste le filet de sécurité.

Pour lire Monitoring, la fonction a besoin du rôle « Lecteur Monitoring ». Le compte des fonctions a souvent déjà le rôle Éditeur, qui le contient. Fais donc ces étapes seulement si la carte affiche « Familia n'a pas pu lire la consommation » :

1. Ouvre console.cloud.google.com sur le projet Familia, puis **IAM et administration** et **IAM**.
2. Trouve la ligne `<numéro>-compute@developer.gserviceaccount.com` (le compte qui fait tourner les fonctions), puis touche le crayon au bout de la ligne.
3. Touche **Ajouter un autre rôle**, cherche **Lecteur Monitoring** (`roles/monitoring.viewer`), choisis-le, puis **Enregistrer**.

Sans ce rôle, rien ne casse : la carte affiche « Familia n'a pas pu lire la consommation », avec dessous ce que Google a répondu (par exemple « Permission … denied » pour un rôle manquant, ou « Cloud Monitoring API has not been used … or it is disabled » : active alors l'API Cloud Monitoring dans **API et services**). Un jour en échec est relu toutes les 3 heures, donc la carte se corrige dans la matinée qui suit ton réglage. Le lendemain matin du rôle ajouté, elle affiche les chiffres.

Pour une famille de 13 personnes, les notifications et le rappel restent dans la part gratuite. Depuis le 21/12/2026 (AUDIT-1), chaque fonction n'a qu'un sixième de processeur (`cpu: 'gcf_gen1'`) et 3 instances au plus, soit un demi-processeur au maximum, ce qui plafonne le coût même en cas de bug. La publication réserve ainsi moins de processeurs par région chez Google. Les déclencheurs qui reçoivent des rafales (photos, commentaires, lieux : `BURST` dans `index.ts`) gardent un processeur entier et 80 événements à la fois. Pour les autres, une instance traite un événement à la fois : si le journal d'une fonction montre des refus 429 (« no available instance »), augmente `maxInstances` pour elle.

## Sauvegardes

Depuis la carte AUDIT-2 (03/12/2026), Google sauvegarde la base Firestore chaque nuit et garde chaque sauvegarde 14 jours. Google fait ces sauvegardes lui-même, une fois la planification créée : rien ne tourne dans GitHub la nuit. Pour quelques Mo de données, le coût reste sous 1 centime par mois.

Les photos et vidéos ne sont pas concernées : Storage garde déjà 7 jours les fichiers supprimés.

### Activer, une seule fois

1. Donne au compte `github-deploy` le droit de gérer les sauvegardes. Ouvre console.cloud.google.com sur le projet Familia, puis **IAM et administration** et **IAM**. Sur la ligne de `github-deploy`, touche le crayon, puis **Ajouter un autre rôle**. Cherche **Propriétaire Cloud Datastore** (`roles/datastore.owner`), choisis-le, puis **Enregistrer**.
2. Attends 2 minutes, le temps que Google applique le rôle.
3. Dans GitHub, ouvre l'onglet **Actions**, puis **Activer la sauvegarde**, puis **Run workflow** sur la branche `main`.
4. Attends la coche verte, moins d'une minute. Dans l'étape « Show the schedule and the backups », la planification apparaît avec `DAILY` et une rétention de `1209600s` (14 jours).

Relancer le workflow ne crée rien de plus : il affiche seulement la planification et la liste des sauvegardes. C'est donc aussi le moyen de vérifier que les sauvegardes se font. La première arrive dans les 24 heures qui suivent l'activation.

### Où les voir

Dans console.cloud.google.com, sur le projet Familia, ouvre **Firestore**, puis la base **(default)**, puis l'onglet **Reprise après sinistre** (« Disaster recovery » en anglais). On y voit la planification et chaque sauvegarde, avec sa date et sa date de suppression.

### Restaurer

Une restauration crée toujours une **nouvelle** base à partir d'une sauvegarde. Elle ne touche jamais à la base en ligne, que l'appli continue d'utiliser.

1. Choisis la sauvegarde dans l'onglet **Reprise après sinistre**, ou relance le workflow pour lire son nom (colonne `SAUVEGARDE`).
2. Ouvre **Cloud Shell** (l'icône `>_` en haut de la console), puis lance, en remplaçant `<lieu>` et `<sauvegarde>` :

   ```
   gcloud firestore databases restore \
     --source-backup=projects/familia-93286/locations/<lieu>/backups/<sauvegarde> \
     --destination-database=restauration-jjmm
   ```

   Le lieu est celui de la base, `europe-west1`. Remplace `jjmm` par la date du jour, par exemple `restauration-0412`.
3. Attends la fin (quelques minutes pour quelques Mo), puis ouvre la base `restauration-jjmm` dans la console Firestore pour vérifier qu'elle contient ce qu'il faut.
4. La bascule se décide ensuite avec l'admin principal, et jamais sans son accord, car elle remplace ce que la famille voit :
   - le plus sûr : recopier à la main, depuis `restauration-jjmm`, seulement les documents perdus vers la base en ligne ;
   - si toute la base est à reprendre : supprimer la base `(default)` puis restaurer la sauvegarde avec `--destination-database='(default)'`. L'appli ne fonctionne pas entre les deux, et tout ce qui a été écrit depuis la sauvegarde est perdu.
5. Une fois fini, supprime la base `restauration-jjmm` : chaque base garde son stockage facturé.

Une restauration est facturée selon la taille de la sauvegarde, quelques centimes au plus pour Familia.

## Revenir en arrière

Si une nouvelle version pose problème, redéploie la version précédente : annule la PR fautive dans `main` (bouton « Revert » de GitHub), puis relance « Publier Firebase ».
