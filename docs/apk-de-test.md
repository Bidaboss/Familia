# Essayer l'appli sans l'envoyer à la famille : « Familia Test »

Le workflow **APK de test** fabrique « Familia Test », une copie de l'appli qui s'installe **à côté** de Familia sur ton téléphone. Tu gardes ta vraie Familia, et tu as une deuxième icône « Familia Test » pour essayer une version avant de la publier.

## Ce qu'il fait, et ce qu'il ne fait pas

- Il fabrique l'appli depuis la branche que tu choisis : `main`, ou la branche d'une pull request pour l'essayer **avant** de la fusionner.
- C'est la même appli que celle de la famille (même vitesse, même R8), avec un autre nom de paquet (`fr.familia.app.test`) et la clé de test. Android ne peut donc jamais la mettre à la place de Familia.
- Il ne touche **pas** au stockage Firebase de la famille, ni à `config/app` : personne ne voit « Nouvelle version disponible ». Il n'utilise pas la clé de publication.
- L'appli de test n'a ni bouton « Mettre à jour », ni carte des rues Mapbox (la carte dessinée reste), comme les APK de test des pull requests.

**Attention : les données sont les vraies (DEV-1).** Familia Test lit et écrit dans la même base que la famille. Une publication dans la gazette, un événement ou un commentaire créés depuis Familia Test sont vus par tout le monde, et leurs notifications partent. Pour essayer sans rien montrer, regarde, ouvre les écrans, mais ne publie pas, ou supprime aussitôt ce que tu as créé. Tu recevras aussi tes notifications deux fois, une par appli.

## Fabriquer Familia Test, depuis le téléphone

1. Ouvre GitHub dans le navigateur du téléphone (pas l'appli GitHub, qui ne lance pas les workflows), connecté à ton compte, sur le dépôt Familia.
2. Touche l'onglet **Actions**. S'il est caché, touche les trois points en haut à droite, puis **Desktop site** (version pour ordinateur).
3. Dans la liste de gauche, touche **APK de test**.
4. Touche **Run workflow**. Dans **Use workflow from**, choisis la branche à essayer (`main` par défaut, ou la branche d'une pull request, qui commence souvent par `claude/`).
5. Touche le bouton vert **Run workflow**.
6. Attends 8 à 10 minutes, puis touche l'exécution qui est apparue en haut de la liste. **Attendu :** une coche verte, et un résumé « Familia Test 1.0.N-… » avec la branche et le commit.

## L'installer

1. En bas de la page de l'exécution, dans **Artifacts**, touche **familia-test-apk**. Le téléphone télécharge un fichier `.zip`. Il reste 3 jours.
2. Ouvre l'appli **Fichiers** du téléphone, puis **Téléchargements**, touche le `.zip`, puis **Extraire**.
3. Touche le fichier `familia-test-….apk`, puis **Installer**. La première fois, Android demande d'autoriser Fichiers (ou Chrome) à installer des applis : accepte.
4. **Attendu :** une deuxième icône « Familia Test » à côté de Familia. Connecte-toi avec ton compte Google habituel.

## Mettre à jour ou retirer Familia Test

- Pour une nouvelle version, relance le workflow et installe le nouvel APK par-dessus : tes réglages de Familia Test restent.
- Si Android refuse l'installation (« conflit avec un paquet existant »), c'est qu'un ancien APK de test d'une pull request (« familia-debug-apk ») est installé. Désinstalle Familia Test (appui long sur l'icône, **Désinstaller**), puis réinstalle. Familia n'est pas touchée.
- Pour la retirer : appui long sur l'icône « Familia Test », puis **Désinstaller**. Les données restent dans Firebase.

## Détails techniques

- Type de build Gradle `essai` (`app/build.gradle.kts`) : copie de `release` (R8, mêmes processeurs), suffixe `.test`, nom de version `1.0.N-<commit>-test`, signée avec la clé de test (`FAMILIA_TEST_KEYSTORE_*`, déjà utilisée par la CI). Le nom sous l'icône vient de `app/src/essai/res/values/strings.xml` (`launcher_name`) ; les images de partage gardent « Familia ».
- Le numéro de version (`versionCode`) est le nombre de commits de la branche, comme pour « APK de publication ». Familia Test n'affiche jamais « Nouvelle version disponible », puisqu'il n'est pas l'appli de la famille (`BuildConfig.FAMILY_RELEASE` reste faux).
- `google-services.json` connaît déjà `fr.familia.app.test`, et la clé d'API Android est restreinte à ce paquet signé avec la clé de test (AUDIT-7) : rien à changer dans Firebase.
- Plus de dossier Drive de test depuis le 20/12/2026 (CADRAGE-1) : l'APK reste dans l'artefact.
- **Coût :** environ 8 minutes de GitHub Actions par essai, gratuites sur un dépôt public.
