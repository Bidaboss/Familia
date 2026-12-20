# Mettre en place Firebase (une seule fois)

1. Sur console.firebase.google.com, crée le projet « Familia » (Google Analytics peut être désactivé).
2. « Utilisation et facturation » : passe en offre **Blaze** et crée une **alerte de budget à 1 €**.
3. Ajoute une appli **Android** avec le nom de package `fr.familia.app`. Renseigne l'empreinte **SHA-1** de la clé de signature (voir plus bas). Télécharge `google-services.json` et place-le dans `app/` (il peut être versionné : il identifie le projet mais n'est pas un secret, les règles protègent les données).
4. **Authentication** → Commencer → fournisseur **Google** → Activer.
5. **Firestore Database** → Créer → région **europe-west1** → mode production.
6. **Storage** → Commencer → emplacement sans frais **US-WEST1** (Oregon, vérifié dans la console le 17/11/2026) → mode production. C'est fait depuis le 15/11/2026 : bucket par défaut `familia-93286.firebasestorage.app`. Les Cloud Functions l'utilisent sans réglage (`getStorage().bucket()`, bucket par défaut du projet), même si elles tournent en europe-west1.
7. Publie les règles : `cd firebase && npx firebase deploy --only firestore:rules,storage --project <id-du-projet>`.

## Créer le premier admin

Après la première publication des règles (« Publier Firebase »), lance le workflow GitHub **Créer le premier admin** (onglet Actions, branche `main`) avec ton prénom, ton adresse Google et le nom de ton foyer. Sur une famille vide, il crée le foyer, ta fiche (chef de famille de ton foyer), l'entrée `memberEmails` et `config/family`, qui fait de toi l'admin principal, en une seule écriture. Les suivants s'ajoutent depuis l'appli. Les valeurs saisies au lancement restent visibles sur la page du lancement dans GitHub, et le dépôt est public : une fois le lancement réussi, ouvre-le dans l'onglet Actions, touche les trois points en haut à droite, puis **Delete workflow run**. Le script, lui, ne les écrit jamais dans les journaux.

Sur une famille qui a déjà des membres, le même workflow ne crée rien : il fait de l'adulte qui a cette adresse l'admin principal (seule l'adresse compte). Il sert si l'admin principal a perdu l'accès, et une fois au passage aux chefs de famille (carte DEV-8), pour nommer l'admin principal après la publication des nouvelles règles.

En secours, la même chose à la main dans la console Firestore :

1. Collection `households`, document `<id du foyer>` : `name` = nom du foyer.
2. Collection `members`, document `<memberId>` : les champs de `docs/data-model.md`, avec `isAdmin` = `true`, `profile` = `adult`, `uid` = null.
3. Collection `memberEmails`, document `<ton adresse Google en minuscules>` : `memberId` = le même `<memberId>`.

## Clés de signature

Il y a deux clés, chacune stable :

- **La clé de test** signe les APK fabriqués par la CI à chaque pull request. Leur nom de package est `fr.familia.app.test` : ils s'installent à côté de l'appli de la famille sans jamais la remplacer.
- **La clé de publication** signe seulement les APK de la famille, rangés dans le stockage Firebase (lot 10).

Dans Firebase, ajoute une appli Android pour chaque nom de package (`fr.familia.app` et `fr.familia.app.test`), chacune avec l'empreinte SHA-1 de sa clé, sinon la connexion Google échoue.

Secrets GitHub du dépôt (`Settings → Secrets and variables → Actions`) pour la clé de test :

| Secret | Contenu |
|---|---|
| `FAMILIA_TEST_KEYSTORE_BASE64` | le fichier `.jks` de test encodé en base64 |
| `FAMILIA_TEST_KEYSTORE_PASSWORD` | mot de passe du fichier |
| `FAMILIA_TEST_KEY_ALIAS` | nom de la clé dans le fichier |
| `FAMILIA_TEST_KEY_PASSWORD` | mot de passe de la clé |

Les secrets de la clé de publication (`FAMILIA_KEYSTORE_*`) arriveront avec le lot 10.

Garde une copie des deux fichiers et de leurs mots de passe dans ton gestionnaire de mots de passe : si la clé de publication est perdue, chacun doit désinstaller et réinstaller l'appli.

## Clé d'API restreinte aux applis Android (AUDIT-7)

La clé d'API de `google-services.json` est publique (dépôt public). Dans Google Cloud, **API et services → Identifiants**, elle est restreinte à **Applications Android** : `fr.familia.app` avec l'empreinte SHA-1 de la clé de publication (affichée dans le résumé de « APK de publication »), et `fr.familia.app.test` avec celle de la clé de test (résumé du job « Build debug and release APKs » de la CI). Pas de restriction par API. Pour revenir en arrière : remettre « Aucune » dans « Restrictions relatives aux applications ». Si la clé de signature change un jour, ajoute la nouvelle empreinte ici avant de publier.

## Inscriptions réservées à la famille (AUDIT-7)

La fonction `beforeFamilySignUp` (`firebase/functions/src/signupGate.ts`) refuse la création d'un compte dont l'adresse Google n'est pas dans `memberEmails`. Un membre ajouté depuis l'appli y est inscrit dans la même écriture que sa fiche, donc avant sa première connexion ; le premier admin aussi (« Créer le premier admin »). Les comptes déjà créés ne sont pas concernés. Elle exige que le projet soit passé à **Firebase Authentication avec Identity Platform** (console Firebase, Authentication, Paramètres), sinon « Publier Firebase » échoue sur cette fonction. Le passage est gratuit jusqu'à 50 000 utilisateurs actifs par mois en offre Blaze, et la documentation de Google ne décrit aucun retour en arrière : il est à considérer comme définitif. Pour couper le blocage sans revenir en arrière : retirer l'export `beforeFamilySignUp` d'`index.ts` puis publier.
