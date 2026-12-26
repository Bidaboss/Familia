# Publier une nouvelle version de Familia

Chaque fois que l'appli s'ouvre ou revient à l'écran, même si elle était restée ouverte en arrière-plan, elle lit le document `config/app` dans Firestore. Si ce document annonce une version plus récente que celle qui est installée, un encadré « Nouvelle version disponible » apparaît en haut de l'appli, avec un bouton « Mettre à jour ». Ce bouton télécharge le nouvel APK depuis le stockage Firebase (`config/app.apkStoragePath`, avec le compte de la personne), vérifie sa taille et son empreinte, puis lance l'installation d'Android : on n'a plus qu'à toucher « Mettre à jour » dans la fenêtre d'Android. La première fois, Android demande d'autoriser Familia à installer des applis : l'appli explique ce réglage et y conduit. Si quelque chose échoue (pas de réseau, fichier différent, installation refusée), l'appli propose « Réessayer ». Il n'y a plus de dossier Drive (CADRAGE-1, 19-20/12/2026) : pour la toute première installation, « Partager Familia » et « Envoyer l'invitation » envoient le fichier de l'appli lui-même. Seule l'appli de la famille, fabriquée par « APK de publication » (`-PfamiliaRelease=true`, `BuildConfig.FAMILY_RELEASE`), propose les mises à jour et envoie son fichier ; un APK de test ne le fait jamais.

## Ce qui protège la famille

- Seuls le workflow « APK de publication » et toi, depuis la console Firebase, modifiez la version et l'APK annoncés dans `config/app`. Depuis l'appli, l'admin principal ne peut changer que les modules allumés (`features`), et rien d'autre (`firebase/tests/config.test.mjs`).
- L'appli n'installe un APK téléchargé que s'il a exactement la taille et l'empreinte SHA-256 annoncées par le workflow. Sinon, elle l'efface et propose « Réessayer ».
- Android vérifie lui-même la signature de l'APK au moment de l'installation : il refuse une mise à jour qui n'est pas signée avec la même clé que l'appli installée. Un faux fichier ne peut donc pas remplacer Familia.

## Publier une version

1. Sur GitHub, ouvre l'onglet **Actions**, choisis **APK de publication** à gauche, puis **Run workflow** (branche `main`).
2. C'est tout. En 5 à 10 minutes, le workflow fait tout seul :
   - il numérote la version, sans rien à modifier ni pull request à faire ;
   - il fabrique et signe l'APK ;
   - il range l'APK dans le stockage Firebase, sous `releases/familia-<versionCode>.apk`, et n'y garde que cette version et la précédente ;
   - il annonce la version dans `config/app`, avec le chemin dans le stockage (`apkStoragePath`), la taille et l'empreinte de l'APK.
   - il envoie aussi les textes de « Quoi de neuf ? » (`docs/whats-new`, voir son README) dans `config/app.whatsNew`. Si un de ces textes a un problème, il s'arrête avant d'envoyer l'APK : corrige ou retire le fichier signalé, puis relance.

   **Attendu :** à la prochaine ouverture de Familia, chacun voit « Nouvelle version disponible ». « Mettre à jour » télécharge l'APK (une barre montre l'avancement), puis Android propose de l'installer par-dessus l'appli. Les données ne bougent pas, puisqu'elles sont dans Firebase.

### Détails techniques

- **Le numéro de version** (`versionCode`) est le nombre de commits de `main`. Il monte à chaque fusion. Relancer le workflow sans nouvelle fusion est refusé, avec un message clair, car il n'y a rien de nouveau à publier.
- **Le nom de version** est `1.0.<N>` depuis la V1 (05/12/2026) : `1.0` vient du fichier `VERSION` à la racine du dépôt, et `N` est le nombre de commits de `main` depuis le dernier changement de ce fichier (le commit qui l'a posé donne `1.0.0`). Pour marquer une nouvelle étape, change `VERSION` (par exemple `1.1`) : le compteur repart à 0. Avant la V1, c'était `0.2.<numéro>`.
- **La première version d'une étape** (`1.0.0`, `1.1.0`…) n'a pas de carte « Corrections », et l'historique de « Quoi de neuf ? » repart à zéro à chaque nouvelle version majeure (`docs/whats-new/README.md`).
- **L'ordre des étapes protège la famille :** l'APK est rangé dans le stockage Firebase avant d'être annoncé. Si l'envoi échoue, personne ne voit l'encadré.
- **Mise à jour sans Drive (CADRAGE-1, 19/12/2026) :** le stockage Firebase (bucket par défaut, US-WEST1, offre gratuite) garde l'APK dans `releases/`. Les règles `storage.rules` laissent toute personne connectée avec une adresse vérifiée le télécharger par son chemin exact, et personne l'écrire depuis l'appli : seul le compte de service `github-deploy` (Administrateur Firebase) y dépose. Le dépôt Drive a été coupé le 20/12/2026, après une dernière mise à jour obligatoire passée par lui.
- **Copie de secours :** l'APK reste téléchargeable 30 jours dans l'artefact **familia-apk** de l'exécution.
- **Les APK de test** des pull requests ont une autre clé et un autre nom (`fr.familia.app.test`). Ils ne peuvent pas remplacer l'appli de la famille.
- **Essayer avant de publier :** le workflow **APK de test** fabrique « Familia Test », installée à côté de Familia, sans rien annoncer à la famille (`docs/apk-de-test.md`).
- **En cas d'échec,** le message dit ce qui manque : un secret, le partage du dossier, ou un deuxième APK dans le dossier.
- **Coût :** environ 8 minutes de GitHub Actions par publication, sous le plafond de 5 $.

La première fois qu'une version est annoncée, un pop-up monte du bas sur un fond assombri, à l'ouverture d'un onglet (jamais pendant une saisie) : « NOUVELLE VERSION · x.y.z », « Voir ce qui change » (les phrases de « Quoi de neuf » de cette version, sans la liste des corrections), « Mettre à jour maintenant » et « Plus tard ». Il vient une fois par version, puis une seule fois encore 7 jours après si la version n'est toujours pas installée (clés `updateSheetSeen`, `updateSheetFirstShownAt` et `updateSheetReminded` dans les préférences du téléphone ; maquette design/mise-a-jour/v2, 17/12). Après « Plus tard », il ne reste qu'un point jaune sur ma photo et la ligne « Nouvelle version · Mettre à jour » en tête du menu du compte, jusqu'à la mise à jour ; le bas du menu dit « Version a.b.c · la x.y.z est prête ». Pendant le téléchargement, « Continuer dans l'appli » ferme la fenêtre : le téléchargement continue (portée de l'appli), un anneau vert se remplit autour de ma photo, puis un bandeau sombre « La nouvelle version est téléchargée. · Installer » passe la main à l'installeur d'Android. En cas d'échec : « La mise à jour n'a pas abouti », avec « Réessayer » (CADRAGE-1, 19/12) et la raison (26/12) : connexion coupée, plus de place, ou refus du téléphone, avec « Installer autrement » qui ouvre le fichier déjà téléchargé dans l'installeur du téléphone. Chaque refus d'Android envoie un rapport dans Administration > Plantages (`UpdateInstallRefused`, avec le message d'Android), au lancement suivant ; la fenêtre d'autorisation propose « Plus tard ». Juste après la mise à jour, « Quoi de neuf » s'ouvre avec en tête « ✓ C'est à jour · version x.y.z ». Cas obligatoire (rare) : seulement si l'admin coche « Mise à jour obligatoire » en lançant « APK de publication », le workflow écrit `minVersionCode` et `minVersionName` dans config/app ; une version plus ancienne n'affiche alors que l'écran « Cette version de Familia ne peut plus marcher », avec seulement « Mettre à jour » (un échec propose « Réessayer »). Sans ce champ, personne n'est jamais bloqué.

Chacun peut aussi vérifier à la main : dans l'onglet **Famille**, la ligne **Vérifier les mises à jour** interroge directement le serveur. Elle répond « Tu as la dernière version », ou bien elle propose « Mettre à jour ». Hors ligne, elle demande de se connecter à Internet.
