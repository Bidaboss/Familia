# Essais à faire sur le téléphone

Ces essais complètent les tests automatiques : ils vérifient ce qu'un test sur ordinateur ne peut pas voir. À refaire sur l'APK de test avant d'ouvrir l'appli à toute la famille.

## Hors ligne, en mode avion (lot 5)

PRD, récit 3 et cas limite « Pas de réseau » : le planning reste consultable sans réseau, et les ajouts partent au retour du réseau.

1. Ouvre l'appli avec le réseau, va sur Planning, puis sur Anniversaires et sur Famille, pour que les données arrivent sur le téléphone.
2. Ferme l'appli complètement (glisse-la hors de la liste des applis récentes).
3. Active le mode avion.
4. Rouvre l'appli. **Attendu :** le bandeau « Hors ligne » apparaît en haut, le planning, les anniversaires et la famille s'affichent avec les dernières données, sans écran d'erreur.
5. Le planning s'ouvre sur « Semaine ». Touche le titre et choisis « Mois », puis change de mois. **Attendu :** tout s'affiche normalement.
6. Ajoute un événement « Essai hors ligne » pour demain. **Attendu :** le formulaire se ferme après quelques secondes au plus, et l'événement apparaît tout de suite dans ton planning.
7. Sur un deuxième téléphone connecté, regarde le planning. **Attendu :** l'événement n'y est pas encore.
8. Désactive le mode avion sur le premier téléphone. **Attendu :** le bandeau disparaît, et l'événement apparaît sur le deuxième téléphone en moins d'une minute.
9. Supprime l'événement « Essai hors ligne ».

Au lieu du repas, où le réseau peut être faible (passe hors ligne du 16/11). Toujours en mode avion, sur le premier téléphone :

10. Accueil. **Attendu :** le bandeau « Hors ligne » et les dernières données, sans écran d'erreur.
11. Sur un événement, réponds « Je viens », puis change pour « Peut-être », deux fois de suite. **Attendu :** la réponse change tout de suite et aucun message d'erreur ne s'affiche. Au retour du réseau, le deuxième téléphone montre une seule réponse, la dernière.
12. « Qui apporte quoi » : ajoute « Essai gâteau ». **Attendu :** le champ se vide et la ligne apparaît tout de suite, une seule fois. Au retour du réseau, il n'y a qu'une ligne sur le deuxième téléphone.
13. Actualités : écris un texte avec une photo et publie. **Attendu :** « Il faut du réseau pour envoyer les photos », sans rien publier. Ton texte et ta photo restent dans le formulaire. Désactive le mode avion puis publie : **Attendu :** une seule actualité.
14. Réactive le réseau. **Attendu :** le bandeau disparaît et tout arrive sur le deuxième téléphone, sans doublon.
15. Remets le mode avion, crée un coup de main « Essai fermé », puis ferme l'appli (balaye-la des applis récentes). Réactive le réseau et rouvre Familia. **Attendu :** le coup de main arrive sur le deuxième téléphone, et aucune fenêtre « Pas parti » ne s'ouvre. Elle ne s'ouvre que si le serveur a refusé ce qui avait été préparé sans réseau, et elle le nomme. Annule ensuite « Essai fermé ».

À noter si ça se passe mal : l'étape qui échoue, ce que tu vois à l'écran (une capture si possible) et la version de l'appli (en bas de l'onglet Famille).

## Passage de minuit (lot 5)

1. Le soir, laisse l'appli ouverte sur Planning un peu avant minuit, écran allumé.
2. Après minuit, attends une minute. **Attendu :** l'en-tête « Demain » devient « Aujourd'hui », et les événements de la veille disparaissent de la liste.

## Notifications (lot 8)

Il faut deux téléphones connectés avec deux membres différents, et les fonctions déployées (voir [deploiement.md](deploiement.md)).

1. Au premier lancement après la mise à jour, Android demande si Familia peut envoyer des notifications. **Attendu :** la question n'apparaît qu'une fois. Réponds « Autoriser ».
2. Sur le téléphone A, ajoute un événement « Essai notif » pour demain. **Attendu :** le téléphone B reçoit « Nouvel événement » en quelques secondes, et le téléphone A ne reçoit rien.
3. Sur B, touche la notification. **Attendu :** l'appli s'ouvre sur l'événement.
4. Sur A, change l'heure de l'événement. **Attendu :** B reçoit « Événement modifié ».
5. Sur B, réponds « Je viens ». Le soir à 18 h, **attendu :** B reçoit « Demain : Essai notif ».
6. Sur B, ouvre Famille, puis Notifications, et coupe « Rappel la veille à 18 h ». **Attendu :** le soir suivant, B ne reçoit plus de rappel.
7. Sur A, supprime l'événement. **Attendu :** B reçoit « Événement annulé ».
8. Sur B, bloque les notifications de Familia dans les réglages Android, puis rouvre Famille et Notifications. **Attendu :** un encadré dit que les notifications sont bloquées, avec un bouton pour les autoriser.
9. Avec A et B dans deux foyers différents : sur A, ajoute un événement pour son foyer seulement. **Attendu :** B ne reçoit rien, mais le voit dans le planning avec « Toute la famille ». Le planning n'a plus de filtre par foyer (l'admin le 18/11) : B voit toujours toute la famille.
10. Sur B, ajoute-toi en « Je viens » sur l'événement du foyer de A (repasse sur « Toute la famille »), puis sur A, change son heure. **Attendu :** B reçoit « Événement modifié ».
11. Sur B, ouvre Famille, Notifications, puis « Réglages Android des notifications ». **Attendu :** les catégories Planning, Rappels et Cadeaux apparaissent (les autres arrivent avec leur module), chacune avec son interrupteur.

## Sauvegarde (lot 9)

1. Avec un compte admin, ouvre Famille. **Attendu :** « Sauvegarde des données » apparaît sous « Notifications ». Avec un compte qui n'est pas admin, la ligne n'apparaît pas.
2. Touche « Créer la sauvegarde », choisis Google Drive, puis Enregistrer. **Attendu :** « Sauvegarde enregistrée. » s'affiche, et le fichier `familia-sauvegarde-<date>.json` est dans ton Drive.
3. Ouvre le fichier sur un ordinateur. **Attendu :** tu y retrouves les membres, les foyers, les événements et les réponses.
4. Touche à nouveau « Créer la sauvegarde », puis ferme le sélecteur sans enregistrer. **Attendu :** rien ne change, et aucun message d'erreur n'apparaît.
5. Active le mode avion, puis touche « Créer la sauvegarde ». **Attendu :** le sélecteur ne s'ouvre pas, et l'appli affiche « Connecte-toi à Internet pour faire une sauvegarde complète. »

## Tuto de démarrage (lot 11a)

1. Installe l'appli sur un téléphone où elle n'a jamais été ouverte, puis connecte-toi avec un compte adulte. **Attendu :** « Bienvenue dans Familia » s'affiche, avec « 1 sur 4 » en haut.
2. Touche « Suivant » jusqu'au 3e écran. **Attendu :** « Dire si tu viens » parle aussi de répondre pour tes enfants. Avec un compte enfant, ou un adulte sans enfant rattaché (un grand-parent par exemple), cette phrase n’apparaît pas.
3. Touche le bouton retour d'Android. **Attendu :** l'écran précédent s'affiche.
4. Touche « Passer ». **Attendu :** l'écran « Rester prévenu » s'affiche (4 sur 4), avec « Autoriser les notifications » et « Plus tard ».
5. Touche « Autoriser les notifications », puis accepte dans la fenêtre d'Android. **Attendu :** le planning s'ouvre.
6. Ferme l'appli, puis rouvre-la. **Attendu :** le tuto ne s'affiche plus.

## Aide (lot 11b)

1. Sur le planning, touche « ? » en haut à droite. **Attendu :** un panneau s'ouvre par le bas avec quelques phrases sur le planning et le bouton « Toute l'aide ».
2. Fais la même chose sur la fiche d'un événement, sur l'ajout d'un événement et dans l'onglet Famille. **Attendu :** chaque panneau parle de son écran.
3. Touche « Toute l'aide ». **Attendu :** la page Aide s'ouvre. Touche une fonction : elle se déplie. Avec un compte qui n'est pas admin, les deux fonctions « Réservé aux admins » n'apparaissent pas.
4. En bas de la page, **attendu :** « Un souci ? » donne les prénoms des admins.
5. Touche « Revoir le tuto ». **Attendu :** le tuto recommence au premier écran, et à la fin tu reviens dans l'appli.
6. Dans l'onglet Famille, **attendu :** une ligne « Aide » ouvre la même page.

## Message de confirmation (audit DESIGN du 14/11)

1. Ajoute un événement, puis touche « Enregistrer ». **Attendu :** le planning revient, et « C'est enregistré. » s'affiche en bas pendant 8 secondes. Le bouton « Ajouter » remonte au-dessus du message.
2. Ouvre cet événement, « Modifier », puis « Supprimer ». **Attendu :** le planning revient directement (pas la fiche de l'événement), avec « Événement supprimé. ».
3. Active le mode avion, modifie une fiche de la famille et enregistre. **Attendu :** après 5 secondes environ, la fiche se ferme avec « Enregistré, envoi au retour du réseau. ». Coupe le mode avion : la modification arrive chez les autres.
4. Touche la flèche retour d'un formulaire sans rien changer. **Attendu :** aucun message.

## Formulaire d'événement allégé (audit DESIGN du 15/11)

1. Touche « Ajouter » sur le planning. **Attendu :** « Pour qui » tient sur une ligne avec « Toute la famille », et la note est remplacée par « Ajouter une note ».
2. Touche la ligne « Pour qui ». **Attendu :** la liste s'ouvre ; choisis ton foyer, elle se ferme et la ligne affiche ton foyer.
3. Touche « Ajouter une note ». **Attendu :** le champ de note apparaît. Une fois enregistré, rouvre l'événement avec « Modifier » : la note est dépliée.
4. Avec un compte enfant, **attendu :** la ligne « Pour qui » affiche le prénom de l'enfant, sans « Changer ».

## Photo en grand (demande du 15/11)

1. Dans l'onglet Famille, touche la photo d'un membre qui en a une. **Attendu :** elle s'affiche en plein écran sur fond noir, avec son prénom en bas.
2. Touche « Fermer » en haut à gauche, puis recommence et fais le geste retour d'Android. **Attendu :** les deux referment la photo.
3. Sur ta propre photo (ou celle d'un enfant de ton foyer), **attendu :** le bouton « Changer la photo » est en bas et ouvre le choix galerie ou appareil photo. Sur la photo d'un autre foyer, ce bouton n'apparaît pas.
4. Sur un membre sans photo que tu peux modifier, touche l'avatar. **Attendu :** le choix de la photo s'ouvre directement, comme avant.

## Plantages (récit 6 sexies, rév. 220)

Avec le compte de l'admin principal, après « Publier Firebase ».

1. Administration : **Attendu :** une ligne « Plantages », sans badge.
2. Ouvre-la. **Attendu :** « Aucun plantage », et « Faire un essai » en bas.
3. Touche « Faire un essai », puis « Fermer l'appli ». **Attendu :** l'appli se ferme.
4. Rouvre l'appli. **Attendu :** dans la minute, une notification « Nouveau plantage » qui parle de CrashTestException. La toucher ouvre Plantages, avec une carte « CrashTestException », « 1 fois, chez 1 personne », la version et l'écran « Crashes ».
5. Refais l'essai, puis rouvre. **Attendu :** la même carte passe à « 2 fois », et aucune notification de plus (même sorte, et une seule par jour).
6. « Copier pour Claude », puis colle le texte dans une note. **Attendu :** l'erreur, le nombre de fois, les versions, le téléphone et la trace. Aucun prénom.
7. « Marquer comme réglé », puis confirme. **Attendu :** la carte disparaît, et le badge d'Administration aussi.
8. Avec le compte d'un autre adulte : **Attendu :** pas de ligne « Plantages » dans son menu, puisqu'il n'a pas Administration.

## Un enfant suivi par Family Link se connecte (avant le 21)

À faire une fois avant le repas, avec le téléphone d'un enfant suivi par Family Link et le téléphone du parent qui le suit. Si ça bloque, il reste une solution simple pour le jour J (voir le repli à la fin).

Avant de commencer :
- Dans Familia, sur ton téléphone : onglet Famille, fiche de l'enfant. **Attendu :** son profil est « Enfant, avec l'appli », et son adresse Google est notée exactement comme sur son téléphone (Réglages Android > Google > le nom en haut).
- Le parent a l'appli Family Link ouverte et connectée.

1. Sur le téléphone de l'enfant, ouvre le lien de téléchargement et touche le fichier de Familia. **Attendu :** Android propose d'installer. S'il dit que l'installation est bloquée ou demande l'accord d'un parent, passe au repli A.
2. Ouvre Familia et touche « Se connecter avec Google », puis choisis le compte de l'enfant. **Attendu :** Google dit qu'il faut l'accord d'un parent. Selon la version, c'est le parent qui tape son mot de passe sur le téléphone de l'enfant, ou une demande qui arrive dans Family Link sur le téléphone du parent.
3. Le parent accepte, avec son mot de passe ou dans Family Link (la demande est en général dans les notifications de Family Link, ou sur la fiche de l'enfant). **Attendu :** l'enfant revient dans Familia et voit le tuto.
4. Fin du tuto. **Attendu :** l'enfant arrive sur l'appli avec son prénom, et rien de ce qui est réservé aux adultes.
5. Si l'écran dit « Le compte … ne fait pas partie de la famille », compare l'adresse affichée avec celle de la fiche, corrige-la dans Familia, puis touche « Essayer un autre compte » et recommence.
6. Si Google refuse sans proposer l'accord d'un parent, le parent regarde dans Family Link, sur la fiche de l'enfant, les réglages du compte et ceux des applis et services tiers liés au compte Google. Il autorise la connexion, puis recommence l'étape 2.

Repli si ça bloque :
- **A. L'installation est bloquée** (Family Link bloque souvent les applis qui ne viennent pas du Play Store) : sur ce téléphone, l'enfant n'aura pas l'appli pour le 21. Sur ta fiche de l'enfant, passe son profil à « Enfant, sans l'appli » (retire l'adresse Google). Ses parents répondent pour lui à « Je viens », et il est montré aux autres comme tous les enfants sans téléphone.
- **B. La connexion ne passe pas avant le repas** : même chose, profil « Enfant, sans l'appli » pour le 21, et on retente après, au calme, avec le parent.
- **Pendant la démo** : ne tente pas la connexion d'un enfant Family Link devant tout le monde. Fais-la avant, ou garde-la pour après.

## Tuto : écrans Cadeaux et Entraide (AVIS-18)

1. Dans Administration > Modules, allume Cadeaux et Entraide. Sur un autre téléphone, avec un compte qui n'est pas admin, ouvre l'appli pour la première fois. **Attendu :** après « Dire si tu viens », les écrans « Les cadeaux » puis « L'entraide » s'affichent, et « Rester prévenu » reste le dernier (6 sur 6).
2. Éteins Entraide, puis touche « Revoir le tuto » dans l'Aide. **Attendu :** l'écran « L'entraide » n'apparaît plus (5 écrans).
3. Sur un téléphone neuf, en Wi-Fi lent (ou en mode avion juste après la connexion, puis réactivé), touche « Passer » dès le premier écran du tuto. **Attendu :** tu restes sur « Rester prévenu », même quand les écrans Cadeaux et Entraide s'ajoutent (le compteur passe de « 4 sur 4 » à « 6 sur 6 »).

## Écran d'Accueil (récit 29)

1. Dans Administration > Modules, allume « Accueil ». Ferme complètement l'appli et rouvre-la. **Attendu :** l'onglet « Accueil » est le premier de la barre, et l'appli s'ouvre dessus.
2. Crée un événement pour toute la famille dans les 7 jours, sans répondre. **Attendu :** il apparaît dans « À faire pour moi » (avec « Dis si tu viens ») et dans « Les 7 prochains jours ». Réponds « Je viens » : il quitte « À faire pour moi ».
3. Touche « Voir le planning ». **Attendu :** l'onglet Planning s'ouvre.
4. Avec un anniversaire dans le mois et Cadeaux allumé, touche la ligne. **Attendu :** les envies de la personne s'ouvrent.
5. Avec une liste d'occasion à venir (pas une surprise), **attendu :** « Prochaine occasion » donne le nombre de jours et combien d'idées tu as réservées, jamais leur nom. Sur ta propre liste, aucune réservation n'est donnée. Une liste surprise n'apparaît jamais sur l'Accueil.
6. Avec un voyage en cours où quelqu'un a touché « Bien arrivé », **attendu :** « En voyage » montre « En cours » et la dernière arrivée.
7. Sur le téléphone d'un enfant, **attendu :** pas de coup de main à prendre, pas de bouton « Nouveau voyage ».
8. Une carte sans rien à dire ne s'affiche pas. Sans aucune carte, **attendu :** « Rien de prévu pour l'instant » avec « Voir le planning ».
9. Éteins « Accueil ». **Attendu :** l'onglet reste jusqu'à la prochaine ouverture de l'appli, puis l'appli s'ouvre à nouveau sur le Planning.

## Accueil sur la photo du thème (récit 113, PR 2)

La photo vient d'Unsplash la première fois (il faut Internet), puis elle reste dans le cache du téléphone. Sans réseau la toute première fois, un dégradé des deux couleurs du thème la remplace : c'est normal.

1. Allume « Thèmes au choix » et choisis un thème photo (par exemple Mer de nuages). Ouvre l'Accueil. **Attendu :** plus de barre de titre ; en haut l'olivier, « Bonjour Prénom 👋 », la date, un rond « + » et ton avatar ; puis un espace libre, puis la bascule « Ma journée / Le fil ».
2. Fais défiler. **Attendu :** le fond glisse plus lentement que les cartes ; l'en-tête part avec le contenu.
3. « À la une » (ex « Ma journée »). **Attendu :** « Aujourd'hui » avec une petite pastille « Planning › » ; la carte du jour (« Rien de prévu » ou « 2 choses aujourd'hui ») et les 7 jours, un point jaune sous les jours chargés. Touche un jour chargé : ses lignes (heure, couleur, titre) s'affichent dans la carte.
4. « À répondre » : au plus 2 cartes avec « J'y vais » et « Non » côte à côte ; s'il y en a plus, une ligne « Et N autres… » qui les montre toutes. Sans rien à répondre : la carte verte « Rien à répondre pour l'instant ». Touche « J'y vais » : la carte reste et affiche « ✓ Tu y vas » avec « Changer » ; « Changer » fait revenir les deux boutons. Sans réseau, si la réponse ne part pas, les boutons restent.
4 bis. Avec une surprise dont je fais partie et dont le jour est arrivé (aujourd'hui ou passé, pas encore « C'est offert ») : **Attendu :** en tête de « À répondre », la carte 🎁 « C'est le jour J : confirme » avec le titre de la surprise et un bouton « Confirmer » ; la pastille compte +1. Touche la carte : la surprise s'ouvre. Avec plusieurs : « N surprises à confirmer », et la carte ouvre Cadeaux. Le bénéficiaire ne voit jamais cette carte.
4 ter. Avec une surprise à venir dont je fais partie et des propositions que je n'ai pas notées : **Attendu :** dans « À répondre », une carte 🎁 « Surprise de Prénom » avec « N idées à noter » ; la toucher ouvre la surprise sur « Propositions ». Une fois tout noté, la carte disparaît. Rien si j'ai choisi « Je ne participe pas ».
5. « À venir » : seulement les 30 prochains jours, triés par date, « dans N jours » à droite ; sinon « Rien de prévu dans le mois ». « Tout voir › » ouvre le Planning.
6. « En bref » : la ligne « Le fil de la famille » (ouvre le fil) puis le défi du mois.
7. Choisis « Le fil » dans la bascule. **Attendu :** le fil s'affiche sous la même bascule, toujours sur la photo : le titre blanc « Le fil de la famille » avec une pastille blanche « + Publier » à droite (qui ouvre la publication), les titres de jour en blanc, et une carte en verre crème aux coins arrondis par actualité (avatar plus grand, textes foncés). Sans droit de publier (« Voir comme »), pas de pastille. Avec « Le haut seulement », les cartes sont blanches et les titres foncés.
8. Passe le téléphone en mode sombre. **Attendu :** même rendu qu'en clair (DESIGN-160).
9. Active Contraste fort ou repasse le module Thèmes à éteint. **Attendu :** l'accueil d'avant, sans photo.

## Bandeau photo de Famille et Tout Familia (récit 113, règle 20)

1. Avec un thème photo, ouvre l'onglet Famille. **Attendu :** la photo du thème en bandeau en haut (environ 230 dp), le titre « Famille » en blanc dessus, puis la liste dans une carte blanche aux coins hauts arrondis qui chevauche le bas de la photo.
2. Fais défiler la liste. **Attendu :** le bandeau remonte avec le contenu, et le titre redevient foncé quand la barre de titre se colore.
3. Ouvre Tout Familia (le rond du milieu). **Attendu :** depuis la feuille v2 (19/12), une feuille crème par-dessus l'onglet, la photo reste derrière le voile (voir « Tout Familia en feuille »).
4. Avec Contraste fort, ou le module Thèmes éteint : ni bandeau ni carte blanche, l'écran d'avant.

## Réglages > Thème : galerie, étendue de la photo, crédits (récit 113, PR 3)

1. Touche ton avatar puis Apparence. **Attendu :** « Mieux lire » en premier (« Contraste fort », puis la police du texte), puis « Thème » : « Étendue de la photo » (Tout l'écran choisi) et 3 thèmes, celui choisi en premier. « Voir les autres thèmes » ouvre toute la galerie en 3 colonnes, « Voir moins de thèmes » la replie ; la vignette choisie a un liseré de sa couleur et une coche ronde ; sous chaque vignette, son nom et une pastille de couleur.
2. Touche une autre vignette. **Attendu :** la coche passe dessus, et l'accueil prend le nouveau thème au retour.
3. Choisis « Le haut seulement » et reviens à l'accueil. **Attendu :** la photo ne couvre que le haut et se fond dans le crème ; les cartes sont blanches et les titres de section bruns. Reviens sur « Tout l'écran » : la photo couvre de nouveau tout l'écran.
4. Ouvre « Crédits des photos ». **Attendu :** une ligne par photo, « Photo de … sur Unsplash · Licence Unsplash » ; un appui ouvre la page de la photo dans le navigateur. Ferme-le : il se replie.
5. Active Contraste fort, puis éteins le module « Thèmes au choix » dans Administration. **Attendu :** le Contraste fort reste appliqué.

## Thèmes au choix (récit 113, thèmes photo du 25/11 ; polices DESIGN-45 et 46)

1. Dans Administration > Modules, allume « Thèmes au choix ». Dans l'onglet Famille, **attendu :** une ligne « Apparence » apparaît sous les réglages.
2. Ouvre « Apparence ». **Attendu :** « Selon la saison » d'abord, coché, avec « En ce moment : » et le thème de la saison (Automne fin novembre), puis Mer de nuages, Alpes, Coucher de soleil, Noël, Automne, Lac de montagne, Lavande, Côte sauvage, chacun avec ses deux pastilles de couleur. Plus d'Argile, Olivier, Espagne, Hiver ni Nuit.
3. Touche « Lac de montagne ». **Attendu :** l'appli change tout de suite : fond crème, boutons pleins, titres et en-têtes de jour dans le bleu-vert foncé du thème, pastille de l'onglet actif bleu-vert pâle. Les cartes restent blanches, avec les coins et le relief d'Argile. Les couleurs des types et des membres ne changent jamais. (La photo de fond viendra avec la nouvelle page d'accueil.)
4. Dans « Mieux lire », en haut, allume « Contraste fort ». **Attendu :** fond blanc uni, bords noirs aux cartes, quel que soit le thème choisi ; sous « Photo et couleurs », une phrase dit que la photo est cachée. Éteins-le : le thème choisi revient.
5. Ferme complètement l'appli et rouvre-la. **Attendu :** le thème et « Contraste fort » sont gardés. Sur un autre téléphone, c'est « Selon la saison ».
6. Un téléphone qui était sur un ancien thème de couleur, après la mise à jour. **Attendu :** pas de plantage ; il passe en « Selon la saison ». S'il était sur « Contraste fort », il le garde, allumé à part.
7. Passe le téléphone en mode sombre. **Attendu :** les thèmes photo ne changent pas (DESIGN-160).
8. Sous les thèmes, « Police des titres » : Ronde, Élégante, Sobre, chaque nom écrit dans sa police. Touche « Élégante ». **Attendu :** les titres des écrans, des cartes et des jours changent tout de suite ; le reste du texte ne bouge pas.
9. Dans « Mieux lire », « Police du texte » : Normale, Très lisible. Touche « Très lisible ». **Attendu :** tout le texte courant (phrases, boutons, champs, onglets) passe dans une police aux lettres bien distinctes (I, l et 1 ; O et 0), à la même taille. Les titres gardent leur police.
10. Ferme et rouvre l'appli. **Attendu :** les deux polices choisies sont gardées.
11. En police à 130 %, puis à 200 %, avec Lac de montagne, Élégante et Très lisible, puis avec Coucher de soleil. **Attendu :** les titres passent à la ligne, mais rien n'est coupé.
12. Éteins le module. **Attendu :** l'appli revient à Argile avec ses polices d'origine (Ronde et Normale), et la ligne « Apparence » disparaît. Les choix restent gardés pour quand le module sera rallumé.

### Icône de l'appli

1. Installe la nouvelle version par-dessus l'ancienne. **Attendu :** l'appli s'ouvre depuis la liste des applis avec l'olivier. Si l'icône de l'écran d'accueil a disparu, ajoute-la de nouveau, une seule fois.
2. Dans « Apparence », touche « Terre ». **Attendu :** la question « Changer l'icône de l'appli ? » ; « Annuler » ne change rien. Recommence et touche « Changer l'icône » : l'appli reste ouverte. Va dans la liste des applis. **Attendu :** une seule Familia, avec l'arbre sur fond terracotta.
3. Ouvre Familia depuis cette nouvelle icône, puis touche une notification. **Attendu :** les deux ouvrent l'appli normalement.
4. Reviens dans « Apparence ». **Attendu :** « Terre » est cochée. Choisis « Or », puis « Olivier ». **Attendu :** à chaque fois, une seule icône dans la liste des applis.
5. Avec un fond d'écran d'Android 13 ou plus et les « icônes à thème » activées, **attendu :** l'arbre prend la couleur du téléphone, quelle que soit l'icône choisie.

## Utilisation (récit 1 nonies)

1. Avec le module « Utilisation » éteint, utilise l'appli quelques minutes, puis ouvre Administration > Utilisation. **Attendu :** rien n'est compté, et chacun apparaît « Jamais connecté ».
2. Allume « Utilisation (temps passé) » dans Administration > Modules. Passe 2 minutes sur Planning et 1 minute sur Cadeaux, mets l'appli en arrière-plan, puis rouvre-la. **Attendu :** dans Utilisation, tu es « Dernière visite : aujourd'hui », avec environ 2 min de Planning et 1 min de Cadeaux, et une ouverture aujourd'hui sur le graphique.
3. Quitte l'appli 1 minute, puis reviens. **Attendu :** le nombre d'ouvertures ne bouge pas, car un retour en moins de 5 minutes ne compte pas.
4. Sur le téléphone d'un adulte responsable d'un enfant qui a l'appli, **attendu :** une ligne « Temps de mes enfants » apparaît dans l'onglet Famille, avec le temps de cet enfant sur 7 et 30 jours, et rien d'autre. Un adulte sans enfant avec l'appli ne voit pas cette ligne.
5. Dans la console Firebase, ouvre `usage/<ton id>/days/<aujourd'hui>`. **Attendu :** seulement `day`, `opens`, `seconds` et `expireAt`, sans aucun titre, texte ou identifiant d'élément.

## Alerte de consommation (récit 1 sexies)

1. Avant d'ajouter le rôle « Lecteur Monitoring », ouvre Administration le lendemain de la publication. **Attendu :** la carte « Consommation » dit « Impossible de lire la consommation pour le moment. Familia réessaie toute seule, environ toutes les 3 heures. » Avant le premier matin, elle dit « Le premier relevé arrive demain matin, vers 8 h ».
2. Ajoute le rôle (docs/deploiement.md), puis attends le matin suivant. **Attendu :** la carte montre le relevé de la veille, avec les lectures, écritures et suppressions sur leurs parts gratuites, et un coût estimé du mois à 0,00 €.
3. Sur un autre téléphone que celui de l'admin principal, ouvre les réglages Android de Familia, puis **Notifications**. **Attendu :** pas de catégorie « Administration ».
## Ajouter à mon agenda (récit 30)

1. Allume « Ajouter à mon agenda » dans Administration > Modules. Ouvre un événement avec une heure et un lieu, puis touche « Ajouter à mon agenda ». **Attendu :** l'agenda du téléphone s'ouvre avec le titre, le lieu, la bonne heure, une durée d'une heure et la note « Créé depuis Familia ». Valide.
2. Fais la même chose avec un événement sans heure. **Attendu :** l'agenda propose un événement « toute la journée ».
3. Dans Anniversaires, touche l'icône d'agenda au bout d'une ligne. **Attendu :** « Anniversaire de … », toute la journée, répété chaque année.
4. Depuis un autre téléphone, modifie l'événement de l'étape 1. **Attendu :** la notification « Événement modifié » se termine par « Si tu l'as ajouté à ton agenda, mets-le à jour depuis Familia. »
5. Éteins le module. **Attendu :** plus de bouton ni d'icône d'agenda pour les autres membres, et la notification de modification ne parle plus d'agenda.

## Sondages (récits 2 bis et 2 ter)

1. Allume « Sondages » dans Administration > Modules. Dans le Planning, touche la carte « Sondages » en haut de la page (elle n'apparaît qu'avec un sondage en cours), ou « + Ajouter » > « Un sondage ». **Attendu :** la page « Sondages », vide, avec « Nouveau sondage ».
2. Touche « Nouveau sondage », garde « Trouver une date », écris une question, choisis 3 dates (une avec une heure), laisse « Toute la famille » cochée et une date de fin dans une semaine. Envoie. **Attendu :** le sondage apparaît dans « En cours » ; les autres téléphones reçoivent « Nouveau sondage ».
3. Sur le téléphone d'un parent, ouvre la notification. **Attendu :** le sondage s'ouvre sur « Ma réponse », avec une carte « Réponse de … » pour chacun de ses enfants. Réponds pour chaque date, puis touche « Envoyer ma réponse ». Essaie d'envoyer la réponse d'un enfant avec une date vide. **Attendu :** « Réponds pour chaque date. », rien n'est envoyé.
4. Regarde « Résultats » et « Par foyer ». **Attendu :** les noms sous chaque date, la date en tête marquée « En tête », un tableau par foyer avec ✓ ? ✗, et « Pas encore répondu : … ».
5. Sur le téléphone de l'auteur, touche « Choisir cette date » sous une date, garde le nom proposé et touche « Ajouter au planning ». **Attendu :** l'événement apparaît dans le Planning ; ceux qui ont dit oui sont inscrits « Je viens » ; le sondage passe dans « Terminés » avec « Date retenue : … » et « Voir l'événement ».
6. Fais un « Choix libre » avec 3 réponses, sans plusieurs réponses. Réponds sur deux téléphones, puis « Terminer le sondage ». **Attendu :** une seule réponse cochable à la fois ; « Résultat du sondage » arrive aux autres ; plus personne ne peut répondre.
7. Sur le téléphone d'un enfant avec l'appli, ouvre « Sondages ». **Attendu :** il répond, mais ne voit pas « Nouveau sondage ».
8. Supprime un sondage. **Attendu :** il disparaît partout, sans notification.

## Qui apporte quoi (récit 4 bis)

1. Allume « Qui apporte quoi » dans Administration > Modules. Ouvre un événement. **Attendu :** une partie « Qui apporte quoi » sous « qui vient », vide, avec une phrase d'exemple.
2. Écris « Le dessert », laisse « Je m'en charge » coché et touche « Ajouter à la liste ». Ajoute « Le pain » en décochant. **Attendu :** « Le dessert » montre « C'est moi qui l'apporte », « Le pain » montre « Personne pour l'instant » et un bouton « Je m'en charge ».
3. Sur un autre téléphone, ouvre le même événement. **Attendu :** les deux lignes, avec ton prénom sur le dessert ; il peut prendre le pain, pas le dessert, et ne voit pas la corbeille sur tes lignes.
4. Touche « Je ne peux plus » sur le dessert. **Attendu :** la ligne redevient libre partout.
5. La veille de l'événement, à 18 h. **Attendu :** le rappel finit par « Tu apportes : … » pour chacun ; celui qui a pris une ligne sans répondre « Je viens » le reçoit aussi.
6. Éteins le module. **Attendu :** la partie disparaît pour les autres membres, et le rappel ne parle plus de ce qu'on apporte.

## Lieux et « Rejoignez-moi » (récit 33)

1. Allume « Lieux et « Rejoignez-moi » » dans Administration > Modules. Ouvre l'Accueil. **Attendu :** une carte « Rejoignez-moi » en haut, avec « Dire où je suis ».
2. Touche « Dire où je suis », puis « Prendre ma position ». **Attendu :** Android demande la localisation, avec « Pendant l'utilisation de l'appli » (jamais « Toujours »). Accepte : l'adresse où tu es s'affiche.
3. Regarde « À qui ? ». **Attendu :** personne n'est coché, et « Envoyer » reste grisé. Touche « Mon foyer » : ton foyer se coche. Touche-le encore : tout se décoche. Coche une seule personne, écris un nom et un mot, puis « Envoyer ».
4. Sur le téléphone de la personne cochée. **Attendu :** une notification « Prénom : rejoins-moi » avec le lieu et le mot. L'appui ouvre l'Accueil, où la carte montre le lieu et « Itinéraire ». « Itinéraire » ouvre Google Maps ou Waze sur le bon point.
5. Sur ton téléphone, l'Accueil montre « Tu partages ce lieu jusqu'à … ». Touche « Ne plus partager ». **Attendu :** la carte disparaît des deux téléphones.
6. Recommence avec « Un autre endroit » : tape une adresse puis « Chercher » ; puis colle le lien « Partager » d'un lieu dans Google Maps. **Attendu :** l'adresse est trouvée ; avec le lien, le nom du lieu se remplit tout seul.
7. Refuse l'autorisation de localisation (Paramètres Android > Applis > Familia). **Attendu :** un message propose de choisir un autre endroit.
8. Ouvre un événement qui a un lieu. **Attendu :** un bouton « Itinéraire » sous le lieu.
9. Le lendemain, plus de 24 h après l'envoi. **Attendu :** la carte a disparu de l'Accueil.

## Partager vers une messagerie (récit 31, première partie)

Avant ces essais : « Publier Firebase » a publié la page des liens (Hosting), et le module « Partager vers une messagerie » est allumé dans Administration > Modules.

1. Ouvre un événement, puis touche l'icône **Partager** en haut. **Attendu :** le partage d'Android s'ouvre. Dans WhatsApp, le message montre une image Argile (titre, jour, heure, lieu, « Familia » en bas), puis un texte qui se lit seul et un lien `https://familia-93286.web.app/o/event/…`. Ni « qui vient », ni la note de l'événement.
2. Fais la même chose sur un sondage, puis sur un anniversaire du Planning (icône à droite de la ligne). **Attendu :** le sondage montre sa question, sans les réponses. L'anniversaire montre le prénom, le jour et l'âge, sans photo.
3. Sur un téléphone qui a la version famille, touche le lien reçu. **Attendu :** Familia s'ouvre directement sur l'événement, le sondage ou la page du membre.
4. Ouvre le même lien dans le navigateur d'un téléphone sans Familia. **Attendu :** une page Argile dit « Un événement de la famille », sans aucun titre, nom ni date, avec « Ouvrir dans Familia » et la phrase « Demande le lien d'installation… ». Aucun lien vers le Drive.
5. Avec la version de test, touche « Ouvrir dans Familia » sur cette page. **Attendu :** Android propose d'ouvrir Familia (test), puis l'élément s'ouvre.
6. Ouvre `https://familia-93286.web.app/o/event/` (sans identifiant). **Attendu :** la page dit que le lien n'est pas complet, sans bouton « Ouvrir ».
7. Éteins le module. **Attendu :** les icônes Partager disparaissent pour tout le monde sauf l'admin principal.

## Défi lancé par un foyer (récit 35 bis)

Avec le module « Arbre » visible (admin principal, ou module allumé), deux comptes du même foyer : un adulte et un enfant avec l'appli.

1. Administration > « Vie de la famille » > « Ordre des foyers » : mets ton foyer en premier, puis touche « Enregistrer l'ordre ». **Attendu :** ton foyer est en face du mois prochain, les autres suivent, un mois chacun.
2. À partir de 7 jours avant le mois prochain, ouvre l'Accueil. **Attendu :** la carte de l'arbre dit « C'est à vous de lancer le défi de … ! » avec « Préparer le défi ».
3. Avec le compte enfant, touche « Préparer le défi », choisis « Cuisine », un objectif, puis un nom, un emoji et une illustration. À l'aperçu, touche « Enregistrer pour le foyer ». **Attendu :** pas de bouton « Publier » ni « Passer notre tour » ; la phrase « Un adulte du foyer le publiera. »
4. Avec le compte adulte, rouvre le guide. **Attendu :** le brouillon de l'enfant est là. Touche « Publier le défi ». **Attendu :** le guide se ferme et la bannière disparaît de l'Accueil.
5. Avec un autre foyer, refais l'étape 2 au mois de son tour, puis touche « Passer notre tour » et confirme. **Attendu :** la bannière disparaît, et le défi du mois reste celui de Familia.

## Défis : comment ça marche (récit 65, interrupteur challengeDetails)

Après « Publier Firebase », allume « Défis expliqués » dans Administration > Modules.

1. Ouvre Défis et touche n'importe où sur la carte du défi. **Attendu :** une feuille « Comment ça marche » : ce qui compte, l'objectif (« 7 sur 20 »), la date de fin, ce qu'on gagne, puis « Ajouter ma photo » ou « Partager une actualité », ou « Défi réussi ». Aucun prénom.
2. Avant le 1er décembre, touche la carte du défi, puis celle de la question. **Attendu :** le principe, avec « Premier défi le 1er décembre. » et « Première question le lundi 30 novembre. »
3. Touche n'importe où sur la carte de la question (même interrupteur éteint). **Attendu :** l'écran pour répondre, ou les réponses si tu as déjà répondu.
4. Touche une tuile « Défi … réussi ». **Attendu :** l'explication de ce défi, avec « Défi réussi ».
5. Dans le guide « Préparer le défi », écris un mot à l'étape 3, puis publie. **Attendu :** le mot apparaît dans « Comment ça marche » pour toute la famille. Sans mot, le texte automatique.
6. Avec TalkBack, passe sur chaque carte. **Attendu :** TalkBack dit « bouton » et ce que fait la carte.

## Refonte, lot 5 : petits modules en tuiles (21/11)
1. « Rejoignez-moi » : trois tuiles (Où ?, Le lieu en quelques mots, À qui ?) et « Envoyer » en bouton noir fixé en bas. Un nom de plus de 60 caractères fait remonter l'écran à la tuile du nom.
2. Accueil : chaque lieu reçu ou partagé est une petite carte à bord fin, sans trait entre eux.
3. Lancer un défi : chaque étape est une tuile avec son aide, le type en puces, « Suivant » puis « Publier » en bouton noir en bas. « Garder en brouillon » reste sous la tuile.
4. Question de la semaine : la question dans une tuile d'en-tête, « Ta réponse » dans une tuile, « Répondre » en bas ; « Passer » et « Annuler » en boutons à contour.
5. « Qui est-ce ? » : « Publier une photo » en trois tuiles (La photo, Pour aider à deviner, La réponse), « Publier » en bas, l'écran remonte à la première erreur. Sur la page d'une photo, « Retirer la photo » a un contour rouge pâle.
6. Texte à 200 %, thème sombre et TalkBack sur ces écrans.

## Refonte, lot 1 : sections de l'événement en tuiles (21/11)
1. Ouvre un événement. « Covoiturage », « Qui apporte quoi » et « Rappels » ont un titre avec une icône carrée, comme les autres tuiles.
2. Covoiturage : chaque voiture est une petite carte à bord fin, « Je propose ma voiture » est un bouton à contour. Tous les boutons font au moins 56 dp.
3. Rappels : touche la tuile, pour un événement qui se répète, la fenêtre propose « Cette fois seulement » et « Toutes les fois » en deux puces, sans boutons radio ni trait.
4. Texte à 200 %, thème sombre : rien ne se chevauche.

## Refonte, lot 1 : sondages en tuiles (maquette lot-1-sondage, 21/11)

Sans interrupteur. À faire aussi en texte à 200 %, en thème sombre et avec TalkBack.

1. Planning > « + Ajouter » > « Un sondage ». **Attendu :** les tuiles « Type de sondage » (pilules Trouver une date, Choix libre), « La question », « Dates proposées », « Qui répond ? », « Fin des réponses ». « Envoyer le sondage » est le bouton noir en bas.
2. Dans « Dates proposées ». **Attendu :** une ligne par date avec une case « Jour », une case « Heure » et un rond ×. En dessous, « Ajouter une date » et « 2 sur 5 ». L'heure se retire avec « Sans heure » dans l'horloge.
3. « Qui répond ? ». **Attendu :** replié sur « Toute la famille » avec « Changer ». « Changer » ouvre les foyers ; cocher un foyer coche tout le foyer.
4. « Fin des réponses ». **Attendu :** les pilules Sans fin, Dans 3 jours, Dans une semaine, Autre jour (le calendrier), et la phrase dessous (« Jusqu'au … inclus »).
5. Touche « Envoyer le sondage » sans question. **Attendu :** l'écran remonte à « La question », avec l'erreur sous le champ.
6. Ouvre un sondage de dates. **Attendu :** une tuile d'en-tête (le type sur une pastille, la question, l'auteur et la fin, qui n'a pas répondu), puis « Ma réponse » : pour chaque date, les oui et peut-être, une barre lilas, « En tête » sur la première, et trois pilules Oui, Peut-être, Non. « Envoyer ma réponse » est le bouton noir en bas, puis « Réponse envoyée ».
7. Un parent : une tuile « Réponse de Noé » avec son propre bouton « Envoyer la réponse de Noé ».
8. L'auteur : « Terminer le sondage » en bouton à contour, « Supprimer » tout en bas avec un contour rouge pâle.

## Refonte, lot 1 : Entraide et actualités en tuiles (21/11)

Sans interrupteur. À faire aussi en texte à 130 % et 200 %, en thème sombre et avec TalkBack.

1. Ouvre un coup de main d'un autre. **Attendu :** une tuile avec le titre, le jour, le lieu et qui demande, puis la tuile « Où on en est ». « Je m'en occupe » est le bouton noir en bas de l'écran. Plus de trait de séparation.
2. Ouvre un de tes coups de main. **Attendu :** « Dupliquer » en bouton à contour, puis « Annuler la demande » tout en bas, avec un contour rouge pâle. Il demande toujours confirmation.
3. Ouvre un bon plan. **Attendu :** une tuile pour le bon plan, puis « Qui est intéressé ? ». « Ça m'intéresse » est le bouton noir en bas. Une fois touché, le bouton noir disparaît et « Ça ne m'intéresse plus » apparaît dans la tuile. Une bonne adresse : « Qui la recommande ? » et « Je recommande aussi ».
4. Ouvre un objet de « On se prête ». **Attendu :** la tuile de l'objet, puis « Où il est ». « Je voudrais l'emprunter », « D'accord » ou « Rendu » sont le bouton noir en bas. « Retirer l'objet » est tout en bas, avec un contour rouge pâle.
5. Dans les listes des bons plans et des objets, les filtres sont des pilules de 56 dp. Les actualités : la barre du haut commune, et la pilule « Les petits ».
6. « Publier une actualité ». **Attendu :** les tuiles « Ton actualité », « Photos (1 à 3) », « De qui est cette nouvelle ? » (des ronds par personne) et « En plus ». « Publier pour toute la famille » est le bouton noir en bas. Sans photo, l'écran remonte jusqu'à la tuile des photos.

## « Rejoignez-moi » revenu sur l'Accueil (l'admin, 20/11)

Sans interrupteur nouveau, derrière « Lieux ». Deux téléphones, A et B.

1. Sur A, « Dire où je suis », envoie ta position à B. **Attendu :** sur B, la notification « A : rejoins-moi ».
2. Sur B, touche la notification. **Attendu :** l'Accueil s'ouvre avec, tout en haut au-dessus des jours, la tuile « Rejoignez-moi » : le prénom, l'heure, le lieu, « Itinéraire » et « Street View ». Pas l'écran pour envoyer sa propre position.
   Même si l'Accueil de B était resté sur « Le fil » : il repasse sur « Aujourd'hui ».
3. Sur A, ouvre l'Accueil. **Attendu :** la même tuile avec « Tu partages ce lieu jusqu'à … » et « Ne plus partager ». Touche-le : la tuile disparaît sur A, et le lieu disparaît sur B.
4. Sans partage en cours, ou au bout de 2 h. **Attendu :** pas de tuile.

## Défi du mois de l'Accueil précisé (l'admin, 20/11)

Sans interrupteur. À partir du 1er décembre, quand un défi tourne.

1. Regarde la carte « Défi du mois » de l'Accueil, petite et grande. **Attendu :** sous le titre, une phrase qui dit quoi partager (en décembre : « Le sapin, les décorations, les préparatifs de Noël. »), sur deux lignes au plus.
2. Sous la jauge. **Attendu :** « 5 sur 20 · encore 22 jours » (le 10 décembre), « dernier jour » le 31. Défi réussi : « Défi réussi : l'arbre est en fleurs ! » sans les jours.
3. Avant le 1er décembre. **Attendu :** la carte dit toujours quand commence le premier défi, sans phrase ni jours.

## Commentaires sous un événement (récit 28)

Avant ces essais : « Publier Firebase » a publié les règles, l'index TTL et les fonctions, et le module « Commentaires sous les événements » est allumé dans Administration > Modules.

1. Ouvre un événement. **Attendu :** une partie « Commentaires » tout en bas, vide, avec une phrase d'exemple, un champ et « Publier le commentaire ».
2. Écris « Je prends le gâteau » et publie. **Attendu :** le commentaire apparaît avec ton prénom, le jour et l'heure ; le champ se vide.
3. Sur un autre téléphone qui a dit « Je viens », ouvre le même événement. **Attendu :** il voit ton commentaire, sans « Modifier » ni « Retirer ». Il a reçu une notification « Prénom a commenté « Titre » » ; l'appui ouvre l'événement.
4. Sur ton téléphone, touche « Modifier », change le texte et enregistre. **Attendu :** le nouveau texte partout, avec « · modifié ».
5. Sur l'autre téléphone, touche « Ne plus être prévenu des commentaires », puis écris un commentaire depuis le tien. **Attendu :** plus de notification là-bas. Le bouton devient « Être à nouveau prévenu des commentaires ».
6. Avec le compte d'un chef de famille, ouvre l'événement. **Attendu :** « Retirer » sur les commentaires des membres de son foyer seulement. L'admin principal peut tout retirer.
7. Écris plus de 30 commentaires (ou ouvre un événement qui en a). **Attendu :** les 30 plus récents, et « Voir les commentaires plus anciens » en haut qui montre les autres.
8. Supprime l'événement. **Attendu :** ses commentaires disparaissent aussi (console Firebase).
9. Éteins le module. **Attendu :** la partie disparaît pour tout le monde sauf l'admin principal, et seul l'admin principal reçoit encore les notifications.
10. Sous le champ « Ton commentaire » (un événement, une actualité ou une recette). **Attendu :** plus de phrase sur les surprises, et pas de compteur tant que le texte est court. À partir de 450 caractères, « 450 sur 500 caractères » apparaît ; on ne peut pas dépasser 500.

## Voir comme (PRD, rôles)

Avec le compte de l'admin principal.

1. Ouvre Famille > Administration. **Attendu :** une ligne « Voir comme… » avec une phrase d'explication. Touche-la. **Attendu :** la liste des autres membres, par prénom, avec leur photo.
2. Choisis un adulte d'un autre foyer. **Attendu :** l'appli repart de son premier onglet, sous un bandeau « Tu vois l'appli comme Prénom » avec « Quitter ». Les onglets et les modules sont les siens : un module encore en test n'apparaît plus.
3. Ouvre un événement et touche « Je viens ». **Attendu :** le message « Lecture seule en mode Voir comme », et la réponse ne change pas, ni ici ni sur un autre téléphone. Essaie aussi d'ajouter un événement, de commenter et de réserver un cadeau : même message, rien n'est écrit.
4. Ouvre Famille. **Attendu :** pas de menu Administration (le membre n'est pas admin principal), et les droits de ce membre (un chef voit ceux de son foyer).
5. Touche « Quitter ». **Attendu :** l'appli revient à ton compte, sur son premier onglet, avec Administration.
6. Ouvre Aide. **Attendu :** une rubrique « Si tu as besoin d'aide » dit que l'admin principal peut voir l'appli comme toi, sans rien modifier.
7. Avec le compte d'un autre membre, ouvre Administration si tu y as accès. **Attendu :** pas de « Voir comme… ».

8. Voir comme un membre qui prépare ton anniversaire, puis ouvre Cadeaux. **Attendu :** en haut, « Les listes où tu n'es pas invité restent cachées… ». La liste surprise pour toi n'apparaît pas, et l'écran ne tombe pas en erreur. Les listes où vous êtes invités tous les deux s'affichent, ainsi que « Mes envies » de chacun. Le carnet de cadeaux n'est pas proposé.
9. Ouvre Entraide. **Attendu :** les coups de main que ce membre voit, y compris les siens.
10. Si un écran tombe en erreur en mode Voir comme, c'est qu'il demande une donnée que le serveur refuse à l'admin (une liste sans lui, le carnet, les souvenirs privés). Ce n'est pas une fuite. Note l'écran pour qu'on le traite.

Avant le 20/11 : refais tout cet essai sur l'APK de publication, puisque « Voir comme » a changé la façon dont l'appli reçoit ses données (relecture de #112).

Limites connues de cette première partie : ce que le serveur cache à l'admin (le carnet de cadeaux, l'espace cadeau de son propre anniversaire) reste caché. Le message « Masqué : c'est ta surprise » et les demandes de coup de main viendront dans une deuxième partie.

## Partager Familia avec toute la famille (récit 1 bis bis, rév. 229)

Pas d'interrupteur : le bouton n'est là que pour l'admin principal, dans la version famille (`BuildConfig.FAMILY_RELEASE`, comme le fichier joint à l'invitation). Les autres adultes ne le voient plus.

1. Avec l'admin principal, touche ta photo en haut à droite, puis **Partager Familia**. **Attendu :** le partage d'Android s'ouvre, WhatsApp en tête s'il est installé.
2. Choisis WhatsApp. **Attendu :** le fichier « Familia.apk » est joint, et le message est déjà écrit : l'accueil, trois étapes (toucher le fichier joint), puis « Si ton adresse n'est pas inscrite, demande à » suivi du prénom de l'admin principal.
3. Sur un autre téléphone, touche le fichier reçu. **Attendu :** Android propose d'installer Familia (après avoir autorisé WhatsApp à installer des applis la première fois).
4. Avec l'admin principal, ouvre **Administration** et touche **Partager Familia**. **Attendu :** le même message.
5. Avec un autre adulte, même un chef de famille, touche sa photo. **Attendu :** pas de ligne Partager Familia.
6. Avec un compte enfant, touche sa photo. **Attendu :** pas de ligne Partager Familia.
7. En mode **Voir comme** un adulte. **Attendu :** pas de ligne Partager Familia (rien ne sort de l'appli dans ce mode).

## Aucune surprise sur l'écran verrouillé (audit 2.2)

1. Sur un téléphone neuf ou qui installe l'appli pour la première fois, réserve un cadeau pour ce membre depuis un autre compte, téléphone verrouillé. **Attendu :** l'écran verrouillé montre seulement « Familia » et le canal, sans le texte. Même chose pour une capsule qui s'ouvre.
2. Refais l'essai sur un téléphone **qui avait déjà l'appli** avant cette version. Android ne change pas la visibilité d'un canal déjà créé, c'est le serveur qui la demande alors à chaque notification. **Attendu :** le texte reste caché sur l'écran verrouillé. S'il s'affiche, désinstalle et réinstalle l'appli sur ce téléphone avant le 21 (ou, dans les réglages Android de Familia, mets le canal Cadeaux sur « Masquer le contenu sensible »).

## La semaine de la famille (récit 36)

Avec le module « Récap du dimanche » allumé, et deux comptes : un qui suit un voyage en cours, un autre décoché de ce voyage.

1. Un dimanche après 18 h, regarde les notifications. **Attendu :** une seule « La semaine de la famille », discrète, avec par exemple « 3 photos, 1 anniversaire à venir, défi à 40 %, 1 voyage en cours. »
2. Avec le compte décoché du voyage, lis la même notification. **Attendu :** elle ne parle pas de ce voyage.
3. Touche la notification. **Attendu :** l'écran « La semaine de la famille » s'ouvre, avec au plus 3 photos (une par jour où il y en a, de personnes différentes quand c'est possible, jamais choisies selon les cœurs), les anniversaires des 14 prochains jours, la jauge du défi et les voyages en cours. Aucun nombre de réactions, aucun nom sous les photos.
4. Touche une photo, puis reviens, puis touche un voyage. **Attendu :** l'Actualité, puis le voyage, s'ouvrent.
5. Réglages > Notifications : coupe « La semaine de la famille ». **Attendu :** le dimanche suivant, plus de notification pour ce compte.

## Il y a un an (récit 36)

Avec le module « Il y a un an » allumé, et une Actualité (ou une photo dans l'album d'un voyage) publiée le même jour, un an plus tôt. Pour l'essai, change la date du téléphone d'un an en avant.

1. Ouvre l'Accueil. **Attendu :** la carte « Il y a un an » montre l'Actualité (ou la photo de voyage), sans notification.
2. Touche-la. **Attendu :** l'Actualité, ou le voyage, s'ouvre.
3. Avec un compte qui ne suit pas ce voyage, ouvre l'Accueil. **Attendu :** pas de carte pour cette photo.
4. Touche « Ne plus me montrer ce souvenir ». **Attendu :** la carte disparaît (ou passe au souvenir suivant du même jour), et ne revient pas en rouvrant l'appli.

## Vœux d'anniversaire (récit 36)

Avec le module « Vœux d'anniversaire » allumé, un membre dont c'est l'anniversaire (sa date de naissance mise au jour du test), et deux autres comptes.

1. Après 10 h, regarde les notifications d'un autre compte. **Attendu :** « C'est l'anniversaire de … », « Envoie-lui tes vœux. » ; la personne fêtée ne la reçoit pas.
2. Touche la notification. **Attendu :** la fiche de la personne s'ouvre, avec « Cartes de vœux » et « Écris un mot à … ».
3. Écris un mot et touche « Envoyer ma carte ». **Attendu :** la carte s'affiche, signée « De … ». Aucun nombre de cartes nulle part.
4. Sur le téléphone de la personne fêtée. **Attendu :** une notification « … t'a envoyé une carte de vœux. » ; après une deuxième carte, une seule notification avec les deux prénoms.
5. Change ta carte, puis touche « Retirer ma carte ». **Attendu :** le texte change, puis la carte disparaît tout de suite, avec « Annuler » pour la remettre. Un mot commencé et pas envoyé est encore là quand on rouvre la fiche.
6. Le lendemain, rouvre la fiche. **Attendu :** les cartes sont toujours là, mais plus de champ pour écrire.
7. Réglages > Notifications : coupe « Vœux d'anniversaire ». **Attendu :** plus d'avis de vœux pour ce compte.
8. Ouvre les Actualités. **Attendu :** « 🎂 Joyeux anniversaire … ! » de Familia, avec un gâteau à la place de la photo de profil. Touche-la : les mêmes cartes de vœux s'affichent sous la nouvelle, avec le champ pour écrire le jour même.

## Une idée ? Un souci ? (récit 6 sexies)

Avant ces essais : « Publier Firebase » a publié les règles (Firestore et Storage) et les fonctions `onFeedbackSent`, `onFeedbackAnswered` et `onFeedbackRemoved`. Pas d'interrupteur.

1. Avec un compte qui n'est pas admin principal, ouvre **Famille** et touche **Une idée ? Un souci ?**. Choisis « Un problème », écris une phrase et touche **Envoyer**. **Attendu :** « Merci ! C'est envoyé à l'admin de la famille. »
2. Sur le téléphone de l'admin principal. **Attendu :** une notification « Souci signalé par … » avec le début du texte. La toucher ouvre **Retours**.
3. Ouvre **Administration**. **Attendu :** la ligne **Retours** montre « 1 nouvelle(s) ».
4. Touche **Retours**. **Attendu :** la demande est marquée « Un problème · Nouvelle », avec le prénom, la date, la version de l'appli, celle d'Android, le modèle du téléphone et « depuis Famille ».
5. Touche **Répondre**, choisis **Prévue**, écris « Pour la prochaine version » et touche **Enregistrer**. **Attendu :** la carte montre « Prévue » et « Réponse : Pour la prochaine version » ; le compteur d'Administration a disparu.
6. Sur le téléphone de l'auteur. **Attendu :** une notification « Ta demande est prévue » avec le mot. La toucher ouvre **Mes demandes**, qui montre la demande, son état et la réponse.
7. Avec ce même compte, ouvre **Famille > Aide**, puis **Une idée ? Un souci ?** en bas de la page. Envoie une idée. **Attendu :** dans **Retours**, elle porte « depuis l'Aide ».
8. Côté admin principal, supprime une demande. **Attendu :** elle disparaît de la liste, et de « Mes demandes » chez son auteur.
9. En mode **Voir comme**. **Attendu :** pas de ligne « Une idée ? Un souci ? », ni dans Famille ni dans l'Aide.
10. Avec un compte qui n'est pas admin principal, ouvre le formulaire, touche **Ajouter une capture d'écran** et choisis une capture. **Attendu :** elle s'affiche sous le texte, avec **Retirer la capture**. Envoie. **Attendu :** dans **Retours**, la capture s'affiche dans la carte ; elle n'est visible ni pour un autre membre ni dans un autre compte.
11. Mode avion, avec une capture. **Attendu :** au bout d'un moment, « L'envoi n'a pas marché », et le texte et la capture restent là. Sans capture, l'envoi part plus tard tout seul.
12. Dans **Retours**, touche **Copier pour Claude**, puis colle dans une note. **Attendu :** le type, la date, l'écran, le téléphone, l'état et le texte, sans le prénom de l'auteur.
13. Sur un retour avec capture, touche **Enregistrer la capture**. **Attendu :** « Capture enregistrée dans la galerie, album Familia ». Dans Galerie (ou Google Photos), l'album Familia contient la capture. Dans l'appli Claude, ouvre le projet, touche « + » puis Photos : elle y est. Sans capture, pas de bouton. Mode avion : « Capture non enregistrée ».

## Accueil plus calme (DESIGN-11, PRD rév. 205)
1. Thème Classique clair : au plus 4 blocs, dans cet ordre : « À faire pour moi » (en relief), « Cette semaine » (3 lignes et « Tout le planning › »), « Actualités ». Les cartes sont blanches, avec une pastille de couleur devant le titre quand il y en a une.
2. Sous les blocs, une rangée de puces : Anniversaires d'abord, puis la question, l'arbre, le diaporama (à partir du dernier dimanche du mois), les voyages, la prochaine occasion, « Il y a un an » et « Dire où je suis ». Une puce n'apparaît que si elle a quelque chose à dire.
3. Toucher « Anniversaires », « L'arbre », « Voyages » ou « Il y a un an » ouvre sa carte sous la rangée ; la toucher encore la referme. Une seule carte est ouverte à la fois. Les autres puces ouvrent leur écran.
4. Avec un deuxième téléphone, envoyer « Rejoignez-moi » : le lieu reçu apparaît en tête de « À faire pour moi », avec « Itinéraire ». Le bloc apparaît même sans autre chose à faire.
5. Thème sombre puis Contraste fort : les cartes gardent leurs teintes, et Contraste fort ses bordures.

## La bienvenue (récit 43)

**À garder éteint pour la démo du 21/11** : ce jour-là, toute la famille se connecte pour la première fois, et chacun recevrait une notification par nouvel arrivant. Ne l'allume qu'après, pour ceux qui arrivent plus tard.

Avec le module « La bienvenue » allumé, un membre ajouté qui ne s'est jamais connecté, et deux autres comptes.

1. Connecte-toi pour la première fois avec le compte du nouveau membre. **Attendu :** les autres comptes reçoivent « … vient d'arriver », « Dis-lui bonjour ! ». Le nouveau membre ne la reçoit pas.
2. Touche la notification. **Attendu :** la fiche du nouveau membre s'ouvre.
3. Déconnecte-toi, puis reconnecte-toi avec ce compte. **Attendu :** aucune nouvelle notification.
4. Fais de même avec un membre du foyer de test. **Attendu :** aucune notification.

## Le foyer de test caché (AUDIT-2, 22/12)

À faire une fois le foyer de test créé et marqué `isTest` (`docs/deploiement.md`, « Contrôle de la prod »).

1. Avec n'importe quel compte de la famille, ouvre Famille (liste et arbre), puis crée un événement « Pour certains ». **Attendu :** ni le foyer de test ni son membre n'apparaissent.
2. Avec le compte de l'admin principal, ouvre Administration, Famille. **Attendu :** sous les foyers, une ligne grise « Foyer de test », sans crayon ni corbeille.
3. Modifie un voyage que suit le membre de test, puis relance « Publier Firebase ». **Attendu :** les deux lectures de voyage sont toujours faites.

## Planning et fiche d'un événement (DESIGN-11)
1. Planning : les marges sur les côtés passent à 20 dp, la liste reste la même.
2. Fiche d'un événement : « Ajouter à mon agenda » et « Modifier » deviennent des liens « › ». Le seul bouton plein reste la réponse.
3. Module Dépenses allumé, sur un événement où tu as répondu « Je viens » : **Attendu :** le lien « Comptes de l'événement › » ouvre les comptes de cet événement. « Ajouter une dépense » les enrichit, et l'historique d'une dépense s'ouvre. Retour : la fiche de l'événement.
4. Même événement, réponds « Peut-être ». **Attendu :** le lien disparaît, sauf si tu es l'auteur de l'événement.
5. Avec un compte d'enfant, ou module Dépenses éteint : **Attendu :** jamais de lien « Comptes de l'événement ».

## Accueil : rien ne trahit une surprise (démo du 21/11)
1. Avec un compte A, créer une liste surprise pour B, datée dans 5 jours. Sur l'Accueil de B, et en Voir comme B depuis l'admin principal, aucune puce ne parle de cette liste.
2. B crée sa propre liste d'anniversaire datée dans 3 jours : sur son Accueil, la puce dit « Ton anniversaire · dans 3 jours », sans titre de liste, et ouvre ses envies.
3. Sur l'Accueil de A (lecteur de la liste de B), la puce montre le titre de la liste et le délai.
4. Sans voyage en cours ni à venir, la puce « Voyages » n'apparaît pas ; « Dire où je suis » reste la dernière puce.

## Famille : « Nos trésors » (DESIGN-11)
1. Onglet Famille, avec Recettes, Capsules et Arbre généalogique allumés : une seule ligne « Nos trésors » sous les membres. La toucher montre les trois entrées en retrait ; la toucher encore les cache. TalkBack lit « ouvert » ou « fermé ».
2. Éteindre les trois modules dans Administration : la ligne « Nos trésors » disparaît.
3. Les marges sur les côtés passent à 20 dp.

## Administration (DESIGN-11)
1. Administration : les marges sur les côtés passent à 20 dp, dans toutes les sections.
2. Les cartes « Consommation » et « Capsules restantes » ont leur titre avec la pastille en thème clair.

## Une phrase d'aide par écran au plus (DESIGN-11)
1. Administration : sous les titres de section, seule la phrase des modules reste (« Un module éteint est caché à la famille… »). Le « ? » en haut à droite explique les chefs, les foyers, le défi et le tour des foyers.
2. Rejoignez-moi : une seule phrase sous « Envoyer » (« Ta position est prise une seule fois… ») ; le reste est dans le « ? ».
3. Sauvegarde, Cadeaux reçus et « Une idée ? Un souci ? » : une seule phrase en tête.
4. Accueil, « ? » : l'aide parle des blocs et des puces.

## Le coin des petits (récit 43)

Avec le module « Le coin des petits » allumé, un compte adulte qui a un enfant dans son foyer, et un autre compte.

1. Publie une Actualité « Pour moi ». **Attendu :** pas d'interrupteur « Les petits ».
2. Publie-en une pour l'enfant, et allume « Dans « Les petits » ». **Attendu :** la carte porte l'étiquette « Les petits », dans le fil et sur sa page.
3. Avec l'autre compte, ouvre les Actualités et touche le filtre « Les petits ». **Attendu :** seules celles des petits restent. Touche-le encore : tout revient.
4. Éteins le module. **Attendu :** ni l'interrupteur, ni le filtre, ni l'étiquette pour les membres (l'admin principal voit toujours tout).

## Voir comme : aucune écriture à l'ouverture
1. Admin principal : Administration › Voir comme › un membre. Naviguer dans tous les onglets : aucun message « Lecture seule » n'apparaît tant qu'on ne touche aucun bouton d'action.
2. Quitter Voir comme : les notifications arrivent toujours sur le téléphone de l'admin (il n'a pas été inscrit pour le membre regardé).

## Le petit geste du jour (récit 43)

Avec le module « Le petit geste du jour » allumé, deux comptes adultes.

1. Avec le premier compte, publie une Actualité avec une photo. **Attendu :** sur l'Accueil du second compte, le bloc « À faire pour moi » montre « La photo de … attend ta réaction » et « Voir la photo ».
2. Touche « Voir la photo », puis réagis. **Attendu :** de retour sur l'Accueil, la ligne a disparu. Aucune notification n'est partie.
3. En « Voir comme », ouvre l'Accueil d'un membre. **Attendu :** la ligne s'affiche pour lui, et rien n'est écrit.
4. Éteins le module. **Attendu :** plus de ligne pour les membres.

## À découvrir (AVIS-19)
Avec l'interrupteur « À découvrir » allumé (l'admin principal le voit même éteint). Pour essayer avant le 30/11, mets la date du téléphone au lundi 30/11/2026 ou après.
1. Lundi 30/11 : l'Accueil montre « À découvrir » en 4e bloc, après « Actualités », avec « La question de la semaine ». **Attendu :** « Essayer » ouvre la question de la semaine.
2. Reviens sur l'Accueil. **Attendu :** la carte a disparu, et elle ne revient pas après avoir fermé l'appli.
3. Avec un autre compte, touche « Plus tard ». **Attendu :** la carte disparaît pour ce compte seulement.
4. Lundi 07/12 : **Attendu :** « Sondages et Qui apporte quoi ». L'Entraide est sautée, car le tuto la montre déjà.
5. En Voir comme : **Attendu :** pas de « Plus tard », et « Essayer » ouvre le module sans cacher la carte du membre regardé.
6. Avant le 30/11 ou interrupteur éteint : **Attendu :** pas de carte. Aucune notification n'est envoyée.

## Photos : envoi refusé par le serveur (après #167 et « Publier Firebase »)
1. Ajoute une photo à un voyage dont tu es participant, à une recette que tu as écrite et à l'album d'un événement où tu as dit « je viens ». **Attendu :** les trois passent.
2. Sur ces trois cas, si une photo échoue : **Attendu :** le message dit si la photo est illisible, si le serveur l'a refusée, ou si c'est le réseau.
3. Limites connues (une règle Storage ne lit que deux documents en production) : l'admin principal ne peut pas ajouter de photo à la recette de quelqu'un d'autre (« refusée par le serveur »). Quand il retire la photo d'un autre sans être le créateur du voyage ou de l'événement, la photo disparaît bien de l'écran, mais son fichier reste stocké jusqu'à la suppression du voyage ou de l'événement.

## « Qui est-ce ? » (récit 43, interrupteur whoIsIt)
1. Allume l'interrupteur, puis Famille > « Qui est-ce ? » > « Publier une photo » : une vieille photo, un indice, qui est dessus et l'année. **Attendu :** la photo s'ouvre, avec ta réponse et « Personne n'a encore deviné ».
2. Avec un autre compte : la puce « Qui est-ce ? » apparaît sur l'Accueil. Devine. **Attendu :** la réponse et les devinettes s'affichent juste après, sans score.
3. « Je ne sais pas » : **Attendu :** la réponse s'affiche aussi.
4. « Ne plus me montrer » : **Attendu :** la puce disparaît sur ce téléphone.
5. En Voir comme : **Attendu :** on lit, mais on ne devine pas, on ne publie pas et on ne retire rien.
6. Sur ta photo, « Modifier l'indice ou la réponse », change les deux, « Enregistrer ». **Attendu :** la page et la tuile de la gazette montrent le nouvel indice, avant comme après le dévoilement, et les réponses déjà données restent. Sur la photo d'un autre : pas de bouton.

## Le petit geste du jour dans « À faire pour moi »
Avec l'interrupteur « Le petit geste du jour » allumé, et une Actualité avec photo publiée par un autre membre, sans ta réaction.
1. Accueil : **Attendu :** une ligne dans « À faire pour moi », sous ce que « Rejoignez-moi » t'a envoyé et au-dessus des réponses à donner, avec un trait entre chaque partie.
2. Touche le lien. **Attendu :** l'Actualité s'ouvre.
3. Sans rien d'autre à faire : **Attendu :** le bloc « À faire pour moi » s'affiche quand même, avec la ligne seule.

## Un sondage voté reste sur l'Accueil
1. Réponds à un sondage depuis « À faire pour moi ». **Attendu :** il reste dans le bloc, avec « Tu as voté · en tête : … (n voix) », et l'ouvrir montre les résultats.
2. Un sondage dont la date de fin est passée depuis moins de 2 jours : **Attendu :** « Terminé · en tête : … » (ou « retenu : … » si l'auteur a choisi). Au-delà de 2 jours, il disparaît.

## Des sondages faciles à trouver (BUG-1)
1. Planning : en tête de page, une carte « Sondages », avec une pastille qui compte les sondages qui attendent ta réponse (récit 75). TalkBack lit le nombre.
2. Accueil : un bloc « Sondages » après « Cette semaine ». **Attendu :** d'abord ceux où tu n'as pas répondu (« Sondage de … · à toi de répondre »), puis ceux où tu as voté. « Nouveau sondage » pour un adulte, et « Tous les sondages ».
3. Sans aucun sondage à montrer : **Attendu :** pas de bloc Sondages.
5. Avec 4 blocs (À faire, Cette semaine, Sondages, Actualités) et la carte « À découvrir » de la semaine (dès le 30/11) : **Attendu :** « À découvrir » devient la première puce, et la toucher ouvre sa carte sous la rangée.
4. « À faire pour moi » ne liste plus les sondages.

## Les recettes faciles à trouver
1. Famille : en haut, « Nos trésors » avec les tuiles Recettes, Arbre, Capsules et Qui est-ce ?, chacune seulement si son module est allumé. Avec les quatre, elles vont sur deux rangées de deux. **Attendu :** chaque tuile ouvre son écran. Avec un seul module allumé, la tuile prend toute la largeur.
2. Avec un autre compte, ajoute une recette. **Attendu :** sur ton Accueil, la puce « Nouvelle recette : … » ouvre cette recette. Elle disparaît 7 jours après. L'auteur ne la voit pas.

## « Quoi de neuf ? » (récit 6 septies)
Il faut une version publiée avec un fichier dans `docs/whats-new`, et un téléphone qui avait déjà l'appli.
1. Installe la mise à jour, puis ouvre l'appli. **Attendu :** la feuille « Quoi de neuf ? » montre les cartes de la version, les plus récentes d'abord, et on passe de l'une à l'autre en glissant.
2. « Essayer » : **Attendu :** l'écran de la carte s'ouvre, et la feuille ne revient pas à l'ouverture suivante.
3. « Plus tard » : **Attendu :** la feuille revient à l'ouverture suivante, puis plus jamais.
4. Sur un téléphone neuf : **Attendu :** le tuto, puis rien. La feuille ne s'ouvre pas.
5. Une carte d'un module éteint : **Attendu :** absente. Allume le module dans Administration, ferme et rouvre l'appli : **Attendu :** la carte apparaît.
6. Avec un compte enfant : **Attendu :** le texte pour enfant, et aucune carte réservée aux adultes.
7. En Voir comme : **Attendu :** aucune feuille.
8. Aide, ou menu de l'avatar, puis « Quoi de neuf ? » : **Attendu :** toutes les versions, la plus récente en haut.

## Ma photo en haut à droite (DESIGN-12)
1. Sur chacun des 5 onglets : **Attendu :** ta photo (ou tes initiales) à droite de la barre du haut, après le « ? ». TalkBack lit « Mon compte et réglages ».
2. Touche-la. **Attendu :** une feuille s'ouvre avec, dans l'ordre : Ma fiche, Apparence, Notifications, Aide, Vérifier les mises à jour, « Une idée ? Un souci ? », puis Partager Familia pour l'admin principal seulement. Une ligne absente veut dire que son module est éteint.
3. Avec le compte de l'admin principal : **Attendu :** « Administration » en dernier, après un trait. Avec un autre compte, pas de ligne Administration.
4. Avec un parent d'un enfant qui a l'appli (pas l'admin) : **Attendu :** « Temps de mes enfants » dans la feuille.
5. Touche une ligne. **Attendu :** la feuille se ferme et l'écran s'ouvre.
6. Onglet Famille : **Attendu :** « Nos trésors » puis les membres, et plus aucun réglage en bas.
7. En « Voir comme » : **Attendu :** ni « Partager Familia » ni « Une idée ? Un souci ? » dans la feuille.

## Joindre une recette dans « Qui apporte quoi »
Avec les modules « Qui apporte quoi » et Recettes allumés, et au moins une recette dans le carnet.
1. Un événement, « Qui apporte quoi » : touche « Joindre une recette ». **Attendu :** le choix d'une recette, avec la recherche par titre.
2. Choisis-en une sans rien avoir écrit. **Attendu :** « Recette jointe : … » et le titre de la recette dans le champ. « Retirer la recette » l'enlève.
3. Ajoute la ligne. **Attendu :** la ligne montre « Voir la recette », qui ouvre la recette. Pareil sur un autre téléphone.
4. Module Recettes éteint : **Attendu :** ni « Joindre une recette » ni « Voir la recette ».

## « Pensez à moi » retiré (PRODUIT-136)

Après « Publier Firebase », puis le nouvel APK.

1. Accueil, « + ». **Attendu :** plus de « Penser à quelqu'un », les autres choix sont là comme avant.
2. Administration > Modules. **Attendu :** plus de ligne « Pensez à moi ».
3. Réglages du téléphone > Applis > Familia > Notifications. **Attendu :** plus de catégorie « Pensez à moi ».
4. Ouvre la fiche d'un membre. **Attendu :** rien sur « Pensez à moi », la fiche s'affiche comme avant.

## La photo d'un événement (récit 44)

Avec le module « Plus de photos » allumé, après « Publier Firebase », et un autre compte.

1. Crée un événement et touche « Ajouter une photo », puis « Prendre une photo ». **Attendu :** la photo s'affiche en large dans le formulaire, avec « Changer la photo » et « Retirer la photo ».
2. Enregistre. **Attendu :** la photo en bandeau en haut de la fiche, au-dessus du titre, une vignette sur la ligne du Planning et dans « Cette semaine » sur l'Accueil. Pareil sur l'autre téléphone.
3. Modifie l'événement et choisis une autre photo dans la galerie. **Attendu :** la nouvelle photo partout après l'enregistrement.
4. « Retirer la photo » demande une confirmation. Enregistre. **Attendu :** plus de bandeau ni de vignette, la ligne garde son icône habituelle.
5. Avec un compte qui ne peut pas modifier l'événement : **Attendu :** aucune photo à ajouter, la fiche montre seulement le bandeau.
6. Module éteint. **Attendu :** ni photo dans le formulaire, ni bandeau, ni vignette.

## L'ordre d'« À découvrir » (AVIS-19 partie 2)
Avec le compte de l'admin principal et le module « À découvrir » allumé.
1. Administration : **Attendu :** une section « Ordre d'« À découvrir » » avec les 7 modules, chacun avec sa semaine (« Semaine du 30 novembre »…). Entraide dit « Déjà dans le tuto, pas de semaine » tant que son module est allumé.
2. Monte « Recettes » en premier. **Attendu :** les semaines se recalculent, et « Enregistrer l'ordre » apparaît. Touche-le.
3. Dès le 30/11, sur un autre téléphone : **Attendu :** la carte de la première semaine est celle des recettes.

## Partager un anniversaire depuis la liste
Avec le module Partager allumé.
1. Cadeaux, « Tous les anniversaires » : **Attendu :** sur chaque ligne, un bouton Partager après « Ajouter à mon agenda ». TalkBack lit « Partager l'anniversaire de … ».
2. Touche-le. **Attendu :** la feuille d'Android, avec l'image, « Anniversaire de … : … ans le … » et le lien. Rien sur les listes ni les cadeaux.
3. Module éteint : **Attendu :** pas de bouton.


## Une surprise reste cachée en « Voir comme »
1. Avec l'admin, prépare une liste surprise pour un membre A, dont l'admin est lecteur.
2. « Voir comme » A, puis ouvre le lien partagé de cette liste (ou une notification qui y mène). **Attendu :** « Liste introuvable », comme pour A sur son téléphone. La liste ne s'affiche pas.
3. « Voir comme » un autre lecteur de la liste. **Attendu :** la liste s'ouvre.

## Le Planning à 200 %
1. Réglages Android, taille de police au maximum. Planning : **Attendu :** la barre du haut n'a plus que le titre « Planning », le « ? » et ta photo. La carte « Sondages » en tête de page reste lisible, et TalkBack lit « Sondages » et le nombre en attente (récit 75).
2. Taille normale : **Attendu :** pareil, la carte « Sondages » en tête de page.

## Partager une actualité ou un coup de main (récit 31)
Avec l'interrupteur « Partager » allumé :
1. Ouvre une actualité d'un adulte avec une photo, touche Partager en haut : l'image porte la photo, le message donne le début du texte et le lien.
2. Ouvre l'actualité d'un enfant d'un autre foyer : l'image part sans la photo. Celle de ton enfant part avec.
3. Ouvre un coup de main que tu as demandé à toute la famille, encore ouvert : Partager donne le titre et le moment, sans le lieu ni la note. Le bouton n'apparaît pas sur une demande faite à quelques personnes seulement, ni une fois la demande prise, ni sur celle de quelqu'un d'autre.

## Une photo dans un coup de main (l'admin 16/11)
1. Demande un coup de main, touche « Ajouter une photo », prends la photo d'un QR code ou choisis-la dans la galerie, puis envoie.
2. Sur un téléphone prévenu, ouvre la demande : la photo est entière, sans être coupée. Touche-la : elle s'ouvre en grand sur fond noir, prête à être scannée. « Fermer » revient à la demande.
3. Sur le téléphone d'un membre non prévenu, la demande n'apparaît pas, et la photo non plus.
4. Modifie la demande, touche « Retirer la photo », enregistre : elle disparaît pour tout le monde.

## « Demander un coup de main » refait (récit 76, DESIGN-48 A)
1. Entraide, « Demander un coup de main » : une seule page sur le fond du thème, avec le rond blanc « Retour » et six tuiles blanches à bord lilas. Le bouton noir reste en bas et compte les personnes : « Envoyer à 3 personnes ».
2. « De quoi as-tu besoin ? » : Garde, Trajet ou Autre. La tuile choisie est lilas pâle, avec un contour noir et une coche.
3. « Ta question » : laisse-la vide et touche Envoyer. Le message rouge s'affiche sous le champ, et l'écran remonte jusqu'à lui.
4. « Précisions » : tape « @ », puis les premières lettres d'une personne cochée dans « Qui prévenir ». Choisis-la : son prénom passe en gras. Une personne non cochée n'est pas proposée. Envoie : elle reçoit « … t'a nommé dans « … » » au lieu de la notification habituelle.
5. « Quand » : touche « Demain », puis « Autre jour » pour ouvrir le calendrier. « De » et « À » ouvrent l'horloge, et la croix retire l'heure.
6. « Où » (après « Publier Firebase ») : comme pour un événement, « Chez un foyer », « Une adresse » ou « Autre ». Choisis un foyer qui a une adresse dans ses Coordonnées, envoie, puis ouvre la demande : le nom du foyer et « Itinéraire » s'affichent. Une ancienne demande avec un lieu écrit s'ouvre sur « Autre », son texte intact.
7. « Pour qui » (parent seulement) : la photo choisie est nette et cochée, les autres sont pâlies.
8. « Qui prévenir » : « Toute la famille » coche tout le monde. La case d'un foyer est cochée, vide ou à moitié cochée. Un parent toujours prévenu porte un cadenas et « · toujours », et ne se décoche pas.
9. Modifie une demande : le bouton devient « Enregistrer ».
10. Police à 130 % : les tuiles Garde, Trajet et Autre passent sur deux lignes, et les jours vont à la ligne. À 200 %, tout défile. TalkBack lit les titres des tuiles comme des titres.

## L'écran Défis (R1 bis, maquette R7)

1. Ouvre « Défis » depuis Tout Familia. En haut, la carte noire : « DÉFI DE DÉCEMBRE », le défi, la jauge jaune et « On le réussit ensemble, sans classement ». Avant décembre : « Premier défi le 1er décembre ».
2. Défi lancé par un foyer : « Ajouter ma photo » ouvre une actualité liée au défi. Si c'est au tour de ton foyer : « Préparer le défi ».
3. Carte blanche « QUESTION DU LUNDI » : la question et le nombre de réponses, jamais qui. Sans réponse de ta part : « Tu réponds pour les voir » et « Répondre ». Avant le 30/11 : « Première question le lundi 30 novembre ».
4. « Nos souvenirs gagnés ensemble » : l'arbre et ses feuilles, un souvenir par défi réussi, puis « À venir ». Rien n'appartient à une seule personne.
5. Arbre ou question éteints dans Administration : leur carte disparaît de l'écran.
6. Police à 200 % : tout défile.

## Les sondages d'un événement (récit 2 quater)
Avec l'interrupteur « Sondages » allumé :
1. Ouvre un événement de ton foyer et touche « Lancer un sondage » : les invités de l'événement sont déjà cochés. Envoie un sondage de date.
2. Reviens sur la fiche : le sondage y apparaît, avec les réponses puis le résultat une fois terminé. Il est aussi dans la liste « Sondages ».
3. Supprime l'événement : le sondage reste dans « Sondages », marqué Terminé, et personne ne reçoit de notification de résultat.

## « Lancer le diaporama » dans chaque album (R1 bis, DESIGN-18)

1. Ouvre l'album d'un voyage, d'un événement ou du mois avec au moins 2 photos : « Lancer le diaporama » est sous le titre. Avec une seule photo, il n'y est pas.
2. Touche-le : les photos défilent sur fond noir, de la plus ancienne à la plus récente, toutes les 4 secondes, en fondu, puis recommencent. L'écran ne s'éteint pas pendant ce temps.
3. « Pause » s'arrête sur la photo, « Reprendre » repart. « Fermer » ou le bouton retour revient à l'album.

## L'écran Albums (R1 bis, Tout Familia)

1. Ouvre « Albums » depuis Tout Familia : les voyages que tu suis et les événements qui te concernent, de la dernière année, avec au moins une photo, du plus récent au plus ancien. Chaque ligne montre la dernière photo, le nombre de photos et le mois.
2. Touche un album : il s'ouvre, avec « Lancer le diaporama ».
3. Sous « Les mois » : un mois par mois de ces albums. Touche-le : le diaporama du mois s'ouvre.
4. Un voyage à venir, ou un album sans photo, n'apparaît pas. Sans aucun album : « Les premiers souvenirs arrivent bientôt », avec « Voir les voyages ».
5. Voyages ou albums d'événements éteints dans Administration : leurs albums disparaissent de la liste.

## Le voyage en chemin illustré (R1 bis, maquette R6)

1. Ouvre un voyage en cours. En haut, sur le ciel bleu : le nom du voyage et qui part, puis la frise des jours (« Jour 1 », « dim 15 »…). Le jour d'aujourd'hui est en noir.
2. Dessous, le paysage : le chemin passe par 4 jours au plus. Les jours passés sont des ronds noirs, le jour choisi est jaune avec l'étiquette « Aujourd'hui, » et le lieu de sa première étape, les jours à venir sont en pointillés.
3. Touche un autre jour dans la frise : le chemin, la carte du jour et le carnet suivent. Aujourd'hui garde un contour noir.
4. Carte du jour : « Jour 3 : » et les lieux du jour, puis « 18 photos » (ouvre l'album), « Carnet » (descend au carnet du jour) et « Comptes » (seulement si tu pars et que les comptes sont allumés).
5. Le carnet du jour montre les étapes de ce jour, avec « Bien arrivé ». Un hébergement de plusieurs nuits apparaît chaque jour. Un jour sans étape dit « Rien de noté ce jour-là ».
6. Un voyage pas encore commencé s'ouvre sur son premier jour, un voyage fini sur son dernier.
7. TalkBack : chaque jour de la frise se lit « Jour 3, mardi 17 novembre » ; le paysage n'est pas lu.
8. Police du téléphone à 200 % : tout défile, rien ne passe sous le bouton « Ajouter une étape ».
9. Interrupteur éteint : l'écran du voyage revient à l'ancienne présentation.

## La petite histoire d'une recette (récit 47, partie 1)

Interrupteur « Livre de recettes » allumé dans Administration, après « Publier Firebase ».

1. Modifie une de tes recettes : sous les étiquettes, « Sa petite histoire (facultatif) ». Écris deux phrases et enregistre. **Attendu :** l'histoire apparaît en italique sous le titre de la recette.
2. Plus de 600 caractères : « Texte trop long ». La recette n'est pas enregistrée.
3. Sous « Photos du plat », aucune case « Un enfant est sur une des photos » (retirée le 17/11), avec ou sans photo.
4. Interrupteur éteint : ni le champ, ni l'histoire. Une histoire déjà écrite n'est pas perdue quand on modifie la recette.

## La photo d'une envie (récit 44)

Avec les modules « Plus de photos » et « Liste unique » allumés, après « Publier Firebase », et le compte d'une autre personne.

1. Dans « Mes envies », ajoute une envie avec « Ajouter une photo ». **Attendu :** une vignette sur la carte de l'envie, et la photo en large quand on l'ouvre. L'autre compte la voit aussi.
2. Avec l'autre compte, ajoute une idée avec une photo dans « Surprise pour … » de la première personne. **Attendu :** la famille voit la photo, mais la personne fêtée ne voit ni l'idée ni la photo.
3. Modifie l'envie et retire sa photo, après confirmation. **Attendu :** plus de vignette.
4. Supprime une envie qui avait une photo. **Attendu :** elle disparaît, et sa photo aussi (le serveur la retire).
5. Module éteint. **Attendu :** ni bouton photo, ni vignette.

## La présentation « R1 bis » (spec DESIGN du 17/11)

Seule présentation depuis DESIGN-29 / PRODUIT-131 : l'interrupteur « Nouvelle présentation » et l'ancien Accueil sont retirés.

1. Ouvre l'**Accueil**. **Attendu :** « Bonjour » et ton prénom en titre, puis « + », « ? » et ta photo en haut ; la frise des 7 jours à partir d'aujourd'hui, aujourd'hui entouré.
2. Touche un autre jour de la frise. **Attendu :** il passe en noir, aujourd'hui garde son contour, et la carte dessous montre ce jour : heure, trait de couleur, quoi. Un jour vide dit « Rien de prévu. Une journée tranquille. ».
3. Un jour avec 2 événements ou plus. **Attendu :** un petit rond avec le nombre en haut à droite de la case. TalkBack lit « Mercredi 18, 2 événements ».
4. Un événement auquel tu n'as pas répondu. **Attendu :** une carte dans « À faire » avec « J'y vais » et « Non ». Touche « J'y vais » : la carte disparaît, et l'événement te compte parmi ceux qui viennent.
5. Touche « + ». **Attendu :** Un événement, Une photo, Une actualité, Une envie (2 × 2), Un coup de main sur toute la largeur, puis Annuler. « Une photo » ouvre le choix de l'album ; les autres choix ouvrent leur formulaire. Voyages et albums d'événements éteints : « Une photo » disparaît et « Un coup de main » rejoint la grille.
6. Touche « Tout Familia ». **Attendu :** la feuille, la loupe en haut à droite, puis les modules en ronds sous S'organiser, Se faire plaisir et Se souvenir.
7. Onglet **Famille**. **Attendu :** « Nous N, en M foyers », une carte de couleur par foyer avec tous ses membres, puis « Nos trésors ». Deux prénoms qui commencent par la même lettre ont deux lettres dans leur pastille.
8. Onglet **Planning**. **Attendu :** « Semaine » d'abord, la frise du lundi au dimanche, les flèches changent de semaine, « Aujourd'hui » revient à cette semaine. Sous un événement avec des « oui » : les petites pastilles de ceux qui viennent (6 au plus, puis « +N »).
9. En Classique clair, regarde le fond. **Attendu :** de petits pépins discrets ; en Contraste fort, aucun motif. L'onglet allumé est dans une pilule jaune.
10. Taille de police à 130 % puis 200 % : la frise défile de côté, rien ne passe sous la barre du bas.
11. Sur une tablette (ou en paysage large) : le rail de navigation à gauche, « + » en tête sur l'Accueil, l'Accueil sur deux colonnes.
12. Dans Administration > Modules. **Attendu :** plus de ligne « Nouvelle présentation ».

## Bons plans dans Entraide (récit 45)
Avec l'interrupteur « Bons plans » allumé (l'admin principal le voit toujours) :
1. Entraide : **Attendu :** deux onglets en haut, « Coups de main » et « Bons plans ». Interrupteur éteint, pour un autre membre : l'onglet Entraide comme avant, sans onglets.
2. Bons plans, « Publier » : le rappel « Pas de mot de passe ni de code de porte ici. » est en tête. Le dernier jour est dans 7 jours ; le calendrier ne propose que d'aujourd'hui à dans 3 mois. Publie avec un titre, un lien tapé court (exemple.fr) et une photo. **Attendu :** la carte dit « Jusqu'au … », ton prénom, le site du lien.
3. Ouvre-le avec un autre membre, touche « Ça m'intéresse ». **Attendu :** « Intéressés : Moi », puis le bouton « Ça ne m'intéresse plus ». Le lien s'ouvre dans le navigateur.
4. Avec un enfant qui a l'appli : **Attendu :** il voit les bons plans et touche « Ça m'intéresse », mais n'a pas de bouton « Publier ».
5. L'auteur ou l'admin principal : « Modifier » et « Supprimer » (demande confirmation). Les autres n'ont pas ces boutons.
6. Le lendemain vers 18 h : **Attendu :** une notification « Nouveau bon plan » (ou « 2 nouveaux bons plans ») sur le canal Coups de main, pour les autres membres seulement.

## Bonnes adresses (récit 45)
Avec l'interrupteur « Bons plans » allumé :
1. Bons plans, « Publier » : **Attendu :** le choix « Un bon plan » ou « Une bonne adresse ». Choisis l'adresse : nom, catégorie (obligatoire), ville, téléphone, lien, « Pourquoi tu la conseilles ». Pas de date ni de photo.
2. **Attendu :** la section « Bonnes adresses » sous les bons plans, avec la recherche et les catégories. « ecully » trouve « Écully » ; toucher deux fois une catégorie les montre toutes.
3. Avec un autre adulte, ouvre l'adresse : « Recommandée par » l'auteur, puis « Je recommande aussi » ajoute « Moi ». « Appeler le … » ouvre le téléphone.
4. Avec l'auteur ou un enfant : **Attendu :** pas de bouton « Je recommande aussi ». Aucune notification pour une bonne adresse.

## Ajouter une envie depuis une autre appli (récit 50)

Interrupteur « Ajouter une envie depuis une autre appli » (wishFromShare) allumé, avec « Cadeaux ».

1. Dans le navigateur, sur une page de boutique, touche « Partager ». « Ajouter à mes envies » apparaît dans la liste des applis. Touche-le.
2. La feuille s'ouvre avec le titre et le lien de la page. Rien n'est lu sur la boutique : pas de photo ni de prix pré-remplis.
3. Sous « C'est pour qui ? », « Pour moi » est choisi. Enregistre : l'envie est dans « Mes envies ».
4. Recommence et choisis « Une idée pour… » quelqu'un d'autre. La phrase « … ne verra pas cet article » s'affiche. Enregistre : l'idée est dans sa liste « Surprise pour … ».
5. Avec le compte de cette personne, ouvre Cadeaux : l'idée n'apparaît nulle part.
6. Avec le compte d'un enfant, partage un lien : il n'y a pas « C'est pour qui ? », l'envie va dans ses propres envies.
7. Éteins l'interrupteur, ouvre Familia puis reviens au navigateur : Familia n'est plus dans « Partager ».

## Cadeau commun avec un membre du foyer (récit 73)

Pas d'interrupteur : c'est actif dès le nouvel APK, après « Publier Firebase ». Il faut trois téléphones : le tien, celui de ta compagne (même foyer) et celui d'un adulte d'un autre foyer.

1. Sur ton téléphone, ouvre « Mes envies » et touche « Ajouter une envie ». **Attendu :** sous la note, « Cadeau commun avec… (facultatif) » propose « Personne » (choisi) puis chaque membre de ton foyer, enfants compris, et personne d'un autre foyer.
2. Choisis ta compagne, écris « Un barbecue » et enregistre. **Attendu :** l'envie porte « Cadeau commun avec » suivi de son prénom.
3. Sur le téléphone de ta compagne, ouvre ses envies. **Attendu :** en bas, sous « Cadeaux communs », « Un barbecue » avec « Cadeau commun avec » suivi de ton prénom. Un toucher ouvre tes envies.
4. Sur le téléphone de l'autre foyer, ouvre tes envies et réserve « Un barbecue » (« Je le prends »). **Attendu :** la réservation tient, comme pour une envie seule.
5. Sur ton téléphone puis sur celui de ta compagne, rouvre tes envies. **Attendu :** ni l'un ni l'autre ne voit que « Un barbecue » est réservé, ni par qui. Ta compagne voit toujours les réservations de tes autres envies.
6. Sur le téléphone de ta compagne, ouvre « Un barbecue » depuis tes envies et touche « Modifier ». **Attendu :** « Cadeau commun avec » suivi de ton prénom, sans choix à changer, et pas de bouton « Supprimer ». Change le prix et enregistre : ça tient.
7. Sur ton téléphone, ouvre « Un barbecue » et touche « Modifier ». **Attendu :** « Cadeau commun avec » suivi de son prénom, sans choix à changer : une fois enregistré, le cadeau commun reste, sinon ta compagne verrait qui l'a réservé.

La révélation du lendemain de l'occasion range l'envie offerte dans « On m'a offert » des deux, et chacun est prévenu : vérifiable seulement à la date, pas pendant l'essai.

## Mon budget cadeaux (récit 57)

Interrupteurs « Budget cadeaux » (giftBudget) et « Carnet de cadeaux » allumés, avec « Cadeaux ».

1. Avec un compte adulte, réserve sur une liste un article avec un prix (30 €), et prends une part de 25 € dans un cadeau commun, tous deux pour Noël.
2. Ouvre « Mes cadeaux à offrir » et choisis Noël. La carte « Mon budget pour Noël 2026 » dit « 55 € déjà prévus ».
3. Touche « Fixer mon budget » et mets 100. La carte dit « Il te reste 45 € sur 100 € », avec une jauge.
4. Touche « Ajouter un achat fait ailleurs » : le formulaire s'ouvre sur Noël, déjà « Acheté ». Note un livre à 15 € pour quelqu'un et enregistre. La carte dit « Il te reste 30 € ».
5. Mets le budget à 50 : le texte et la jauge passent en orange (« 20 € de plus que tes 50 € »), sans fenêtre ni notification.
6. Avec le compte de la personne du livre, et avec celui de l'admin principal : rien de ce budget ni de cet achat n'apparaît, et l'article réservé n'a pas changé.
7. Avec le compte d'un enfant : pas de carte « Mon budget ».
8. Éteins l'interrupteur : la carte disparaît, les budgets par personne restent comme avant.

## Faire le livre de recettes (récit 47, partie 2)

Interrupteur « Livre de recettes » allumé, avec des recettes dont certaines ont une photo, une étiquette et une histoire.

1. Recettes : en haut de la liste, « Faire le livre de recettes ». Il n'apparaît pas sur la liste « Ses recettes » d'un membre.
2. L'écran montre la couverture (titre « Les recettes de la famille », modifiable, et l'année), le choix de la photo de couverture, puis toutes les recettes cochées. « Tout décocher » puis « Tout cocher » marchent ; sans recette cochée ou sans titre, « Faire le livre » est grisé.
3. Touche « Faire le livre » : la feuille de partage d'Android s'ouvre avec livre-de-recettes-2026.pdf. Enregistre-le et ouvre-le.
4. **Attendu dans le PDF :** une couverture, un sommaire par étiquette (la première de chaque recette, « Autres recettes » à la fin) avec les numéros de page, puis une recette par page : titre, « De … · Notée par … · Pour 6 personnes », l'histoire en italique, la photo, les ingrédients et les étapes. Une longue recette continue sur la page suivante.
5. EXPERT-2 : une recette qui vient d'un enfant, quand tu n'es pas un de ses adultes : un dessin de bol à la place de la photo. Une photo prise par un enfant, elle, va dans le livre de tout le monde.
6. Mode avion avec des photos jamais vues : le livre se fait quand même, avec des dessins.

## Faire l'affiche de l'arbre (récit 53)

Interrupteur « Affiche de l'arbre » allumé, avec un arbre qui relie au moins trois générations, dont un enfant de ton foyer et un enfant d'un autre foyer, chacun avec une photo de profil.

1. Arbre généalogique : en haut, « Faire l'affiche de l'arbre ». **Attendu :** absent quand l'interrupteur est éteint, et en « Voir comme ».
2. L'écran montre le titre « L'arbre de la famille » (modifiable) et l'année, puis « À partir de qui ? » avec « Toute la famille » et une ligne par personne qui a des enfants, et enfin la feuille (A4 ou A3) et « Mettre les photos », cochée. Sans titre, « Faire l'affiche » est grisé.
3. Touche « Faire l'affiche » : la feuille de partage d'Android s'ouvre avec arbre-de-la-famille-2026.pdf. Enregistre-le et ouvre-le.
4. **Attendu dans le PDF :** une seule page en paysage. En haut, un bandeau argile avec le titre et l'année. Ensuite, une rangée par génération, les plus âgés en haut : un rond par personne (sa photo, ou son initiale), son prénom et son **année** de naissance seulement. Les couples sont côte à côte, reliés par un trait, et des traits descendent des parents vers leurs enfants.
5. EXPERT-2 : l'enfant de ton foyer a sa photo, et l'enfant de l'autre foyer a son initiale. Refais l'affiche avec un adulte de l'autre foyer : c'est l'inverse.
6. « … et ses descendants » : seuls la personne, ses descendants et leurs partenaires apparaissent, et la personne est tout en haut. Décoche « Mettre les photos » : il ne reste que des initiales. Choisis A3 : même dessin, sur une page plus grande.
7. Mode avion avec des photos jamais vues : l'affiche se fait quand même, avec des initiales.

## Mode présentation (récit 48), retiré le 18/11

Le Mode présentation a été retiré le 18/11 (PRODUIT-132). Après « Publier Firebase » et le nouvel APK :

1. Ouvre **Administration**. **Attendu :** plus de carte « Mode présentation », ni de bandeau au-dessus des onglets. Le groupe s'appelle « Démo » et ne garde que « Voir comme… ».
2. Fais se connecter un compte pour la première fois. **Attendu :** la famille reçoit « … vient d'arriver », comme hors présentation.
3. Si le mode était allumé avant la mise à jour, rien n'est plus retenu : une actualité, un commentaire ou une annonce de l'admin partent comme d'habitude.

## Le planning dans mon agenda (récit 49)

Avec un compte adulte, un compte enfant et un ordinateur. « Publier Firebase » doit être passé, et l'interrupteur « Planning dans mon agenda » allumé dans Administration.

1. Touche ta photo en haut à droite. **Attendu :** « Voir dans mon agenda » apparaît sous « Notifications ». Avec le compte enfant, et dans « Voir comme », il n'apparaît pas.
2. Touche-le, puis « Créer mon lien ». **Attendu :** le lien s'affiche, avec « Copier le lien », « M'envoyer le lien » et les étapes pour Google Agenda.
3. Touche « M'envoyer le lien » et envoie-le-toi par mail. Sur l'ordinateur, suis les étapes 2 à 4. **Attendu :** un agenda « Familia » apparaît avec les événements du planning, aux bonnes heures. Seulement ce qui te concerne (toute la famille, ton foyer, toi et tes enfants) : pas les rendez-vous d'un autre foyer. Aucune occasion de cadeau, aucune réservation.
4. Dans Familia, crée un événement. **Attendu :** il arrive dans Google Agenda dans les heures qui suivent (Google décide quand il relit).
5. Touche « Nouveau lien », puis confirme. **Attendu :** le lien change. Colle l'ancien dans la barre d'adresse de l'ordinateur : il répond « 404 ». L'agenda ajouté avec l'ancien lien ne se met plus à jour.

## On se prête dans Entraide (récit 51)
Avec l'interrupteur « On se prête » allumé (l'admin principal le voit toujours) :
1. Entraide : **Attendu :** un onglet « On se prête » après « Coups de main » (et « Bons plans » s'il est allumé). Interrupteur éteint, pour un autre membre : pas d'onglet « On se prête ».
2. Sans objet : **Attendu :** « Rien à se prêter pour l'instant ».
3. Avec des objets : **Attendu :** chaque carte dit la catégorie, le nom, puis « Prêté par … » (ou « À moi ») et « Disponible », « Demandé par … » ou « Chez … depuis le 12/12 ». Tape « racl » : seul l'appareil à raclette reste. « Disponible » ne garde que les objets libres.
4. « Ajouter un objet » (adulte) : nom, catégorie, note, photo facultative. Sans nom ni catégorie : **Attendu :** « Donne un nom à l'objet. » et « Choisis une catégorie. ». Enregistré : **Attendu :** la carte « À moi · Disponible ». Un enfant n'a pas le bouton.
5. Un autre adulte ouvre l'objet, touche « Je voudrais l'emprunter », choisit ou non des dates, puis « Demander ». **Attendu :** le propriétaire reçoit tout de suite « On voudrait t'emprunter quelque chose » ; la fiche dit « Tu l'as demandé. … va te répondre. » et propose « Retirer ma demande ».
6. Le propriétaire ouvre la fiche. **Attendu :** « … voudrait te l'emprunter. », avec « D'accord » et « Pas cette fois ». « D'accord » : l'autre reçoit « C'est d'accord » et la carte dit « Chez … depuis le … ». « Pas cette fois » : l'autre reçoit « Pas cette fois », et l'objet redevient disponible.
7. Prêté : le propriétaire ou l'emprunteur touche « Rendu ». **Attendu :** « Disponible », sans notification.
8. Un enfant ouvre un objet. **Attendu :** il voit où il est, sans aucun bouton.
9. Une date de retour dépassée de 3 jours : **Attendu :** vers 18 h, un seul « Petit rappel » à l'emprunteur, jamais un second.
10. Touche une notification d'emprunt (demande, réponse ou rappel). **Attendu :** la fiche de l'objet s'ouvre. Interrupteur éteint pour ce membre : rien ne s'ouvre.

## On y va ensemble (récit 52)

Avec trois comptes : Camille (adulte), Inès (adulte, responsable de Noé, enfant sans l'appli) et Sam. « Publier Firebase » doit être passé, et l'interrupteur « Covoiturage » allumé dans Administration.

1. Avec Camille, ouvre un événement de demain et réponds « Je viens ». **Attendu :** la rubrique « On y va ensemble » apparaît sous les réponses, avec « J'ai des places ».
2. Touche « J'ai des places », mets 2 places, « Annecy » et 10 h 30, puis « Proposer ». **Attendu :** la carte « Ma voiture » dit « 2 places libres sur 2 », « Départ : Annecy, 10 h 30 », avec « Itinéraire ».
3. Avec Inès, touche « Qui monte ? » sur la voiture de Camille, coche « Toi » et Noé, puis OK. **Attendu :** Camille reçoit tout de suite « Inès et Noé montent avec toi », avec « C'est complet ». Même la nuit, la notification sonne.
4. Avec Sam, touche « J'ai besoin d'une place ». **Attendu :** « Cherchent une place : Sam » s'affiche. La voiture est pleine, donc Sam n'a pas « Je monte ».
5. Avec Camille, touche la croix à côté de Noé. **Attendu :** Inès reçoit « Camille ne peut plus t'emmener ».
6. Avec Inès, réponds « Je ne viens pas ». **Attendu :** Inès disparaît de la voiture, et Camille reçoit « Inès ne monte plus avec toi ».
7. Le soir à 18 h, la veille. **Attendu :** le rappel de Camille dit « Tu emmènes… », et celui de chaque passager « Tu pars avec Camille ».
8. Avec Camille, touche « Retirer ma proposition », puis confirme. **Attendu :** les passagers reçoivent « Camille ne prend plus sa voiture ».

## Événements qui reviennent (récit 54)

Avec deux comptes : Camille (adulte) et Inès (adulte). « Publier Firebase » doit être passé, et l'interrupteur « Événements qui reviennent » allumé dans Administration.

1. Avec Camille, ajoute « Piscine » un mardi, puis touche « Se répète ». **Attendu :** les choix « Chaque semaine, le mardi », « Toutes les 2 semaines, le mardi », « Chaque mois, le 12 » (selon la date), « Chaque mois, le 2e mardi », « Chaque année, le 12 … ».
2. Choisis « Chaque semaine », puis « Se termine » : « Après un nombre de fois », 1. Touche « Enregistrer ». **Attendu :** le message rouge sur la fin. Mets 6, puis « Enregistrer ».
3. **Attendu :** le Planning montre 6 mardis « Piscine ». Inès reçoit une seule notification, qui finit par « Puis chaque semaine. ».
4. Avec Inès, réponds « Je viens » au deuxième mardi seulement. **Attendu :** les autres mardis n'ont pas sa réponse.
5. Avec Camille, ouvre le troisième mardi, change le lieu, « Enregistrer », puis « Cette fois seulement ». **Attendu :** seul ce mardi a le nouveau lieu.
6. Ouvre le quatrième mardi, change l'heure, « Enregistrer », puis « Celle-ci et les suivantes ». **Attendu :** les mardis 4 à 6 ont la nouvelle heure, le troisième garde son lieu à lui.
7. Ouvre le deuxième mardi, « Supprimer », puis « Cette fois seulement ». **Attendu :** il disparaît du Planning, et Inès, qui venait, reçoit qu'il est annulé.
8. Ouvre le cinquième mardi, « Supprimer », puis « Celle-ci et les suivantes ». **Attendu :** les mardis 5 et 6 disparaissent, les autres restent.
9. Dans « Voir dans mon agenda », mets à jour Google Agenda. **Attendu :** chaque mardi restant y est un événement à lui.
10. Éteins l'interrupteur. **Attendu :** « Se répète » ne s'affiche plus sur un nouvel événement, mais un mardi existant demande toujours « Cette fois seulement » ou « Celle-ci et les suivantes ».

## « Qui prévenir » rangé par foyer (règle du 17/11)

Avec deux comptes adultes de foyers différents, et un compte enfant.

1. Entraide, « Demander un coup de main ». **Attendu :** sous « Qui prévenir », le raccourci « Tout le monde », puis les adultes rangés par foyer, ton foyer d'abord. Chaque foyer a sa propre case.
2. Coche la case d'un foyer. **Attendu :** tous ses adultes sont cochés. Décoche un seul adulte : la case du foyer est à moitié cochée. Touche-la encore : tout le foyer est coché, puis décoché.
3. Avec le compte enfant, demande un coup de main. **Attendu :** son parent est marqué « Toujours prévenu pour un enfant » et reste coché, même si tu décoches son foyer.

## Mise à jour du 20 au soir (démo du 21)

But : passer le téléphone de l'admin principal de la version installée aujourd'hui à la version figée du 20 au soir, sans rien perdre. Fais-le d'abord sur le deuxième téléphone de test, puis sur le tien.

Ce que dit le code, vérifié le 17/11 :
- L'appli n'a aucune migration au démarrage. Les données sont dans Firebase, et le téléphone n'en garde qu'une copie pour le mode hors ligne.
- La seule migration côté serveur (la liste unique) ne part que quand l'interrupteur « Liste unique » change dans Administration. Une mise à jour de l'appli ne la déclenche pas, et « Publier Firebase » non plus.
- La nouvelle version a le même nom (`fr.familia.app`) et la même clé de signature : Android l'installe par-dessus et garde la connexion. L'APK de test (`fr.familia.app.test`) est une autre appli : il ne remplace rien.

Répétition sur le code, le 17/11 : de la version publiée le 17/11 à 15 h 35 (numéro 298) jusqu'à main.
- **Connexion :** gardée. Aucune clé de connexion ne change entre les deux.
- **Réglages des notifications :** ils sont dans Firebase, pas sur le téléphone. L'ancienne version n'écrivait « Calme la nuit » que quand le membre touchait ce bouton lui-même. Un membre qui n'y a jamais touché n'a donc rien d'écrit, et la nouvelle version l'allume pour lui. Celui qui l'avait éteint le garde éteint. Ce choix est lu de la même façon par l'appli, par les notifications et par les rappels (#308, #312).
- **Cache des photos et liens :** gardés. La nouvelle version note pour la première fois à qui appartiennent ces traces (#306). Au premier lancement, rien n'est encore noté, donc elle ne vide rien. Elle videra seulement si un autre membre se connecte ensuite sur ce téléphone.
- **Copie hors ligne :** gardée, car c'est le même nom d'appli.
- **Brouillons :** un formulaire laissé à moitié rempli (événement, membre, envie…) est perdu à la mise à jour, comme quand Android ferme l'appli. Termine ou annule tes formulaires avant de mettre à jour.
- **« Quoi de neuf ? » :** les 4 cartes (la question de la semaine, Qui est-ce ?, les recettes, On se prête) sont parties dans la version du 17/11. Après la mise à jour du 20, la feuille ne montre que les cartes pas encore vues sur ce téléphone. Si tu as déjà touché « C'est parti » le 17, elle ne s'ouvrira pas, et c'est normal. Les membres qui installent l'appli le 21 voient le tuto, pas la feuille. Pour revoir les cartes : menu de l'avatar, « Quoi de neuf ? ».

Avant de commencer :
1. Note la version installée : onglet **Famille**, tout en bas.
2. Note trois repères : le nombre d'événements de la semaine dans Planning, une liste d'envies avec ses lignes, et la dernière actualité.
3. Dans **Administration**, note quels modules sont allumés.

La mise à jour :
4. Lance « APK de publication » (voir [mise-a-jour.md](mise-a-jour.md)), puis « Publier Firebase » s'il y a eu des fusions qui touchent Firebase.
5. Ferme Familia, puis rouvre-la. **Attendu :** la carte blanche « Une nouvelle version est prête ». S'il n'apparaît pas, onglet **Famille**, « Vérifier les mises à jour ».
6. Touche « Mettre à jour », puis « Mettre à jour » dans la fenêtre d'Android. **Attendu :** la barre d'avancement, puis l'installation. Aucune demande de connexion Google après l'installation.
7. Rouvre Familia. **Attendu :** tu arrives directement sur l'Accueil, connecté, sans écran de connexion.
8. Onglet **Famille**, tout en bas. **Attendu :** le nouveau numéro de version.
9. Vérifie tes trois repères. **Attendu :** les mêmes événements, les mêmes lignes, la même actualité.
10. **Administration**. **Attendu :** les mêmes modules allumés qu'à l'étape 3. Aucun ne s'est allumé tout seul.
11. **Attendu :** si tu n'as pas encore vu les cartes, la feuille « Quoi de neuf ? » s'ouvre une fois (4 cartes au plus). Touche « C'est parti ». Ferme et rouvre l'appli : elle ne revient pas.
12. Sur le deuxième téléphone, encore en ancienne version, ouvre Familia. **Attendu :** il voit les mêmes données et peut toujours répondre à un événement. Puis mets-le à jour à son tour.
13. Coupe le réseau (mode avion), rouvre Familia. **Attendu :** le bandeau « Hors ligne » et les données, sans écran d'erreur.

Si quelque chose ne va pas à l'étape 7 (écran de connexion) ou 9 (données absentes), ne désinstalle pas l'appli : note la version, fais une capture et préviens [DEV]. Désinstaller effacerait la copie hors ligne, mais pas les données, qui restent dans Firebase.

## Notre année en famille (récit 55)

Avec l'interrupteur « Notre année » allumé dans Administration. Avant le 26/12, seul l'admin principal voit le récit : il montre l'année en cours jusqu'à aujourd'hui (date simulée). Un autre membre ne voit rien avant le 26/12.

1. Actualités, avec le compte de l'admin principal. **Attendu :** en haut du fil, « Revoir notre année 2026 ». Avec un autre compte, avant le 26/12 : pas de bouton.
2. Touche-le. **Attendu :** un récit plein écran, avec des traits en haut pour les pages et « Page 1 sur … ». La première page dit « Notre année 2026 ».
3. Touche la droite de l'écran. **Attendu :** la page suivante. La gauche revient en arrière, et le bouton retour d'Android aussi.
4. Les pages, dans l'ordre et seulement s'il y a de quoi les remplir : les chiffres de la famille (actualités, moments vécus ensemble, coups de main rendus), une photo par mois au plus, en variant les foyers (jamais choisie au nombre de réactions), le voyage le plus long déjà fini, les enfants nés dans l'année, une question de la semaine avec trois réponses, puis « Merci à toute la famille ». **Attendu :** aucun prénom n'est classé ni compté, et rien ne parle de cadeaux, de réservations ni de capsules.
5. Masque pour toi une actualité avec photo, très aimée, puis rouvre le récit. **Attendu :** sa photo n'y est plus.
6. Dernière page, « Fermer ». **Attendu :** retour à Actualités.
7. Interrupteur éteint. **Attendu :** pas de bouton « Revoir », même pour l'admin principal.

## Une photo dès la création d'une recette

1. Onglet Famille > Recettes > « Ajouter une recette ». Remplis le titre, les ingrédients et les étapes.
2. Plus bas, sous « Photos du plat », touche « Ajouter une photo du plat ». Le sélecteur de photos d'Android s'ouvre, sans demander de permission. Choisis 2 photos.
3. Les 2 photos s'affichent en petit, chacune avec « Retirer la photo ». Le bouton dit maintenant « Ajouter des photos (encore 1) ». Après une 3e photo, il disparaît.
4. Touche « Enregistrer ». Le bouton affiche « Envoi de la photo 1 sur 2… », puis la recette s'ouvre avec ses photos dans « Photos du plat ».
5. Sans réseau : la recette s'enregistre quand même. Les photos ne partent pas ; tu peux les ajouter plus tard depuis la recette.
6. Ouvre une recette existante et touche « Modifier » : pas de champ photo dans le formulaire, les photos se gèrent sur la recette elle-même.

## « Notre année en famille » sur l'Accueil

Avec l'interrupteur « Notre année en famille » allumé.

1. Entre le 26/12 et le 10/01, ouvre l'Accueil. **Attendu :** « Notre année 2026 » en fin de liste, juste au-dessus de la barre « Tout Familia ».
2. Touche-la. **Attendu :** l'écran de l'année s'ouvre.
3. Hors de ces dates, avec n'importe quel compte, l'admin principal compris : **Attendu :** pas de puce sur l'Accueil (PRD rév. 259).
4. « Tout Familia », famille « Se souvenir ». **Attendu :** « Notre année ». L'admin principal l'y trouve toute l'année, pour l'essayer. Les autres l'y trouvent à partir du 26/12.
5. Interrupteur éteint, avec un autre compte : **Attendu :** ni puce, ni entrée dans le tiroir.

## Actualités : envoi de la photo sur un réseau faible ou coupé

1. Publier une actualité avec 2 photos, réseau normal. Une barre se remplit au-dessus du bouton « Envoi de la photo 1 sur 2… », puis l'actualité apparaît une seule fois dans le fil.
2. Recommencer en mode avion avant de toucher « Publier ». La barre reste en attente et la phrase « Plus de réseau : l'envoi reprendra tout seul dès son retour » s'affiche. Couper le mode avion sans toucher l'écran : l'envoi repart seul et l'actualité arrive une seule fois.
3. Recommencer et passer en mode avion pendant l'envoi de la photo 2. La phrase apparaît, puis l'envoi reprend tout seul au retour du réseau. Vérifier dans le fil : une seule actualité, avec ses 2 photos.
4. Pendant un envoi, toucher « Annuler l'envoi » : le formulaire revient avec le texte et les photos, rien n'est publié. Toucher « Publier » : l'actualité part une seule fois.
5. Si l'envoi échoue avec le réseau (rare), le message dit que le texte et les photos sont gardés. Toucher « Publier » de nouveau : une seule actualité au bout.

## Photos orphelines des actualités (lecture seule)

Le rapport part chaque dimanche vers 4 h, avec la tâche `arrivalReminder`. Il ne supprime rien.
1. Console Firebase, **Functions**, `arrivalReminder`, **Journaux**, et chercher « orphanPhotos ».
2. La ligne « orphanPhotos (lecture seule) : N photo(s) orpheline(s) sur M, X Ko, rien n'est supprimé » donne le bilan. Les lignes « serait supprimée … » donnent les chemins, 50 au plus.
3. Attendu : quelques photos au plus, celles d'un envoi annulé. Une photo d'une actualité visible dans l'appli ne doit jamais y figurer. Si c'est le cas, le signaler.

## Me le rappeler (récit 56)

Avec deux comptes : Camille (adulte) et Inès (adulte). « Publier Firebase » doit être passé, et l'interrupteur « Mes rappels » allumé dans Administration (l'admin principal le voit toujours).

1. Avec Camille, ouvre un événement à 15 h, demain. **Attendu :** sous les réponses, la ligne « Me le rappeler », « Aucun rappel ».
2. Touche-la. **Attendu :** « C'est privé : toi seul le vois. », puis « 1 h avant », « 3 h avant », « Le matin à 8 h », « 2 jours avant », « 1 semaine avant ». Coche « 1 h avant » et « Le matin à 8 h », puis « Enregistrer ». **Attendu :** la ligne dit « 1 h avant, le matin à 8 h ».
3. Avec Inès, ouvre le même événement. **Attendu :** « Aucun rappel » : elle ne voit pas les rappels de Camille.
4. Le lendemain, à 8 h puis vers 14 h. **Attendu :** Camille reçoit « Aujourd'hui : … », puis « Dans 1 h : … », à 30 minutes près. Toucher la notification ouvre l'événement.
5. Un événement « Journée » : **Attendu :** ni « 1 h avant » ni « 3 h avant ».
6. Un événement qui revient : coche « 2 jours avant », choisis « Toutes les fois », puis « Enregistrer ». **Attendu :** les autres fois disent « Toutes les fois : 2 jours avant ». Sur l'une d'elles, décoche tout avec « Cette fois seulement » : elle dit « Aucun rappel », les autres gardent le leur.
7. Change l'heure de l'événement de l'étape 2 à 17 h. **Attendu :** le rappel arrive vers 16 h, pas vers 14 h. Supprime l'événement : **Attendu :** aucun rappel.
8. Avec Inès, Notifications, « Rappels quand je viens » : coche « 1 h avant ». Réponds « Je viens » à un événement. **Attendu :** sa ligne dit « Par défaut : 1 h avant », et le rappel arrive. Réponds « Peut-être » : plus de rappel.
9. Dans « Voir comme » : **Attendu :** pas de ligne « Me le rappeler », ni de « Rappels quand je viens ».
10. Interrupteur éteint, avec un compte qui n'est pas l'admin principal : **Attendu :** ni la ligne ni la section, et aucun rappel n'arrive.

## Démo du 21 : album, diaporama, recettes, arbre et Qui est-ce ? sur un réseau faible

À faire sur un téléphone qui a déjà ouvert ces écrans une fois avec un bon réseau, puis sur un téléphone qui ne les a jamais ouverts. Pour un réseau bridé : réglages du téléphone, Réseau mobile, Type de réseau préféré « 2G seulement » (ou s'éloigner de la box), Wi-Fi coupé.
1. Réseau bridé, ouvre l'album d'un voyage puis « Voir les photos ». **Attendu :** les miniatures déjà vues s'affichent tout de suite ; les autres montrent le fond argile, puis arrivent une à une. Jamais de case blanche ni de plantage.
2. Touche une photo. **Attendu :** une petite roue tourne au milieu tant que la photo arrive, puis la photo s'affiche. Glisse vers la suivante : elle est souvent déjà là.
3. Lance le diaporama. **Attendu :** chaque photo reste 4 secondes ; une photo qui ne vient pas montre la roue, et une photo qui ne peut pas charger montre le dessin d'une image puis laisse la place à la suivante au bout d'environ 1,5 seconde. Le diaporama ne se fige jamais.
4. Passe en mode avion, diaporama ouvert. **Attendu :** les photos déjà vues continuent de défiler ; les autres montrent le dessin et sont sautées. Coupe le mode avion sans toucher l'écran : au tour suivant, les photos sautées s'affichent.
5. Mode avion, ouvre Recettes, une recette et ses photos. **Attendu :** la liste et la recette déjà vues s'affichent, le bandeau « Hors ligne » est en haut, les photos déjà vues sont là, les autres montrent le dessin. Au retour du réseau, elles arrivent seules.
6. Mode avion, ouvre l'arbre généalogique. **Attendu :** l'arbre déjà vu s'affiche, avec les photos de profil ou les initiales. Jamais d'écran vide qui tourne sans fin.
7. Mode avion, ouvre « Qui est-ce ? » sur l'Accueil puis la page de la photo. **Attendu :** la roue tourne sur la photo si elle n'a jamais été vue, puis le dessin ; le reste de la carte s'affiche. Une réponse envoyée hors ligne affiche un message d'échec, et ce qui est tapé reste dans les cases.
8. Remets le réseau normal et rouvre chaque écran. **Attendu :** tout est revenu, sans avoir fermé l'appli.

## « À qui le tour ? » supprimé (20/11)

Après « Publier Firebase », puis le nouvel APK.

1. Entraide. **Attendu :** plus d'onglet « À qui le tour ? », les autres onglets sont là comme avant.
2. « Tout Familia », puis cherche « tour ». **Attendu :** aucune icône « À qui le tour ? ».
3. Administration > Modules. **Attendu :** plus de ligne « À qui le tour ? ».
4. Toujours dans Administration > Modules, éteins puis rallume un interrupteur, par exemple « Qui est-ce ? ». **Attendu :** dans la console Firebase, Firestore, la collection `turns` a disparu et `migrations/turnsErased` donne le nombre de documents effacés.

## Démo du 21 : Actualités et Entraide sur un réseau faible

Passe chaque étape deux fois : d'abord en mode avion, puis en 2G (réglages du téléphone, Réseau mobile, Type de réseau préféré « 2G seulement », Wi-Fi coupé). Ouvre d'abord une fois le fil et Entraide avec un bon réseau. Il faut deux téléphones de deux foyers pour l'étape 6.
1. Ouvre les Actualités. **Attendu :** le fil déjà vu s'affiche tout de suite, avec le bandeau « Hors ligne » en mode avion. Jamais d'écran vide ni de plantage. Sur un téléphone qui n'a jamais ouvert le fil : la roue, puis « Pas de réseau pour l'instant… » en mode avion, ou « Le réseau est lent, ça arrive… » en 2G après quelques secondes, mais jamais « Pas encore d'actualité ».
2. Publie une actualité sans photo. **Attendu :** l'écran se ferme et elle est en haut du fil avec « En attente du réseau ». Remets le réseau sans toucher l'écran : la mention disparaît, et l'autre téléphone la reçoit une seule fois. Avec une photo, l'écran reste ouvert et la phrase « Plus de réseau : l'envoi reprendra tout seul… » s'affiche (voir la section sur l'envoi de la photo).
3. Ouvre une actualité déjà vue et ajoute une réaction. **Attendu :** la fiche s'affiche, la réaction aussi, et elle part au retour du réseau.
4. Ouvre Entraide, puis chaque onglet (Coups de main, Bons plans, Prêts). **Attendu :** ce qui est déjà vu s'affiche. Sinon, la roue avec la phrase qui dit pourquoi. Jamais d'écran blanc.
5. Sur une demande où on a besoin de toi, touche « Je m'en occupe ». **Attendu :** pas de message d'erreur, la demande passe dans « Déjà pris en charge » avec « En attente du réseau ». Remets le réseau : la mention disparaît, et l'auteur de la demande est prévenu une seule fois.
6. Deux téléphones, une même demande ouverte. Le téléphone A en mode avion touche « Je m'en occupe ». Le téléphone B, avec le réseau, touche « Je m'en occupe » juste après. Remets le réseau sur A. **Attendu :** B l'a. Sur A, la demande montre que B s'en occupe, sans doublon, et un message en bas dit « … s'en occupait déjà. Merci d'avoir proposé ton aide ! », sans erreur rouge.
7. Remets le réseau normal et rouvre chaque écran. **Attendu :** tout est à jour, sans avoir fermé l'appli.

## Mes premiers pas (récit 61)

Avec l'interrupteur « Mes premiers pas » allumé pour la famille. Éteint, personne ne voit la carte, pas même l'admin principal. Prends un membre qui n'a ni photo, ni « Goûts et passions », ni réaction.
1. Ouvre l'Accueil. **Attendu :** la carte « Mes premiers pas » juste après la carte du jour, avec trois gestes à faire. Pas de nombre, pas de pourcentage. Avec « Goûts et passions » éteint : deux gestes.
2. Touche « Mettre ma photo », choisis et cadre une photo. **Attendu :** la photo est enregistrée, et la ligne se coche toute seule.
3. Touche « Remplir « Goûts et passions » », écris un goût sur ta fiche, reviens. **Attendu :** la ligne est cochée.
4. Touche « Réagir à une actualité », mets un cœur sur une actualité, reviens. **Attendu :** la carte dit « Bravo, c'est parti ! ». Le lendemain, ou après « Fermer », elle a disparu.
5. Sur un autre membre, touche « Plus tard ». **Attendu :** la carte disparaît pour la journée, et revient le lendemain. « Ne plus afficher » : elle ne revient plus sur ce téléphone.
6. En « Voir comme » : jamais de carte.
7. Aucune notification n'arrive pour ces gestes. Au bout de 14 jours après sa première apparition sur le téléphone, la carte ne s'affiche plus.
## Démo du 21 : avalanche de notifications

Il faut trois téléphones de test (A, B, C) et le module « La bienvenue » allumé. Les heures sont celles de la tâche des 30 minutes (à l'heure pile et à la demie, à une ou deux minutes près).
1. Connecte A pour la première fois. **Attendu :** B et C reçoivent tout de suite « … vient d'arriver ».
2. Dans les 30 minutes, connecte B, puis C pour la première fois. **Attendu :** rien n'arrive tout de suite.
3. Attends le passage suivant de la tâche, au moins 30 minutes après l'étape 1. **Attendu :** A reçoit une seule notification « B et C viennent d'arriver ». B ne reçoit que « C vient d'arriver », et C que « B vient d'arriver ».
4. Depuis B, publie cinq actualités en quelques minutes. **Attendu :** A reçoit les trois premières, puis plus rien. Une heure environ après la première, A reçoit une seule notification « Dans Familia », « 2 notifications : … ». Pendant ce temps, un « Rejoins-moi » de B arrive tout de suite.

## Écrans vides et profils enfant

Sur une famille où rien n'a encore été publié, ou en « Voir comme » sur un membre. Le téléphone a le réseau.
1. Ouvre Entraide, puis Coups de main, Bons plans et Prêts, puis les Actualités. **Attendu :** chaque écran vide a une phrase et un seul bouton (« Demander le premier », « Partager le premier », « Ajouter un objet », « Créer le premier tour », « Partager la première »). Le bouton flottant n'apparaît pas en plus. Le toucher ouvre le formulaire. Défis et Question de la semaine, avant leur date : « Partager une actualité en attendant », qui ouvre le formulaire d'une actualité.
2. Publie une première chose sur chacun. **Attendu :** la liste remplace le message, et le bouton flottant revient.
3. Recommence en « Voir comme » sur un enfant de 11 ans, puis de 16 ans. **Attendu :** Coups de main et Actualités gardent leur bouton, car un enfant peut demander et publier. Bons plans et Prêts disent que ce sont les adultes qui les remplissent, sans aucun bouton. Aucun bouton ne finit sur un refus.

## Démo du 21 : première arrivée, Accueil, Planning et événement sur un réseau faible

À faire avec le deuxième téléphone de test, une fois en mode avion, puis une fois en « 2G seulement » (réglages du téléphone, Réseau mobile, Type de réseau préféré), Wi-Fi coupé.

**Connexion (appli fraîchement installée, ou après « Utiliser un autre compte »)**
1. Mode avion, touche « Se connecter avec Google ». **Attendu :** le message « Pas de réseau, ou il est trop lent… » et le bouton devient « Réessayer ». Jamais « Aucun compte Google sur ce téléphone ».
2. 2G, touche « Se connecter avec Google », choisis le compte, puis passe en mode avion pendant que le bouton tourne. **Attendu :** au plus une vingtaine de secondes après, le même message et « Réessayer ». Jamais d'écran blanc ni de roue sans fin.
3. Coupe le mode avion et touche « Réessayer ». **Attendu :** l'appli s'ouvre, sans redemander le compte si Google l'avait déjà accepté.
4. Ferme l'appli pendant que le bouton tourne (glisse-la hors des applis récentes), puis rouvre-la avec le réseau. **Attendu :** elle reprend toute seule et s'ouvre sur l'Accueil.

**Accueil, Planning et événement (sur un téléphone déjà connecté une fois avec le réseau)**
5. Mode avion, ouvre l'appli. **Attendu :** le bandeau « Hors ligne » en haut, l'Accueil et le Planning déjà vus s'affichent. La vérification de version ne bloque rien : l'appli s'ouvre normalement.
6. Mode avion, ouvre un événement et touche « Je viens ». **Attendu :** « Je viens » est coché tout de suite, avec sous la ligne « En attente du réseau : la réponse partira toute seule à son retour. ». Aucun message d'erreur.
7. Coupe le mode avion, sans toucher l'écran. **Attendu :** la ligne « En attente » disparaît en quelques secondes. Sur ton téléphone, la réponse apparaît une seule fois dans « Qui vient ».

**« Voir comme » (sur ton téléphone)**
8. Passe en mode avion. Puis, **Administration**, « Voir comme… », choisis un membre. **Attendu :** son Accueil et son Planning déjà vus s'affichent, avec le bandeau « Tu vois l'appli comme … ». « Quitter » marche aussi sans réseau.
9. Remets le réseau. **Attendu :** tout se met à jour.

## Démo du 21 : écrans vides et profils enfant (voyages, albums, recettes, capsule, arbre, Qui est-ce ?, diaporama)
Le soir du 21, la famille ouvre ces écrans encore vides. Aucun ne doit rester blanc ni dire seulement « Aucun élément ».
1. Sur un compte sans voyage, ouvre Voyages. **Attendu :** « Le prochain départ s'écrit ici » et le bouton « Nouveau voyage ».
2. Ouvre les albums sans aucune photo. **Attendu :** « Les premiers souvenirs arrivent bientôt » et le lien « Voir les voyages », qui ouvre Voyages.
3. Ouvre le diaporama d'un mois sans photo. **Attendu :** une phrase et le lien « Revenir en arrière ».
4. Ouvre le carnet de recettes vide. **Attendu :** « Le carnet attend sa première recette » et le bouton « Nouvelle recette ». Fais de même pour Capsule (« Écris à la famille de demain », bouton « Nouvelle capsule ») et pour Qui est-ce ? (« Une vieille photo à deviner ? », bouton d'ajout).
5. Ouvre l'arbre vide. Avec un chef de famille, **attendu :** le bouton d'ajout. Avec un autre membre, **attendu :** le lien « Revenir en arrière ».
6. Administration › Voir comme › un enfant (sans compte admin ni chef de famille). Parcours les mêmes écrans. **Attendu :**
   - Voyages vide : pas de « Nouveau voyage », mais « Quand un adulte t'emmène en voyage… » et le lien « Voir les albums photo ».
   - Dans un voyage où l'enfant est participant : pas de « Modifier » ni de « Supprimer » du voyage. « Bien arrivé », les étapes, « À prévoir » et ses photos restent proposés.
   - Dans un voyage qu'il suit seulement : aucun bouton d'ajout de photo ni de ligne.
   - Arbre : aucun bouton pour ajouter une personne ou un lien.
   - Recettes et Capsule : le bouton d'ajout est là, puisqu'un enfant peut écrire les siens. Qui est-ce ? n'en montre pas en Voir comme, c'est voulu.
   Un bouton visible qui finirait sur un refus est un défaut : note l'écran et le bouton.
7. Toucher un bouton en Voir comme donne « Lecture seule en mode Voir comme ». C'est normal : l'essai vérifie seulement quels boutons s'affichent.

## Démo du 21 : double toucher, retour, rotation et retour dans l'appli

Sur ton téléphone, avec la rotation automatique allumée (volet des réglages rapides).

**Double toucher**
1. Planning, touche deux fois très vite un événement. **Attendu :** il s'ouvre une seule fois : un seul « Retour » ramène au Planning.
2. Fil des Actualités, touche deux fois très vite « Publier ». **Attendu :** un seul formulaire. Ferme-le : tu es sur le fil, pas sur un deuxième formulaire.
3. Juste après avoir changé d'onglet, touche tout de suite un bouton. **Attendu :** pendant moins d'une seconde, le toucher peut ne rien faire. Ensuite tout répond normalement.

**« Voir comme »**
4. **Administration**, « Voir comme… », choisis un membre. Ouvre son Planning, puis tourne le téléphone à l'horizontale, puis à la verticale. **Attendu :** le bandeau « Tu vois l'appli comme … » ne disparaît jamais. Un rond peut tourner un instant sous le bandeau. Ton propre Accueil ne s'affiche à aucun moment.
5. Toujours en « Voir comme », touche « Accueil » du téléphone, attends une minute, puis rouvre Familia. **Attendu :** le même membre, avec son bandeau, jamais ton propre Accueil.
6. Toujours en « Voir comme », sur son Accueil, touche « Retour » du téléphone. **Attendu :** l'appli ne se ferme pas, et le message « Pour sortir de « Voir comme », touche « Quitter » sur le bandeau. » s'affiche. Dans un écran ouvert (un événement), « Retour » revient en arrière comme d'habitude.
7. Touche « Quitter » sur le bandeau. **Attendu :** ton propre appli revient, et « Retour » sur ton Accueil ferme Familia comme avant.

## Téléphone partagé : un autre membre se connecte (note C de #264)
1. Sur un téléphone, connecte-toi avec le compte A, puis ouvre un album et un livre de recettes pour remplir le cache.
2. Touche « Utiliser un autre compte » (par exemple depuis l'écran « Cette adresse n'est pas dans la famille ») et connecte-toi avec le compte B. **Attendu :** les photos se rechargent depuis le réseau, puis s'affichent normalement. Le dernier PDF de A n'est plus proposé.
3. Reconnecte-toi avec B. **Attendu :** les photos s'affichent tout de suite, sans nouveau chargement, puisque c'est le même membre.
4. Toujours connecté avec B, ferme Familia depuis les applis récentes, coupe le Wi-Fi et les données, puis rouvre-la. **Attendu :** aucun document de A ne s'affiche (ses voyages ou ses listes que B ne voit pas). L'appli s'ouvre comme sans réseau. Remets le réseau : tout ce que B voit revient.
5. Avec B, ouvre un très gros album (plusieurs centaines de photos) et touche « Faire le livre photo ». **Attendu :** le livre se fait. Dans les réglages d'Android, le stockage de Familia (cache) ne dépasse pas environ 150 Mo pendant que l'écran est ouvert, et redescend quand tu le quittes.

## Démo du 21 : arrivée d'un nouveau membre, de l'invitation à l'Accueil

Avec le deuxième téléphone de test, sous Android 13 ou plus, et Familia désinstallée.

1. Sur ton téléphone, **Famille**, une fiche, « Envoyer l'invitation », par SMS vers le deuxième téléphone. **Attendu :** le message dit en trois étapes quoi faire : ouvrir le lien et toucher le fichier, « Télécharger » puis « Installer » (avec quoi faire si c'est bloqué), puis se connecter avec l'adresse Google notée.
2. Sur le deuxième téléphone, suis le message. Si Android dit que l'installation est bloquée, touche « Paramètres », autorise la source, puis reviens. **Attendu :** l'installation se termine.
3. Ouvre Familia et connecte-toi. Va jusqu'au dernier écran du tuto, « Rester prévenu », et touche « Autoriser ». Dans la fenêtre d'Android, touche « Ne pas autoriser ». **Attendu :** l'appli s'ouvre sur l'Accueil. Tu ne restes pas bloqué sur le tuto.
4. Ta photo en haut à droite, puis les réglages des notifications. **Attendu :** la carte rouge « Les notifications sont coupées sur ce téléphone », avec le bouton « Les rallumer » ; les interrupteurs sont grisés, « Coupé par le téléphone ».
5. Recommence sur un téléphone où Familia vient d'être réinstallée, et touche « Autoriser » dans la fenêtre d'Android. **Attendu :** l'appli s'ouvre aussi sur l'Accueil.

## Démo du 21 : la photo du repas chez ceux qui la reçoivent

Avec ton téléphone et deux téléphones de test, A et B, déjà connectés. Sur B, coupe les notifications de Familia dans les réglages d'Android.

1. Sur ton téléphone, publie une actualité avec une photo, depuis ton propre compte. **Attendu :** A sonne tout de suite. Touche la notification sur A, l'appli fermée : l'actualité s'ouvre, avec la photo.
2. Sur B, rien ne sonne. Ouvre Familia. **Attendu :** la photo est sur l'Accueil, dans « Actualités ».
3. Sur un troisième téléphone, ou sur B après « Utiliser un autre compte », connecte un membre qui ne s'était jamais connecté, puis finis le tuto. **Attendu :** la photo est sur son Accueil, sans notification.
4. Mets A en économie d'énergie, écran éteint, et publie une deuxième actualité. **Attendu :** A sonne dans la minute.


## Démo du 21 : la nuit et le réveil du 22 (rév. 266)

Avec le deuxième téléphone de test, sur un compte qui n'a jamais ouvert ses réglages de notifications.

1. Ta photo en haut à droite, puis les réglages des notifications. **Attendu :** « Calme la nuit » est déjà allumé.
2. Après 22 h, depuis ton téléphone, publie une actualité et réagis à une autre. **Attendu :** le deuxième téléphone ne sonne pas.
3. Le lendemain, entre 8 h et 8 h 30. **Attendu :** une seule notification « Cette nuit dans Familia » avec les titres de la nuit. Une surprise (cadeaux, capsule) arriverait à part.
4. Sur un compte où tu as éteint « Calme la nuit » toi-même, refais l'étape 2. **Attendu :** il sonne tout de suite, comme avant.
5. Une capsule prévue pour aujourd'hui. **Attendu :** elle s'ouvre et sonne à partir de 8 h, jamais en pleine nuit.

## Démo du 21 : l'appli arrêtée par Android pendant une saisie

Pendant le repas, on passe d'une appli à l'autre (appareil photo, WhatsApp), et Android peut arrêter Familia entre-temps. Pour le reproduire à coup sûr :

Avant de commencer :
1. Ouvre **Paramètres** > **À propos du téléphone**. Touche 7 fois **Numéro de build** pour activer les options pour les développeurs.
2. Dans **Paramètres** > **Système** > **Options pour les développeurs**, allume **Ne pas conserver les activités**.

Les étapes :
3. **Créer un événement.** Planning, puis +. Tape un titre, une date, un lieu et une note. Appuie sur le bouton d'accueil d'Android, ouvre l'appareil photo, puis reviens dans Familia. **Attendu :** le formulaire est là, avec tout ce que tu as tapé.
4. **Modifier un événement.** Fais la même chose depuis « Modifier » sur un événement existant. **Attendu :** pareil.
5. **Sondage.** Ouvre un nouveau sondage. Tape une question, deux dates (dont une avec une heure), et décoche un foyer. Passe par l'appareil photo, puis reviens. **Attendu :** la question, les dates, l'heure et les cases cochées sont là.
6. **Fiche membre** (Famille > un membre > Modifier, ou Ajouter). Change le prénom et la date de naissance, puis passe par WhatsApp et reviens. **Attendu :** tes changements sont là.
7. **Administration**, « Ajouter un foyer ». Tape un nom, passe par l'appareil photo et reviens. **Attendu :** la fenêtre est ouverte, avec le nom tapé.
8. **Dire où je suis.** Touche « Ici » et attends l'adresse. Coche un membre et écris une note, puis passe par l'appareil photo et reviens. **Attendu :** l'adresse, la note et le membre coché sont là, et « Envoyer » est actif.
9. **Pas de double envoi.** Coupe le réseau (mode avion). Dans un sondage, touche « Envoyer », puis quitte tout de suite vers l'appareil photo et reviens. **Attendu :** l'écran du sondage est fermé, et pas rouvert avec le formulaire. Rallume le réseau. **Attendu :** le sondage apparaît une seule fois. Fais la même chose avec « Dire où je suis » et avec un nouvel événement.
10. **Pas d'écran vide.** À chaque retour, l'écran montre le formulaire, ou bien il est déjà fermé. Il ne reste jamais blanc ni sur une roue qui tourne sans fin.

À la fin, éteins **Ne pas conserver les activités**.

Une limite connue : la position « Ici » revient telle qu'elle était au départ. Si tu as bougé entre-temps, touche à nouveau « Ici ».

## L'appli arrêtée par Android pendant l'appareil photo ou la galerie

Sur un téléphone de test, une seule fois : Paramètres > À propos du téléphone, touche 7 fois « Numéro de build ». Puis Paramètres > Système > Options pour les développeurs, et allume « Ne pas conserver les activités ». Android arrête alors Familia dès qu'elle passe en arrière-plan, comme il le fait sur un téléphone qui manque de mémoire. À la fin, éteins cette option.

1. Voyages, « Nouveau voyage » : écris un nom, choisis les dates et deux personnes. Appuie sur le bouton rond du téléphone, puis rouvre Familia depuis les applis récentes. **Attendu :** le formulaire est rempli comme tu l'as laissé. Touche « Enregistrer ». **Attendu :** un seul voyage dans la liste.
2. Dans ce voyage, « Ajouter une étape » : choisis le type, le lieu et une heure, puis fais la même chose qu'à l'étape 1. **Attendu :** l'étape est intacte, et il n'y en a qu'une une fois enregistrée.
3. Dans l'album du voyage, « Ajouter des photos », et choisis 5 photos. **Attendu :** au retour de la galerie, les 5 photos partent, même si Familia a été arrêtée. Choisis-en encore 10, puis quitte Familia pendant l'envoi et rouvre-la. **Attendu :** les photos restantes repartent toutes seules, et aucune n'apparaît deux fois.
4. Carnet de recettes, « Nouvelle recette » : écris le titre, deux ingrédients, une étape, puis ajoute 2 photos du plat. Quitte Familia et rouvre-la. **Attendu :** le texte et les 2 photos sont là. Touche « Enregistrer ». **Attendu :** une seule recette, avec ses 2 photos.
5. Capsule, « Nouvelle capsule » : un mot, un destinataire, une date, et une photo de la galerie. Quitte et rouvre. **Attendu :** tout est là, photo comprise. Scelle-la. **Attendu :** une seule capsule.
6. Qui est-ce ? : « Publier une photo », choisis la photo, écris qui c'est, quitte et rouvre. **Attendu :** la photo et le nom sont là.
7. Arbre : ajoute une personne, écris son prénom et son année de naissance, quitte et rouvre. **Attendu :** la fenêtre est encore ouverte avec ce que tu as écrit.
8. Ma valise : commence à écrire une ligne, quitte et rouvre. **Attendu :** le texte de la ligne est encore là.

## Animation de bienvenue (première ouverture)

Avant de commencer : **Administration**, puis **Modules**, et allume « Animation de bienvenue ». Sur ton téléphone d'admin principal, elle se joue même éteinte, pour l'essayer d'abord.

1. Sur le deuxième téléphone, installe la nouvelle version et ouvre Familia. **Attendu :** l'arbre de l'icône pousse, puis ses fruits glissent en cercle autour du soleil, chacun de la couleur d'un membre avec ses lettres. Puis « Bienvenue dans Familia » et « Bonjour {prénom}, tu es chez toi. » apparaissent. Le petit arbre pousse lentement pendant 2 secondes, puis les fruits deviennent les photos, et la dernière image reste 2 secondes. Vers 8 secondes, l'appli continue : le tuto sur une nouvelle installation, l'Accueil sinon.
2. **Attendu :** il y a autant de fruits que de membres, ton foyer en premier, en partant du haut.
   - Pour un membre qui a une photo de profil, **attendu :** sa photo apparaît dans son fruit, ronde, avec un bord de sa couleur. Les membres sans photo gardent leurs lettres.
3. Ferme et rouvre Familia. **Attendu :** l'animation ne revient pas.
4. Touche ta photo en haut à droite, puis « Apparence », puis « Revoir l'animation de bienvenue » tout en bas. **Attendu :** elle se rejoue, puis tu reviens sur Apparence.
5. Pendant qu'elle se joue, touche l'écran n'importe où. **Attendu :** elle s'arrête tout de suite.
6. Avec TalkBack allumé, rejoue-la. **Attendu :** TalkBack lit une seule fois « Bienvenue dans Familia. Bonjour {prénom}, tu es chez toi. », sans lire les fruits un par un.
7. Dans Réglages, puis Accessibilité, allume « Supprimer les animations », et rejoue-la. **Attendu :** le cercle, le titre et la phrase s'affichent d'un coup, sans mouvement, pendant 3 secondes. Éteins ensuite ce réglage.
8. En mode avion, rejoue-la après avoir fermé l'appli. **Attendu :** si la famille n'est pas encore lue, l'appli s'ouvre normalement au bout de 2 secondes et demie au plus, et l'animation attend la prochaine ouverture.
9. Éteins le module, puis ouvre « Apparence » sur le deuxième téléphone. **Attendu :** la ligne « Revoir l'animation de bienvenue » n'y est plus.
10. Module éteint, sur un téléphone qui ne l'a jamais vue : ferme et rouvre Familia deux fois. **Attendu :** à la deuxième ouverture, l'Accueil arrive presque tout de suite, sans écran vide. Rallume le module, puis rouvre Familia. **Attendu :** l'animation se joue.

## Beaucoup de photos lourdes d'un coup, depuis un petit téléphone

À faire de préférence sur le téléphone le plus ancien de la famille, en Wi-Fi puis en 4G. Prépare dans la galerie : une trentaine de photos, une photo prise au zoom ou en très haute définition (50 Mpx si le téléphone le permet), une photo d'iPhone reçue par message ou mail (fichier HEIC), une capture d'écran, une photo prise téléphone tenu en hauteur, et une vidéo.

1. Dans l'album d'un voyage, touche « Ajouter des photos » et choisis 30 photos d'un coup. **Attendu :** « Encore 30 photos à envoyer » s'affiche, puis le nombre baisse et la barre avance photo après photo. Familia ne se ferme pas toute seule.
2. Pendant l'envoi, touche la flèche retour, va sur l'Accueil, puis reviens dans l'album. **Attendu :** l'envoi a continué : la barre et le nombre restant ont avancé, et les photos arrivent une à une. Aucune n'apparaît deux fois.
3. Ajoute la photo très haute définition, la photo HEIC et la capture d'écran. **Attendu :** les trois arrivent dans l'album, nettes, et la capture d'écran garde sa forme toute en hauteur.
4. Ajoute la photo prise téléphone en hauteur. **Attendu :** elle est debout dans l'album, sur ton téléphone et sur un autre.
5. Si la galerie te laisse choisir la vidéo (certains téléphones anciens), choisis-la avec deux photos. **Attendu :** les deux photos partent, et un message dit qu'une photo n'a pas pu être lue. Rien ne bloque.
6. Recommence l'étape 1 dans l'album d'un événement, puis avec 3 photos dans une recette. **Attendu :** pareil.

Une limite connue : un téléphone sous Android 8 ne sait pas ouvrir les photos HEIC. Elles sont refusées avec le message « n'a pas pu être lue », les autres partent.

## Livre photo, livre de recettes et affiche : gros fichiers et coupures

1. Dans un album d'au moins 100 photos (ou le plus gros que tu aies), touche « Faire le livre photo », garde toutes les photos et touche « Faire le livre ». **Attendu :** le livre se fait sans que Familia se ferme, puis le rappel sur l'accord des parents s'affiche avant le partage.
2. Recommence, et touche la flèche retour pendant que le livre se fait. Rouvre « Faire le livre photo » et fais-le jusqu'au bout. **Attendu :** le nouveau livre s'ouvre normalement dans l'appli de partage, jamais un fichier abîmé.
3. Sur le rappel « Avant de partager », touche « Continuer », puis ferme l'appli de partage sans rien choisir. **Attendu :** retour sur l'écran du livre, sans message d'erreur ; « Faire le livre » refait un livre.
4. Mode avion, puis « Faire le livre » avec des photos jamais ouvertes sur ce téléphone. **Attendu :** « Le livre n'a pas pu être fait. Vérifie ta connexion, puis réessaie. »
5. Sur un téléphone presque plein (moins de 100 Mo libres), « Faire le livre photo ». **Attendu :** « Il n'y a plus assez de place sur le téléphone pour ce fichier… ». Libère de la place, puis réessaie : le livre se fait.
6. Fais aussi le livre de recettes et l'affiche de l'arbre avec photos. **Attendu :** les deux se font et s'ouvrent dans l'appli de partage, et les photos d'enfants n'y sont que pour leurs parents.

## L'arbre qui pousse au démarrage (Android 12 et plus)

Sur un téléphone en Android 12 ou plus récent. Pour le savoir : Paramètres, puis « À propos du téléphone », puis « Version d'Android ».

1. Ferme Familia complètement : ouvre les applis récentes et balaie Familia vers le haut.
2. Touche l'icône de Familia. **Attendu :** sur le fond crème, le soleil apparaît, puis le tronc pousse de bas en haut, le feuillage s'ouvre avec un petit rebond, et les fruits sortent en quatre vagues, en un peu moins d'une seconde et demie. L'arbre va jusqu'au bout avant que l'appli s'ouvre.
   - Tourne le téléphone une fois l'appli ouverte. **Attendu :** l'écran se redessine tout de suite, sans revoir l'arbre ni attendre.
   - Mets Familia en arrière-plan avec le bouton d'accueil, puis rouvre-la. **Attendu :** l'appli revient tout de suite.
3. Recommence en mode sombre (Paramètres, puis Affichage, puis « Thème sombre »). **Attendu :** le même arbre, sur un fond brun foncé.
4. Dans Paramètres, puis Accessibilité, allume « Supprimer les animations », puis recommence l'étape 1. **Attendu :** l'arbre entier s'affiche d'un coup, sans mouvement, et l'appli s'ouvre sans attendre. Éteins ensuite ce réglage.
5. Sur un téléphone en Android 11 ou plus ancien, s'il y en a un dans la famille. **Attendu :** le démarrage est le même qu'avant.

Si quelque chose ne va pas le 20 au soir, préviens [DEV] : on revient à l'icône fixe en retirant un seul changement.

## Ouverture rapide d'un compte déjà connecté

1. Sur un téléphone déjà connecté, ferme Familia en la balayant des applis récentes. Coupe le Wi-Fi et la 4G, puis rouvre Familia. **Attendu :** l'Accueil s'ouvre tout de suite, sans écran de connexion ni « Réessayer ».
2. Remets le réseau. Depuis un autre téléphone d'admin, change le prénom de ce membre. Ferme et rouvre Familia sur le premier téléphone. **Attendu :** l'appli s'ouvre tout de suite, et le nouveau prénom apparaît quelques secondes après au plus (par exemple dans Ma fiche).
3. Sur un téléphone partagé, déconnecte-toi puis connecte un autre membre. **Attendu :** c'est bien l'autre membre qui entre, jamais le précédent.

## Planning allégé : les compteurs « viennent »

1. Ouvre le Planning. **Attendu :** chaque événement à venir montre, comme avant, combien de personnes viennent ou viendront peut-être, avec leurs photos.
2. Sur un autre téléphone, réponds « Je viens » à un événement. **Attendu :** le compteur du premier téléphone monte en quelques secondes, sans rouvrir le Planning.
3. Crée un nouvel événement, puis réponds-y. **Attendu :** son compteur apparaît aussi.
4. Coupe le réseau et rouvre le Planning. **Attendu :** les événements s'affichent, avec les compteurs déjà lus.

## Liens d'agenda dans Administration

Avec le module « Voir le planning dans mon agenda » allumé (ou sur le téléphone de l'admin principal, qui le voit toujours).

1. Sur le téléphone d'un adulte, crée son lien d'agenda et ajoute-le à Google Agenda.
2. Sur le téléphone de l'admin principal : **Administration**, puis la carte « Liens d'agenda ». **Attendu :** tous les adultes, rangés par foyer, chacun avec un bouton « Couper le lien de {prénom} ».
3. Touche le bouton de cet adulte, puis « Couper ». **Attendu :** « Le lien de {prénom} est coupé. » s'affiche. Sur son téléphone, l'écran du lien d'agenda propose d'en créer un nouveau.
4. Coupe le lien d'un adulte qui n'en avait pas. **Attendu :** le même message, et rien ne change pour lui.

## Bon plan mis en avant sur l'Accueil

Avec le module « Bons plans » allumé. Deux téléphones : celui qui publie, celui qui regarde.

1. Sur le premier téléphone, publie un bon plan avec une photo. Sur le second, ouvre l'Accueil. **Attendu :** une carte « BON PLAN » avec la photo en large, coupée proprement aux bords arrondis, le titre, puis « {prénom} · Aujourd'hui à … ».
2. Touche la carte. **Attendu :** le bon plan s'ouvre.
3. Publie un bon plan sans photo. **Attendu :** la carte montre le titre, l'auteur et le début du texte, sans cadre vide.
4. Sur le téléphone qui a publié. **Attendu :** pas de carte : on ne voit pas son propre bon plan.
5. Deux jours plus tard, ou après la fin du bon plan. **Attendu :** la carte disparaît.

## Arbre vide : relier deux membres (retour d'essai du 17/11)
1. En admin principal, avec un arbre sans aucun lien ni proche, ouvre Tout Familia › Arbre généalogique. **Attendu :** l'écran vide propose « Relier deux membres » (bouton plein) et « Ajouter un proche sans compte ».
2. Touche « Relier deux membres ». **Attendu :** « Qui veux-tu relier ? » liste les membres, ton foyer d'abord. Choisis-en un, puis « Suivant ».
3. Choisis « Le conjoint ou la conjointe de … » (ou un parent, un enfant), puis la seconde personne, et « Relier ». **Attendu :** l'arbre s'affiche avec tous les membres et le lien tracé.
4. En chef de famille (ou « Voir comme » un chef), même écran vide. **Attendu :** « Qui veux-tu relier ? » ne liste que son foyer. En simple adulte, aucun de ces boutons, seulement « Revenir ».
5. Ajoute un proche sans compte « en souvenir » qui porte le même prénom qu'un membre, puis ouvre « Relier deux membres », ou « Ajouter un lien » sur une fiche. **Attendu :** les deux lignes se distinguent : le membre avec le nom de son foyer, le proche avec son nom de famille, sinon ses années, sinon « En souvenir ». Un prénom unique reste seul.

## « À venir » des Cadeaux : anniversaires des 30 prochains jours, Noël dès le 1er novembre

Liste unique allumée.

1. Ouvre Cadeaux. **Attendu :** sous « Prochaine occasion », seuls les anniversaires des 30 prochains jours, et Noël à partir du 1er novembre s'il n'est pas déjà la prochaine occasion.
2. Si aucun anniversaire ne tombe dans les 30 jours. **Attendu :** aucune carte d'anniversaire sous la prochaine occasion. « Tous les anniversaires » les montre tous.
## Le nouvel olivier : icône, démarrage, bienvenue

1. Installe l'APK et regarde l'icône sur l'écran d'accueil du téléphone. **Attendu :** l'olivier final, avec un feuillage dense, 13 fruits de même taille, des racines en éventail aux bouts arrondis et un anneau rouge fin autour du soleil. Les icônes Terre et Or ne changent pas.
2. Ferme l'appli complètement, puis rouvre-la (Android 12 ou plus). **Attendu :** l'arbre pousse dans cet ordre : le soleil, les racines, le tronc, le feuillage, puis les fruits.
3. Avec « Animation de bienvenue » allumée, ouvre l'appli sur un compte neuf. **Attendu :** le même olivier, avec son anneau rouge fin. Chaque fruit est un membre : sa photo de profil, dans un anneau blanc et un contour de sa couleur, ou son initiale sur sa couleur s'il n'a pas de photo. Les fruits partent ensuite en cercle comme avant.

## Le bandeau de mise à jour, variante A (PRODUIT-129)

1. Publie une version plus récente, puis ouvre Familia sur l'Accueil. **Attendu :** une carte blanche aux coins arrondis, avec une ombre douce, posée juste au-dessus de « Tout Familia » : le petit olivier dans son anneau, « Une nouvelle version est prête », « 2 minutes, et tes données ne bougent pas. », puis « Plus tard » (blanc, bordé) et « Mettre à jour » (noir). Le contenu ne descend pas : la carte passe par-dessus.
2. Va sur l'onglet Planning. **Attendu :** la même carte, juste au-dessus des onglets.
3. Touche « Plus tard ». **Attendu :** la carte disparaît, et revient au prochain retour dans l'appli, comme avant.
4. Thème sombre. **Attendu :** la carte reste blanche, le texte noir, lisible.
5. Taille du texte à 130 %. **Attendu :** les deux lignes passent à la ligne sans être coupées, et les deux boutons se mettent l'un sous l'autre, sur toute la largeur, sans mot coupé.
6. Avec TalkBack. **Attendu :** l'arrivée de la carte est annoncée ; le dessin n'est pas lu ; « Plus tard » et « Mettre à jour » sont des boutons.

## Mise à jour en cours : la ronde de la famille

1. Publie une version plus récente, puis touche « Mettre à jour ». **Attendu :** « Mise à jour en cours », la phrase « La nouvelle version arrive. », puis l'olivier sans fruits dans son soleil. Autour, les membres de la famille (photo ou initiale) tournent lentement, en restant droits, et le feuillage se balance.
2. **Attendu :** sous le dessin, le pourcentage avance avec le téléchargement, puis la barre verte. Le texte d'aide dit de toucher « Installer sans analyser » si Android propose d'analyser l'appli.
3. Avec TalkBack. **Attendu :** le titre, « Téléchargement : 42 % » (le vrai pourcentage), puis le texte d'aide. Le dessin n'est pas lu.
4. Coupe les animations du téléphone (Options pour les développeurs, échelle d'animation désactivée). **Attendu :** la ronde est fixe. Seuls le pourcentage et la barre avancent.

## Annonces de l'admin : envoyer une notification (récit 69)

Après « Publier Firebase ». Deux téléphones : celui de l'admin principal et celui d'un autre adulte.

1. Administration, module « Annonces de l'admin » éteint. **Attendu :** pas de ligne « Envoyer une notification », même pour l'admin principal.
2. Allume le module. **Attendu :** la ligne « Envoyer une notification » apparaît en haut d'Administration, sous « Démo ».
3. Ouvre-la. **Attendu :** tout le monde est coché, rangé par foyer, sauf toi et les enfants sans l'appli. Décocher un foyer décoche tous ses membres.
4. Écris un titre (60 caractères au plus) et un message (300 au plus). **Attendu :** l'aperçu montre le titre et le début du message ; « Envoyer à N personnes » s'allume.
5. Touche « Envoyer », puis « Envoyer » dans la fenêtre. **Attendu :** « Message envoyé. », le message dans « Déjà envoyées » avec « envoyé ». L'autre téléphone reçoit la notification, même avec toutes ses notifications coupées dans les réglages de Familia.
6. Sur l'autre téléphone, touche la notification. **Attendu :** le message entier, signé « Prénom (admin) », sans rien pour répondre.
7. Après 22 h, sans « Urgent ». **Attendu :** la fenêtre dit qu'il partira à 8 h, « Déjà envoyées » dit « part à 8 h », et la notification arrive seule à 8 h, pas dans « Cette nuit dans Familia ».
8. Après 22 h, avec « Urgent ». **Attendu :** elle arrive tout de suite.

## Tout Familia : Bons plans et On se prête (PRODUIT-118)

1. Avec Entraide et les deux modules allumés, ouvre « Tout Familia ». **Attendu :** sous « Entraide », deux icônes de plus : « Bons plans » et « On se prête ».
2. Touche « On se prête ». **Attendu :** l'onglet Entraide s'ouvre directement sur son sous-onglet « On se prête ». Même chose pour « Bons plans ».
3. Reviens à l'Accueil, puis touche l'onglet Entraide en bas. **Attendu :** il garde le sous-onglet où tu étais, sans sauter ailleurs.
4. Cherche « prêt ». **Attendu :** « On se prête ».
5. Éteins « On se prête » dans Administration > Modules. **Attendu :** son icône disparaît de « Tout Familia ».

## Fil d'actualité : Actualités et leurs commentaires, coups de main, question (récit 67)

Module « Fil d'actualité » allumé dans Administration > Modules, après « Publier Firebase ». Éteint, l'Actualité ne montre pas de commentaires.

1. Ouvre une Actualité d'un autre membre. **Attendu :** sous la nouvelle, « Commentaires », « Pas encore de commentaire… », un champ et « Envoyer ».
2. Écris « Bravo ! » et envoie. **Attendu :** le commentaire apparaît, signé de ton prénom et de l'heure. L'auteur de la nouvelle reçoit « Prénom a commenté ton Actualité ».
3. Sur un troisième téléphone, commente aussi. **Attendu :** tu reçois « Prénom a aussi commenté l'Actualité ». Touche « Ne plus être prévenu des commentaires », puis fais commenter encore : plus rien n'arrive.
4. Modifie ton commentaire, puis retire-le. **Attendu :** « modifié » s'affiche, puis le commentaire disparaît. L'auteur de la nouvelle et l'admin principal ont aussi « Retirer ».
5. Retire la nouvelle. **Attendu :** ses commentaires partent avec elle.
6. En « Voir comme ». **Attendu :** les commentaires se lisent, sans champ, sans « Modifier » ni « Retirer ».

Dans « Le fil » de l'Accueil :

7. Publie une Actualité avec une photo et un long texte. **Attendu :** une carte « Actualité » avec une vignette carrée, le texte coupé à 3 lignes et « Lire la suite », les réactions, puis « Commenter ». Toucher la carte ouvre la nouvelle.
8. Touche « ❤️ », puis « Commenter », écris et envoie. **Attendu :** le cœur compte 1 ; le champ se ferme, la carte montre « Prénom : ton texte » sur une ligne et « 💬 1 ». « 💬 1 » ouvre la nouvelle avec ses commentaires.
9. Masque pour toi une nouvelle qui te nomme. **Attendu :** elle quitte ton fil, pas celui des autres.
10. Sur un autre téléphone, demande un coup de main en te prévenant. **Attendu :** une carte « Coup de main » avec « Je m'en occupe » et « Pas dispo ». « Je m'en occupe » la change en une ligne « Prénom s'en occupe : … ✓ ». Un coup de main annulé disparaît.
11. Un lundi, après 9 h. **Attendu :** une carte « Question de la semaine · N réponses » avec « Répondre », qui devient « Voir les réponses » une fois répondu.
12. En « Voir comme ». **Attendu :** les cartes se lisent, sans réaction possible, sans « Commenter », « Je m'en occupe » ni « Répondre ».
13. Passe le téléphone en réseau faible (Options pour les développeurs > réseau limité, ou mode avion juste après avoir touché « Envoyer »), puis commente une Actualité depuis le fil. **Attendu :** « Envoyer » se grise pendant au plus 4 s, puis le champ se ferme ; un second toucher n'envoie pas le commentaire deux fois ; le fil reste utilisable pendant ce temps. Le commentaire part au retour du réseau.
14. En « Voir comme » un membre fêté prochainement. **Attendu :** aucune carte du fil ne parle d'un cadeau ou d'une surprise pour elle ; un coup de main dont elle n'est pas prévenue n'apparaît pas.

## Fil d'actualité : une tuile par actualité (PRODUIT-127, PRODUIT-130)

Module « Fil d'actualité » allumé.

1. Ouvre « Le fil ». **Attendu :** chaque actualité est une tuile aux coins arrondis comme les cartes du Planning, de la couleur des cartes du thème, avec un fin contour et une ombre douce. Il n'y a ni liseré coloré à gauche ni trait coloré dessous ; la pastille du type reste en haut à droite.
2. **Attendu :** 10 dp entre deux actualités d'un même jour, un peu plus avant et après « Aujourd'hui », « Hier ».
3. Dans Réglages > Apparence, passe par Classique, Contraste fort, Hiver, Espagne, puis le thème sombre. **Attendu :** dans chaque thème, les tuiles se détachent nettement du fond ; aucune ne se fond dedans.
4. À 130 % de taille de texte. **Attendu :** les tuiles restent lisibles et séparées, rien n'est coupé.

## Fil d'actualité : la bascule « Aujourd'hui | Le fil » (PRODUIT-128)

Interrupteur newsFeed allumé.

1. Accueil, côté Aujourd'hui : la date à gauche (« Mercredi 18 novembre »), à droite un bouton vert pâle « Le fil » avec la pastille jaune des nouveautés et une flèche. Plus de segment noir.
2. Toucher le bouton : le fil s'ouvre. À gauche « Le fil de la famille », à droite un bouton blanc « < Aujourd'hui », sans pastille.
3. Toucher « Aujourd'hui » : retour à l'Accueil du jour.
4. TalkBack : « Voir le fil, 4 nouveautés » puis « Revenir à Aujourd'hui ».
5. Taille du texte à 130 % : les deux boutons restent lisibles ; si la place manque, le bouton passe sous le titre.
6. Interrupteur newsFeed éteint : aucune bascule, l'Accueil est inchangé.

## Un seul cœur pour réagir (PRODUIT-139)

Deux téléphones, A et B. Le fil d'actualité est allumé.

1. Sur A, ouvre le fil. **Attendu :** sous chaque actualité, un seul cœur vide, puis « 💬 » et « Commenter ». Il n'y a plus les six cases, ni « Modifier », « Masquer pour moi » ou « Retirer » sur la carte.
2. Touche le cœur une première fois. **Attendu :** il devient ❤️, et « ❤️ 1 » s'affiche à côté. Une bulle sombre apparaît au-dessus, « Reste appuyé pour choisir une autre réaction », avec les six émojis. Elle part seule après 4 s, ou quand tu la touches.
3. Touche encore le cœur. **Attendu :** ta réaction est retirée. La bulle ne revient plus, même après avoir fermé l'appli.
4. Reste appuyé sur le cœur. **Attendu :** une barre avec ❤️ 👏 🎉 😂 😮 👍 au-dessus. Choisis 👏. **Attendu :** le bouton montre 👏. Un toucher le retire.
5. Sur B, mets ❤️ sur la même actualité. **Attendu :** sur A, « 👏❤️ 2 » ou « ❤️👏 2 ». Touche ce total : la liste « Qui a réagi », avec chaque prénom et son émoji.
6. Touche la carte pour ouvrir l'actualité. **Attendu :** le même cœur. En bas, en petit, « Modifier · Retirer » si tu es l'auteur. « Masquer pour moi » n'apparaît que pour une personne nommée. L'admin principal voit « Retirer ».
7. Avec TalkBack, place-toi sur le cœur. **Attendu :** « Mettre un cœur », puis l'action « Choisir une réaction ».
8. **Administration**, « Voir comme… » un membre. **Attendu :** le cœur ne réagit pas, et aucune bulle ne s'affiche.

## Nommer quelqu'un avec « @ » (l'admin, 19/11)

Deux téléphones, A et B, de deux membres différents. Publier Firebase a été lancé avant l'APK (règles et notifications).

1. Sur A, **Une actualité**. **Attendu :** plus de cases à cocher « Nommer des membres ». Sous le texte, « Pour nommer quelqu'un, écris « @ » puis son prénom. »
2. Écris « Bravo @ ». **Attendu :** une liste sous le champ, par foyer, avec la photo et le prénom de chacun, enfants compris, sans toi. Écris « @no » : seuls les prénoms qui commencent par « no » restent, avec ou sans accent.
3. Touche un prénom. **Attendu :** « @Prénom » s'écrit en gras, dans la couleur de l'appli, suivi d'un espace. La liste se ferme.
4. Mets le curseur juste après ce nom et efface une fois. **Attendu :** tout « @Prénom » part d'un coup.
5. Nomme B, puis publie. **Attendu :** sur la carte du fil et sur l'écran de l'actualité, « @Prénom » est en gras. Le toucher ouvre la fiche de B. B reçoit la notification habituelle d'une actualité où il est nommé, et « Masquer pour moi » lui est proposé en bas de l'actualité.
6. Ouvre une ancienne actualité où quelqu'un avait été coché. **Attendu :** « Avec Prénom » reste affiché sous le texte. Modifie le texte et enregistre : la personne reste nommée.
7. Sous un événement, écris un commentaire « @B tu prends le pain ? » en choisissant B dans la liste. **Attendu :** le nom est en gras dans le commentaire. B reçoit « A t'a nommé dans un commentaire », avec le titre de l'événement, même si B avait choisi « Ne plus être prévenu ». B ne reçoit pas en plus « A a commenté ». Toucher la notification ouvre l'événement.
8. Même essai sous une actualité, depuis le fil (« Commenter ») puis depuis l'écran de l'actualité. **Attendu :** la même notification, qui ouvre l'actualité.
9. Sous une recette, nomme B. **Attendu :** le nom est en gras et ouvre la fiche de B. Pas de notification : les commentaires de recettes n'en envoient pas.
10. Modifie un de tes commentaires d'événement et retire le nom. **Attendu :** le texte change, sans gras.
11. **Administration**, « Voir comme… » un membre. **Attendu :** les noms sont en gras, mais les toucher n'ouvre rien, et il n'y a aucun champ pour écrire.

## Nommer quelqu'un dans la description d'un événement ou d'un coup de main (l'admin, 19/11)

Deux téléphones, A et B, de deux membres différents. Publier Firebase a été lancé avant l'APK.

1. Sur A, **Planning** > **+ Ajouter** > un événement, puis « Ajouter une note ». Écris « @ ». **Attendu :** la liste des membres par foyer, sans toi. Choisis B : « @B » s'écrit en gras. Un retour arrière juste après l'efface d'un bloc.
2. Enregistre. **Attendu :** B reçoit « A t'a nommé dans « Titre » », avec le début de la note, et pas en plus la notification habituelle du nouvel événement. Toucher la notification ouvre l'événement. Sur l'écran de l'événement, « @B » est en gras et ouvre la fiche de B.
3. Modifie l'heure de l'événement sans toucher la note. **Attendu :** B reçoit la notification habituelle du changement, pas un second « t'a nommé ».
4. Même essai sur un événement qui se répète. **Attendu :** une seule notification « t'a nommé » pour la série, et chaque jour de la série montre le nom en gras.
5. **Entraide** > demander un coup de main, préviens B et une autre personne. Dans la note, écris « @ ». **Attendu :** seules les personnes prévenues sont proposées. Choisis B et envoie. **Attendu :** B reçoit « A t'a nommé dans « Titre » » à la place de la demande habituelle. L'autre personne reçoit la demande habituelle.
6. En « Voir comme », ouvre l'événement et le coup de main. **Attendu :** les noms sont en gras, mais les toucher n'ouvre rien.

## Fil d'actualité de l'Accueil (récit 67)

Module « Fil d'actualité » allumé dans Administration > Modules (éteint, l'Accueil ne change pas, même pour l'admin principal).

1. Ouvre l'appli. **Attendu :** l'Accueil s'ouvre sur « Aujourd'hui », avec « Aujourd'hui | Le fil » sous « Bonjour ». Un chiffre jaune à côté de « Le fil » compte ce que les autres ont ajouté depuis ta dernière visite.
2. Touche « Le fil ». **Attendu :** les cartes du plus récent au plus ancien, sous « Aujourd'hui », « Hier », puis « Lundi 16 novembre ». « Tout Familia » reste en bas. Le chiffre disparaît.
3. Sur un autre téléphone, ajoute un événement au Planning. **Attendu :** une carte « Planning » arrive en haut du fil, avec la date, l'heure, « J'y vais » et le dernier commentaire s'il y en a. « J'y vais » répond « Oui » et disparaît. Toucher la carte ouvre l'événement.
4. Un jour d'anniversaire. **Attendu :** une carte « Anniversaire · Prénom a N ans », avec « Lui souhaiter » qui ouvre sa fiche (si les vœux d'anniversaire sont allumés).
5. Touche « Voir plus ancien ». **Attendu :** les 14 jours d'avant s'ajoutent en bas.
6. En « Voir comme ». **Attendu :** le fil se lit, sans « J'y vais » ni « Lui souhaiter ». Jamais rien des Cadeaux.
7. Ajoute trois photos à l'album d'un événement passé, ou d'un voyage que toute la famille suit. **Attendu :** une carte verte « Photos » avec le titre, « 3 nouvelles photos » et les vignettes. Les photos d'un même jour et d'un même album font une seule carte. Toucher la carte ouvre l'album sur la photo la plus récente.
8. Ajoute des photos à un voyage que quelqu'un ne suit pas (un voyage surprise). **Attendu :** aucune carte, même sur le téléphone de quelqu'un qui le suit.
9. Ajoute une recette. **Attendu :** une carte orange « Recette » avec son titre, « La recette de … » si l'origine est notée, la photo du plat si elle existe et le dernier commentaire. Toucher la carte ouvre la recette.

## Se souvenir en un seul lieu (récit 71)

Module « Fil d'actualité » allumé. Éteint, Tout Familia et l'Accueil restent comme avant : c'est le retour arrière.

1. Ouvre **Tout Familia**. **Attendu :** une note verte en haut explique où sont passés les souvenirs. Sous « Se souvenir » : Le fil, Albums, Arbre et Capsule. « Qui est-ce ? » est sous « Se faire plaisir ». Plus de Souvenirs ni de Actualités. « Notre année » n'y est que du 26/12 au 10/01.
2. Reviens, puis rouvre **Tout Familia**. **Attendu :** la note verte ne revient plus.
3. Touche **Le fil**. **Attendu :** l'Accueil s'ouvre directement sur « Le fil ».
4. En haut du fil. **Attendu :** ton avatar, « Une photo, une actualité… », un bouton photo vert pâle et « Publier » en noir. Les trois ouvrent l'écran pour publier une actualité. En « Voir comme », la barre n'est pas là.
5. Mets la taille du texte à 130 %. **Attendu :** la phrase passe au-dessus, les deux boutons dessous, rien n'est coupé.
6. Le jour où une capsule s'ouvre pour toi. **Attendu :** une carte pêche « Capsule », « La capsule de … s'est ouverte » et « Ouvrir », qui ouvre la capsule. Elle n'arrive pas chez ceux à qui elle n'est pas destinée.
7. Un jour avec un souvenir d'il y a un an. **Attendu :** une carte verte « Il y a un an » avec la vignette, le titre et « Revoir l'album ». La carte de l'Accueil « Aujourd'hui » est toujours là.
8. Un dimanche avec des photos, un anniversaire ou un voyage en cours. **Attendu :** une carte lilas « La semaine de la famille » avec les chiffres, les vignettes et « Revoir la semaine », qui ouvre le récap. Les autres jours, pas de carte.
9. Du 26/12 au 10/01. **Attendu :** une carte verte « Notre année » avec « Regarder », qui ouvre l'année.

## Albums par mois (récit 71)

Module « Fil d'actualité » allumé. Éteint, Albums reste la liste d'avant.

1. Ouvre **Tout Familia**, puis **Albums**. **Attendu :** « Toutes les photos de la famille, rangées toutes seules. », puis un bouton noir « Diaporama de novembre » qui ouvre le diaporama du mois.
2. **Attendu :** les albums rangés par mois (« Novembre 2026 », « Octobre 2026 »…), deux par ligne, avec une couverture aux coins arrondis, le titre, puis « 12 photos · Prénom ».
3. Publie une actualité avec une photo. **Attendu :** en tête du mois, un album « Photos du fil » avec la pastille verte « Du fil ». Touche-le : toutes les photos du fil du mois, trois par ligne. Une photo ouvre sa actualité.
4. Masque une actualité pour toi. **Attendu :** ses photos quittent « Photos du fil » chez toi seulement.
5. Un voyage surprise (que quelqu'un ne suit pas). **Attendu :** il n'apparaît pas dans Albums, même chez ceux qui le suivent. Il reste dans l'écran Voyages.
6. Mets la taille du texte à 200 %. **Attendu :** un album par ligne, les titres restent lisibles.

## Sondage lancé depuis un événement (retour du 18/11)

1. Ouvre un événement, puis **Lancer un sondage**. **Attendu :** en haut, « Pour : <titre> · <date> », sans moyen de le changer. Les invités de l'événement sont cochés.
2. **Attendu :** « De quoi parle le sondage ? » avec « La date », « Le lieu », « Le menu » et « Autre question sur <titre> ». Il n'y a plus d'exemples sans rapport, comme le repas de Noël.
3. Touche « Le lieu ». **Attendu :** la question devient « Où fait-on <titre> ? », reste modifiable, et les réponses sont des choix libres. Touche « La date ». **Attendu :** « Quelle date pour <titre> ? » avec des dates à proposer.
4. Écris ta propre question, puis touche « Autre question sur <titre> ». **Attendu :** ta question reste.
5. Envoie, puis clôture le sondage. **Attendu :** il apparaît sur la page de l'événement, et la date de l'événement ne change pas toute seule.
6. Lance un sondage depuis l'écran **Sondages** ou l'Accueil. **Attendu :** le formulaire libre de toujours, avec « Trouver une date » ou « Choix libre ».

## Le Planning (PRODUIT-126)

Seul Planning depuis PRODUIT-131 : l'interrupteur « Nouveau Planning », l'ancien écran et sa vue « Liste » sont retirés.

1. Ouvre l'onglet **Planning**. **Attendu :** en haut, « ‹ Du … au … ▾ › », avec en dessous « Semaine · toute la famille ». Dans la barre, à côté de « ? », un « + » rond, et plus de rond lilas du foyer (l'admin le 18/11). Il n'y a plus de bouton « Ajouter » en bas, ni d'onglets « Mois | Liste ».
2. **Attendu :** la frise de 7 jours, comme sur l'Accueil, avec le même mot pour chaque jour. Aujourd'hui est choisi. Sous la frise, « Aujourd'hui, … », puis les jours suivants de la semaine qui ont quelque chose.
3. Regarde une carte. **Attendu :** à gauche, un bloc pâle avec l'heure en gros (« 18 ») et les minutes dessous (« h00 »), « Journée » s'il n'y a pas d'heure. Au milieu : le titre, le lieu, la note s'il y en a une, les photos de ceux qui y vont (4 au plus, puis « +2 »), et « 3 y vont » en vert, ou « Tu y vas ». À droite, la photo de couverture s'il y en a une.
4. Pour un anniversaire, **attendu :** un gâteau et « Journée » dans le bloc. Pour un voyage de plusieurs jours, **attendu :** « JOUR 2 sur 3 », avec les dates à la place du lieu.
5. Touche les flèches. **Attendu :** la semaine change. La flèche de gauche est grisée sur la semaine d'aujourd'hui.
6. Touche le titre. **Attendu :** le choix « Semaine » ou « Mois ». Choisis « Mois ». **Attendu :** « Novembre 2026 ▾ », une grille blanche avec le chiffre, le mot et la pastille de chaque jour. Touche un jour : il passe en noir et ses cartes s'affichent dessous.
7. **Attendu :** le sous-titre dit toujours « toute la famille » : il n'y a plus de filtre par foyer.
8. Sur le téléphone d'un enfant qui a l'appli : **attendu :** « Ajouté par toi » apparaît sur ce qu'il a créé.
9. Mets la taille du texte à 130 %. **Attendu :** le titre passe sur deux lignes, sans être coupé. Les mots de la frise peuvent être coupés, mais la carte du jour touché les donne en entier.
10. Dans Administration > Modules. **Attendu :** plus de ligne « Nouveau Planning ».

## Nouvel onglet Cadeaux (PRODUIT-119 à 121)

Depuis le 23/11, « Liste unique » n'a plus d'interrupteur : le nouvel onglet est le seul, et l'ancien est retiré.

1. Ouvre **Cadeaux**. **Attendu :** si tu prépares une surprise, une carte noire « Surprise en préparation » en tête. Puis « À venir » : le prochain anniversaire des 30 jours en relief (« … fête ses … ans », « Ses envies », et « Surprise » s'il y a déjà une surprise en cours pour lui), puis les autres anniversaires. Pas de ligne Noël. Puis « Mes envies », puis « La famille » : ton foyer ouvert, les autres repliés. Aucune puce « Toutes », « Noël … » ou « Anniversaire de … ». Touche une ligne « Anniversaire de … » : ses envies s'ouvrent.
2. Regarde une carte de personne. **Attendu :** sa couleur à gauche, son anniversaire et seulement « N envies ». Jamais un nombre d'idées ni de réservations. Le bouton « Surprise » n'apparaît que si une surprise est en cours pour cette personne : pour en commencer une, passe par « Préparer une surprise ». Il ouvre « Surprise pour … », et l'en-tête dit que la personne ne voit jamais cette liste.
3. Pendant la démo, n'ouvre pas cet onglet devant la table : le Mode présentation a été retiré le 18/11. Montre-le avec « Voir comme » un autre membre que la personne fêtée.
4. **Administration**, « Voir comme… », choisis la personne dont l'anniversaire approche. **Attendu :** « Tu fêtes tes … ans » en relief. Aucune surprise, aucune réservation, aucun « Ce que j'offre ».
5. « Voir comme » un enfant. **Attendu :** « Mes envies » en tête. Sur les cartes des autres, « Ses envies » seulement, jamais « Surprise » ni « Préparer une surprise ».
6. Mets la taille du texte à 200 %. **Attendu :** les noms de foyer passent sur deux lignes, rien n'est coupé et tous les boutons restent faciles à toucher. Avec TalkBack, « Ses envies » se lit « Envies de … », et « Surprise » se lit « Surprise pour … ».
7. Réseau faible : refais les étapes 1 et 3 en mode avion, puis en « 2G seulement », comme dans « Démo du 21 : première arrivée, Accueil, Planning et événement sur un réseau faible ». **Attendu :** l'onglet déjà vu s'affiche avec le bandeau « Hors ligne », sans écran blanc ni roue sans fin.
8. **Administration**, puis **Modules**. **Attendu :** plus de « Nouvel onglet Cadeaux » ni de « Une seule liste d'envies par personne ».

## Nouvelle fiche de membre (PRODUIT-114 à 117)

Depuis le 18/11 (PRODUIT-131), c'est la seule fiche : plus d'interrupteur ni d'ancienne fiche. Fais ces essais sur ton téléphone et celui de ta compagne avant le gel du 20 au soir.

1. Dans **Famille**, ouvre la fiche d'un adulte. **Attendu :** un bandeau à sa couleur, sa photo ronde, son âge, « Anniversaire dans … ». Puis les boutons ronds (Vœux, Appeler, Itinéraire) et une carte par section. Jamais de menu ⋮.
2. Ouvre ta propre fiche. **Attendu :** « Ma fiche » en haut, un crayon sur les cartes que tu peux remplir, la jauge « Ta fiche est remplie à … % », et le bouton appareil photo sur ta photo. Tes envies ne montrent que leurs titres, jamais « Réservé » ni « Pris ».
3. Ouvre la fiche d'un enfant. **Attendu :** pas de « Coordonnées », mais « Pour joindre …, passe par ses parents », avec « Appeler … » pour chaque parent qui a donné son téléphone.
4. Ouvre la fiche de la personne dont l'anniversaire approche. **Attendu :** « Ce que je lui offre » y est, sur ton téléphone seulement : n'ouvre donc ni sa fiche ni la tienne devant la table, depuis le retrait du Mode présentation (18/11).
5. **Administration**, « Voir comme… » cette personne, puis ouvre sa fiche. **Attendu :** aucune surprise, réservation ni « Ce que j'offre ». Pas de jauge ni de bouton photo, car « Voir comme » n'écrit rien.
6. Mets la taille du texte à 200 %. **Attendu :** le prénom, l'adresse et les boutons passent à la ligne sans être coupés. Avec TalkBack, chaque bouton dit ce qu'il fait.
7. Réseau faible : ouvre une fiche déjà vue en mode avion, puis en « 2G seulement », comme dans « Démo du 21 : première arrivée, Accueil, Planning et événement sur un réseau faible ». **Attendu :** la fiche s'affiche, sans écran blanc. « Appeler » ouvre le téléphone même sans réseau.
8. **Administration**, puis **Modules**. **Attendu :** plus de « Nouvelle fiche de membre » dans « Nouvelles versions ».
9. Sur ta fiche, ajoute ton téléphone dans « Coordonnées ». **Attendu :** il s'enregistre. S'il affiche une erreur, Publier Firebase n'a pas été lancé depuis l'arrivée de la fiche : lance-le.

## Résumé du soir des notifications (récit 70, DESIGN-31)

Avant : « Publier Firebase », puis l'APK. Deux téléphones, A et B, de deux membres adultes.

1. Interrupteur « Résumé du soir des notifications » éteint (Administration > Modules). Dans la journée, B commente un événement de A : A reçoit la notification tout de suite, comme avant. Les réglages de notifications de A ne montrent pas la partie « Résumé du soir ».
2. Allumer l'interrupteur. Sur A, Famille > Notifications : la partie « Résumé du soir » montre Réactions, Commentaires, Question de la semaine, Souvenirs, tous sur « Dans le résumé de 19 h ».
3. Avant 19 h, B réagit à une Actualité de A et commente un événement : rien ne sonne chez A.
4. B ajoute un événement, publie une Actualité, demande un coup de main : A les reçoit tout de suite.
5. À 19 h (la tâche passe toutes les 30 minutes, donc entre 19 h et 19 h 30) : A reçoit une seule notification « Ce soir dans Familia », « 2 notifications : … ». Le « Résumé du jour », s'il est allumé, part aussi à partir de 19 h et plus à 18 h.
6. Sur A, couper « Commentaires » (le texte passe à « Tout de suite »). Avant 19 h, B commente : A reçoit la notification tout de suite. Une réaction attend toujours 19 h.
7. Après 19 h, un commentaire ou une réaction arrive tout de suite.
8. « Calme la nuit » reste prioritaire : après 22 h, un commentaire attend 8 h, comme avant.
9. Éteindre l'interrupteur : tout repart comme au point 1, et la partie « Résumé du soir » disparaît des réglages.

## Où se passe un événement (récit 74)

Avant : « Publier Firebase », puis l'APK. Un téléphone d'adulte. Dans Famille, un foyer A avec une « Adresse du foyer » remplie, un foyer B sans adresse.

1. Planning > « + ». Sous la date, la partie « Où (facultatif) » propose « Chez un foyer », « Adresse » et « Autre », chaque ligne facile à toucher. « Autre » est choisi.
2. Choisir « Chez un foyer » : la liste des foyers de la famille s'ouvre en dessous. Toucher A. Enregistrer. La fiche de l'événement montre « A » sous l'heure, avec le bouton « Itinéraire » : il ouvre Maps (ou demande Maps ou Waze) sur l'adresse du foyer A.
3. Modifier l'événement, choisir le foyer B : la phrase « Ce foyer n'a pas encore d'adresse… » s'affiche. Enregistrer : la fiche montre « B », sans « Itinéraire ». Ajouter une adresse au foyer B dans Famille : la fiche de l'événement montre « Itinéraire » tout de suite.
4. Renommer le foyer A dans Famille : l'événement chez A montre le nouveau nom.
5. Nouvel événement, « Adresse », taper « 10 rue de la Paix, Paris ». Enregistrer : « Itinéraire » ouvre Maps sur cette adresse, même avec l'interrupteur « Lieux et « Rejoignez-moi » » éteint.
6. Dans Maps, « Partager » un lieu et copier le lien. Nouvel événement, « Adresse », coller le lien : le champ montre le nom du lieu (un lien court maps.app.goo.gl reste tel quel). « Itinéraire » ouvre ce lieu.
7. « Autre », taper « Au gymnase » : la fiche montre « Au gymnase », avec « Itinéraire » seulement si l'interrupteur « Lieux et « Rejoignez-moi » » est allumé, comme avant.
8. Un événement créé avant cette version, avec un lieu : il s'ouvre en « Autre », son texte est là, rien ne change.
9. Changer d'avis : choisir un foyer puis « Autre » vide le champ (le nom du foyer n'y reste pas). « Chez un foyer » sans foyer touché enregistre l'événement sans lieu.
10. Un événement qui revient (si « Événements qui reviennent » est allumé), « Chez un foyer » A : chaque jour de la série montre A et son « Itinéraire ».
11. Avec le texte à 130 % (Réglages Android) : les lignes restent lisibles, rien n'est coupé.

## « + Ajouter » en bas du Planning (récit 75)

Un téléphone d'adulte, l'interrupteur « Sondages » allumé.

1. Planning : la barre du haut n'a plus ni « + » rond ni « Sondages ». En bas à droite, un bouton jaune « + Ajouter », comme « Demander » dans Entraide.
2. Touche « + Ajouter » : une feuille monte du bas, « Que veux-tu ajouter ? », avec « Un événement » et « Un sondage ». Glisser la feuille vers le bas la ferme sans rien faire.
3. « Un événement » ouvre le formulaire d'un nouvel événement, comme l'ancien « + ».
4. « Un sondage » ouvre la création d'un sondage, où l'on choisit son motif (date ou question libre).
5. Tant qu'un sondage est en cours, une carte « Sondages » est en tête du Planning : « 2 sondages en cours », ou « 1 sondage attend ta réponse » avec une pastille. La toucher ouvre la liste des sondages. Sans sondage en cours, il n'y a pas de carte.
6. Fais défiler jusqu'en bas : le dernier événement n'est pas caché par « + Ajouter ».
7. Le sondage depuis la fiche d'un événement marche comme avant.
8. Éteins « Sondages » : « + Ajouter » ouvre tout de suite le formulaire d'événement, sans la feuille, et la carte disparaît.
9. Sur le téléphone d'un enfant avec l'appli : « + Ajouter » ouvre directement un événement (un enfant ne crée pas de sondage), et la carte « Sondages » reste là pour répondre.
10. Avec le texte à 130 % puis au maximum : le bouton, la feuille et la carte restent lisibles, rien n'est coupé.

## Mise à jour plus visible (DESIGN-47, F puis D)

Un téléphone avec l'appli d'avant, puis « APK de publication » lancé pour une version plus récente.

1. Ouvre Familia. **Attendu :** l'écran s'assombrit et une feuille blanche monte du bas : l'olivier, « NOUVELLE VERSION », « Une nouvelle version est prête », « Ça prend 2 minutes… », un gros bouton noir « Mettre à jour » et « Plus tard » en dessous.
2. Touche « Plus tard ». **Attendu :** la feuille se ferme, et une carte foncée apparaît au-dessus de « Tout Familia » (au-dessus des onglets ailleurs) : olivier cerclé de jaune, étiquette jaune « NOUVEAU », bouton jaune « Mettre à jour ».
3. Ferme Familia complètement puis rouvre-la. **Attendu :** pas de feuille cette fois (une seule fois par version), seulement la carte foncée.
4. Touche « Mettre à jour » sur la carte : la mise à jour démarre comme avant (la famille qui tourne autour de l'arbre).
5. Variante : à l'étape 1, touche « Mettre à jour » : la mise à jour démarre directement. Glisser la feuille vers le bas ou le bouton Retour font comme « Plus tard ».
6. Avec le texte à 130 % : la feuille défile si besoin, et sur la carte « Plus tard » et « Mettre à jour » passent l'un sous l'autre, sans rien couper.
7. TalkBack : sur la feuille, il lit le titre, puis la phrase, puis les deux boutons.


## Cartes Planning du fil d'actualité plus simples (retour d'essai, 20/11)

1. Ajoute un événement dans le Planning, puis ouvre les Actualités. **Attendu :** la carte montre l'étiquette « Planning », le bloc de date, le titre, le jour et l'heure de l'événement, et « J'y vais ». Plus de photo, de prénom ni d'heure de création en haut.
2. Avec un événement déjà créé avant cette version à une date de naissance (par exemple « Anniversaire de … » le 7 décembre 1990). **Attendu :** la carte du fil montre le prochain anniversaire (« Lundi 7 décembre », sans l'année de naissance), et pas « J'y vais ».
3. Un événement de la semaine dernière garde sa propre date.
4. Planning, « + Ajouter », Événement : titre « Anniversaire de Nina », date le 7 décembre 1990, Enregistrer. **Attendu :** sous la date, « Cette date est passée depuis plus d'un an. Pour un anniversaire, ajoute plutôt la date de naissance sur la fiche de la personne… », et rien n'est enregistré. Un événement d'il y a une semaine s'enregistre comme avant, et modifier un ancien événement reste possible.

## Formulaire d'événement en tuiles (récit 77, DESIGN-50)

1. Planning, « + Ajouter », Événement. **Attendu :** fond du thème, rond Retour, « Nouvel événement » et le rond « ? ». Quatre tuiles : L'événement, Quand, Où, Pour qui, puis « Ajouter une note » et le bouton noir « Ajouter au planning » fixé en bas.
2. Quand : touche « Demain ». **Attendu :** la pilule devient foncée. « Autre jour » ouvre le calendrier, et le jour choisi s'affiche en pilule.
3. Touche la case « À » : l'horloge s'ouvre. Choisis 14 h 00 : la case affiche « 14 h 00 ». « Sans heure » l'efface.
4. Se répète : « Chaque semaine ». **Attendu :** une ligne colorée « Chaque semaine, le … » avec « Changer », qui montre « Se termine ». « Autre… » ouvre tous les rythmes. Il n'y a pas de photo de couverture pour une nouvelle série.
5. Où : « Chez un foyer » affiche les foyers en pilules. « Une adresse » montre le champ, et un lien Maps collé devient l'adresse. « Autre » donne un texte libre.
6. Pour qui : tous les choix sont visibles en ronds (Toute la famille, le foyer, Moi, les enfants avec leur photo). Un toucher suffit.
7. Laisse le titre vide et touche « Ajouter au planning ». **Attendu :** la page remonte au titre, avec l'erreur dessous.
8. Ouvre un événement existant, puis Modifier. **Attendu :** « Modifier l'événement », le bouton « Enregistrer » en bas, et « Supprimer l'événement » tout en bas de la page, en rouge pâle. Pour une série, « Enregistrer » demande toujours « Cette fois seulement » ou « Celle-ci et les suivantes ».
9. Avec le texte à 130 % puis au maximum : les pilules vont à la ligne, rien n'est coupé. TalkBack lit les titres de tuile comme des en-têtes, et les pilules et les ronds comme des boutons radio.

## Tout Familia en feuille (feuille v2, DESIGN-1 et DESIGN-2 du 19/12)

1. Sur l'Accueil, touche le rond noir du milieu. **Attendu :** une feuille crème monte (environ 0,3 s) au-dessus de la barre du bas, qui reste visible ; le reste de l'écran passe sous un voile sombre. Le rond affiche une croix. En haut : une poignée, « Tout Familia » et une loupe ronde. Puis trois panneaux beiges : S'organiser (Planning, Sondages), Se faire plaisir (Cadeaux, Voyages, Recettes, Défis), Se souvenir (Albums, Capsule, Qui est-ce ?), 4 par ligne, le nom sous chaque rond. « Qui est-ce ? » tient sur 2 lignes au pire (« Qui » puis « est-ce ? »), jamais « est- » seul.
2. Appuie sur Voyages sans lâcher. **Attendu :** un fond un peu plus sombre aux coins arrondis derrière toute la tuile, rien ne bouge. Lâche : la feuille se ferme et Voyages s'ouvre.
3. Rouvre la feuille et ferme-la de 4 façons, une à la fois : la croix du rond ; toucher le voile (en haut de l'écran) ; glisser la feuille vers le bas ; le geste Retour (la feuille rétrécit en suivant le doigt, puis se ferme ; si tu relâches le geste sans aller au bout, elle reprend sa place). **Attendu :** chaque fois la feuille descend (0,2 s), la croix redevient le rond à points, l'écran d'avant est intact.
4. Feuille ouverte, touche l'onglet Famille. **Attendu :** la feuille se ferme et Famille s'ouvre.
5. Touche la loupe. **Attendu :** le champ « Chercher un module » remplace le titre, le clavier s'ouvre et la feuille remonte au-dessus. Tape « ca » : restent Cadeaux et Capsule, le panneau S'organiser disparaît. Tape « zzz » : « Aucun module ne porte ce nom. ». Touche la croix à droite du champ : la recherche se vide et le titre revient.
6. Téléphone en police 130 % (Réglages › Affichage › Taille de la police). **Attendu :** la feuille prend toute la hauteur sous l'heure, 3 modules par ligne, ronds plus grands, on fait défiler. À 200 % : une ligne par module (rond, nom, pastille jaune à droite).
7. Animations supprimées (Accessibilité › Supprimer les animations). **Attendu :** la feuille apparaît et disparaît en fondu court, sans glisser.
8. Contraste fort. **Attendu :** feuille blanche, panneaux bordés de noir, texte noir.
9. TalkBack : rond fermé « Tout Familia » (« Tout Familia, 5 nouveautés » s'il y en a), rond ouvert « Fermer Tout Familia », à l'ouverture « Tout Familia », chaque tuile « Sondages, 2 nouveautés ».
10. Tablette. **Attendu :** la feuille garde au plus 640 dp de large, centrée.

## Barre du bas : Tout Familia au centre, Planning en page (récit 82, DESIGN-55)

1. Ouvre Familia. **Attendu :** la barre affiche Accueil, Cadeaux, un rond noir au centre (légèrement au-dessus de la barre, avec un anneau clair et la pastille jaune s'il y a des nouveautés), Entraide et Famille. Il n'y a plus d'onglet Planning, ni la barre noire « Tout Familia » au-dessus des onglets.
2. Touche le rond noir : la feuille « Tout Familia » s'ouvre, avec Planning en tête.
3. Sur l'Accueil, touche « Tout le planning ». **Attendu :** le Planning s'ouvre comme une page, avec un rond Retour à gauche du titre, « + Ajouter » en bas et la carte Sondages. Dans la barre, Accueil reste allumé.
4. Touche le rond Retour, puis refais l'étape 3 et utilise le retour d'Android : les deux ramènent à l'Accueil.
5. Touche une notification d'événement ou d'un sondage : l'événement ou le Planning s'ouvre comme avant.
6. TalkBack sur le rond : « Tout Familia, 3 nouveautés » (ou « Tout Familia » sans nouveauté).
7. Avec le texte à 130 % puis au maximum : les libellés des 4 onglets restent visibles, entiers, sur une ligne et tous de la même taille (jamais plus petits qu'au réglage normal), et les dessins ne sont pas coupés. Sur une tablette, le rond est en bas de la barre latérale, sous les onglets.

## Formulaires Bon plan et Bonne adresse en tuiles (récit 78, DESIGN-51)

1. Entraide, Bons plans, « Publier », « Un bon plan ». **Attendu :** un bandeau jaune pâle avec un bouclier, « Partagé avec toute la famille : pas de mot de passe ni de code de porte ici. ». Puis trois tuiles : « Le bon plan », « Jusqu'à quand » et « Où le trouver ». En bas, un bouton noir « Publier pour la famille » qui reste en place quand tu fais défiler.
2. Touche « Publier pour la famille » sans rien remplir. **Attendu :** la page remonte à « Le bon plan », et « Donne un titre au bon plan. » s'affiche en rouge sous le titre.
3. Touche « Ce week-end ». **Attendu :** la puce devient noire, et une ligne lilas dit « Jusqu'au dimanche …, puis il disparaît tout seul. ». « Dans une semaine » donne le jour 7 jours plus tard.
4. Touche « Autre jour ». **Attendu :** le calendrier ne propose que les jours d'aujourd'hui à dans 3 mois. Le jour choisi s'affiche en puce noire, par exemple « Jeu. 3 déc. ».
5. Ajoute une photo. **Attendu :** elle s'affiche dans la tuile « Le bon plan », avec « Changer la photo » et « Retirer la photo ».
6. Mets « exemple » dans Lien, puis publie. **Attendu :** la page descend à « Où le trouver », avec l'erreur du lien sous le champ.
7. « Publier », « Une bonne adresse ». **Attendu :** le même bandeau, puis « La bonne adresse » (le nom et « Pourquoi tu la conseilles »), « Catégorie » et « Pour la joindre » (Ville, Téléphone, Lien, avec « Le lien de prise de rendez-vous, par exemple. »).
8. Catégorie : **Attendu :** 6 tuiles avec une icône, sur 3 colonnes. La tuile choisie devient lilas, avec un bord foncé et une coche. Avec le texte à 130 % (Réglages Android, Affichage, Taille de la police), elles passent sur 2 colonnes.
9. TalkBack sur les catégories. **Attendu :** chaque tuile est lue comme une case d'option (« Auto, sélectionné »), dans un groupe.
10. Modifie un bon plan existant. **Attendu :** le bouton du bas dit « Enregistrer », et le bon plan garde ses valeurs.
11. Thème sombre. **Attendu :** les tuiles restent lisibles, le bandeau jaune et la ligne lilas gardent leurs couleurs.

## Formulaire On se prête en tuiles (récit 78, DESIGN-51)

1. Entraide, On se prête, « Ajouter un objet ». **Attendu :** en premier, une grande zone en pointillés « Ajouter une photo ». Puis les tuiles « L'objet » et « Catégorie », et en bas de page « Pas d'argent entre nous : on prête, on rend. ». Le bouton noir « Ajouter l'objet » reste fixé en bas.
2. Touche la zone en pointillés et choisis une photo. **Attendu :** la photo s'affiche en grand, avec « Changer » posé dessus en bas à droite et « Retirer la photo » dessous. « Retirer la photo » demande d'abord une confirmation.
3. Touche « Ajouter l'objet » sans rien remplir. **Attendu :** la page remonte à « L'objet », et « Donne un nom à l'objet. » s'affiche sous le nom, puis « Choisis une catégorie. » sous les catégories.
4. Catégorie : **Attendu :** 6 tuiles avec une icône (Cuisine, Bricolage et jardin, Bébé et enfants, Sport et loisirs, Voyage, Autre), sur 3 colonnes, ou 2 avec le texte à 130 %. La tuile choisie devient lilas, avec une coche. TalkBack les lit comme des cases d'option.
5. Modifie un objet qui a une photo. **Attendu :** sa photo est en haut, et le bouton dit « Enregistrer ».
## Liste « Voyages » en chemin (récit 80, DESIGN-52 B)

1. Accueil ou Planning, Voyages. **Attendu :** fond ciel, quel que soit le thème. En haut, le rond Retour, « Voyages » et le rond « ? ». Dessous, la bascule « À venir | Souvenirs » avec le nombre de voyages passés en jaune. En bas, le bouton noir « + Nouveau voyage » (adultes seulement).
2. « À venir » avec un voyage prévu. **Attendu :** le grand paysage, avec un chemin qui part d'« Aujourd'hui » et monte jusqu'au drapeau, et la bulle « Dans N jours ». Posée sur la dune, la carte « PROCHAIN VOYAGE » montre le titre, « Du dim. 11 au ven. 16 avril 2027 · 6 jours », les visages et les prénoms.
3. Touche le titre de la carte. **Attendu :** le voyage s'ouvre. Touche « Étapes » : le voyage s'ouvre sur le carnet du jour. « À prévoir » : il s'ouvre sur ce qu'il faut emporter. « Comptes » (participant adulte, Comptes allumé) : les comptes s'ouvrent, et Retour ramène au voyage.
4. Avec plusieurs voyages à venir. **Attendu :** seul le plus proche est dans le paysage. Les autres sont sous « Ensuite », triés par date, une ligne blanche chacun, avec une petite vignette du paysage et la pastille « Dans N jours ».
5. Pendant un voyage. **Attendu :** « EN CE MOMENT » sur la carte, la bulle « Jour 3 sur 6 », et le rond du jour en jaune sur le chemin. Si deux voyages ont lieu en même temps, l'autre s'affiche sous « En ce moment ».
6. Sans voyage à venir. **Attendu :** le chemin mène à un point d'interrogation, avec « Et la prochaine aventure ? ».
7. « Souvenirs ». **Attendu :** les voyages passés sur 2 colonnes, du plus récent au plus ancien, avec le paysage pâli, le titre et « Août 2026 · 8 jours ». Sur 1 colonne avec le texte à 130 %.
8. Un voyage surprise que je ne dois pas voir. **Attendu :** il n'apparaît ni dans « À venir », ni dans « Souvenirs ».
9. TalkBack sur la carte. **Attendu :** « La Samoure, du dimanche 11 avril 2027 au vendredi 16 avril 2027, dans 142 jours, avec Inès, Hugo et Noé ».

## L'olivier en mascotte (récit 84, DESIGN-58 variante A)

1. Ouvre l'Accueil. **Attendu :** l'olivier de l'icône (56 dp, fruits de couleur) est à gauche de « Bonjour … ». Le reste de l'Accueil ne change pas.
2. Entraide, Coups de main, sans aucun coup de main. **Attendu :** au centre, l'olivier en grand (120 dp). Ses fruits sont les photos de la famille, ton foyer d'abord : la photo ronde dans un anneau blanc et un contour de la couleur du membre, ou l'initiale sur sa couleur sans photo. Puis la phrase et le bouton, comme avant.
3. Même chose pour Bons plans, On se prête, « Reçus » et le carnet d'idées des Cadeaux quand ils sont vides.
4. Une erreur (pas de réseau au premier chargement, élément supprimé). **Attendu :** l'icône d'avant, pas l'olivier.
5. Coupe le réseau puis ouvre un écran pas encore chargé. **Attendu :** l'olivier en gris à la place de la roue, avec « Pas de réseau pour l'instant… ». Le réseau revient : l'écran se remplit.
6. TalkBack. **Attendu :** l'olivier n'est jamais lu ; seuls les textes à côté le sont.
7. Avec les animations coupées dans Android : rien ne bouge (l'olivier ne bouge jamais).

## Six paysages, Nouveau voyage et Étape refaits (récit 81, DESIGN-53, 56 et 57)

Avant l'APK : lance « Publier Firebase » (les règles acceptent le champ landscape).

1. Voyages, « + Nouveau voyage ». **Attendu :** fond ciel, rond Retour, « Nouveau voyage » et le rond « ? ». En haut, le paysage des dunes avec une étiquette blanche « Ton voyage ». Puis quatre tuiles au bord bleu clair : Le voyage, Le paysage, Qui part ?, Qui suit le voyage ?, et le bouton noir « Créer le voyage » fixé en bas.
2. Tape un nom, puis choisis Départ et Retour. **Attendu :** l'étiquette du haut affiche le nom, puis « dim. 11 → ven. 16 avril · 6 jours ». Un retour avant le départ n'est pas possible : choisir un départ après le retour déplace le retour.
3. Le paysage : touche « Bord de mer ». **Attendu :** la vignette prend un contour foncé et une coche, et le haut de l'écran passe à la mer. Avec le texte à 130 %, les vignettes passent sur 2 colonnes. TalkBack les lit comme des cases d'option.
4. Qui part ? **Attendu :** chaque foyer a une case « Tout le foyer », puis les visages de ses membres. Toi, tu restes coché. Cocher un foyer coche tous ses membres.
5. Qui suit le voyage ? **Attendu :** une ligne « Toute la famille, N personnes, dont les X qui partent » et « Changer ». « Changer » ouvre le choix par foyer ; ceux qui partent restent cochés. Décoche quelqu'un : la ligne devient « N personnes sur M, … ».
6. Laisse le nom vide et touche « Créer le voyage ». **Attendu :** la page remonte à « Le voyage », avec l'erreur sous le nom.
7. Crée le voyage. **Attendu :** l'intérieur du voyage montre le chemin dans la mer (bateaux, parasol), et le ciel du haut suit le paysage. Dans la liste Voyages, le paysage du haut et les vignettes suivent aussi.
8. Modifie le voyage. **Attendu :** « Modifier le voyage », le paysage choisi est coché, « Enregistrer » en bas et « Supprimer le voyage » tout en bas, en rouge pâle.
9. Un ancien voyage, créé avant cette version. **Attendu :** il reste dans les dunes, sans erreur.
10. Dans un voyage, « Ajouter une étape ». **Attendu :** fond ciel, une carte blanche « Dans le voyage · … · 11 → 16 avril », puis les tuiles « Quel type d'étape ? » (5 tuiles avec icône), « Où ? », « Quand ? » et « Une note ». Le bouton noir dit « Ajouter l'étape ».
11. Type Hébergement. **Attendu :** l'aide du lieu devient « Le nom et la ville : … ».
12. Quand : choisis un Départ (Jour et Heure), puis une Arrivée prévue plus tôt le même jour. **Attendu :** « L'arrivée ne peut pas être avant le départ » sous l'arrivée, et la bande bleu pâle avec l'horloge explique le rappel « Bien arrivé ».
13. Modifie une étape. **Attendu :** « Enregistrer » en bas et « Supprimer l'étape » tout en bas, en rouge pâle ; la confirmation ne change pas.
14. Thème sombre, texte à 130 % puis au maximum. **Attendu :** le fond reste ciel, les tuiles restent lisibles, rien n'est coupé.

## Tuiles Planning du fil centrées (20/11)

1. Ajoute un événement, puis ouvre le fil. **Attendu :** une seule rangée centrée verticalement : la case du jour, puis « PLANNING » en petit au-dessus du titre et du jour, puis « J'y vais ». Il n'y a plus de pastille seule sur sa ligne au-dessus.
2. Avec le texte à 130 % : la rangée reste lisible et le titre tient sur 2 lignes au plus.

## Carte anniversaire du jour J (20/11, DESIGN-59)

1. Le jour de l'anniversaire d'un membre fictif (Noé), ouvre le fil. **Attendu :** une grande carte pêche, tout en haut de « Aujourd'hui », au-dessus des nouveautés du jour : la pastille « 🎂 Anniversaire · aujourd'hui », la photo de 72 dp dans un anneau pêche, « Noé fête ses 10 ans » en police des titres, la date dessous, quelques confettis en haut, et un bouton noir « Lui souhaiter » sur toute la largeur. Rien sur les cadeaux.
2. Deux anniversaires le même jour : deux cartes l'une sous l'autre, le plus jeune en premier.
3. Sur son propre anniversaire : la même carte, « C'est ton anniversaire ! », sans bouton.
4. Avec TalkBack : la carte se lit « Anniversaire. Noé fête ses 10 ans aujourd'hui. », puis « Lui souhaiter, bouton ». Les confettis ne sont pas lus et ne bougent pas.
5. Le lendemain : la carte redescend sous « Hier », à sa place.

## Refonte, lot 4 : affiche, à prévoir, valises, capsule et livres (21/11)

Ces écrans passent au nouveau design : des tuiles avec une icône, des pastilles au lieu des ronds à cocher, et le bouton noir fixé en bas. Rien d'autre ne change.

1. Arbre, « Faire l'affiche ». **Attendu :** trois tuiles (le titre, « À partir de qui ? », la feuille). « Toute la famille » puis les ronds des personnes rangés par foyer. Touche une personne : la ligne « … et ses descendants » apparaît sous les ronds. Le bouton noir « Faire l'affiche » reste en bas et devient gris si le titre est vide.
2. Un voyage, « À prévoir » : ajoute une ligne. **Attendu :** « Qui s'en occupe ? » montre « Personne » puis un rond par participant. Un seul rond est choisi à la fois, et la ligne enregistrée montre la bonne personne.
3. Un voyage avec les valises allumées. **Attendu :** chaque valise est une tuile avec une icône de valise, et cocher, ajouter ou retirer une affaire marche comme avant.
4. Nouvelle capsule : touche « Sceller la capsule » sans rien remplir. **Attendu :** l'écran remonte jusqu'au message, en rouge, et les erreurs « Pour qui ? » et « Quand l'ouvrir ? » s'affichent sous leurs tuiles. La case du foyer coche tout le foyer. Le jour se choisit en touchant la case du jour.
5. Recettes, « Faire le livre ». **Attendu :** la couverture en tuile, la photo de couverture en pastilles, puis la tuile des recettes avec « Tout cocher ». Le bouton noir reste en bas.
6. Les photos d'un voyage, « Faire le livre photo ». **Attendu :** le titre et la taille des pages en tuiles (une pastille « A4 en paysage » et une « Carré »), puis les photos comme avant. Le bouton noir reste en bas.
7. Refais 1, 4 et 5 avec le texte à 200 % et en thème sombre. **Attendu :** rien n'est coupé, et le bouton noir ne cache pas le dernier champ.
## Refonte, lot 4 (suite) : comptes et recettes (21/11)

Les écrans suivent les maquettes « Une dépense » et « Une recette ». Rien d'autre ne change.

1. Comptes d'un voyage, « Ajouter une dépense ». **Attendu :** la tuile « La dépense » (Quoi ?, Montant, Devise, la case du jour), la catégorie en tuiles avec une icône, « Qui a payé ? » en ronds, puis « Partagée entre » avec les pastilles et les foyers. Le bouton noir « Ajouter une dépense » reste en bas.
2. Touche le bouton noir sans rien remplir. **Attendu :** l'écran remonte jusqu'à « La dépense » et les erreurs s'affichent sous les champs, en rouge.
3. Mets la devise « USD ». **Attendu :** le champ du taux apparaît avec son aide. Choisis « Montants à la main » : un champ par foyer coché.
4. Ouvre une dépense existante. **Attendu :** le bouton noir dit « Enregistrer », « Voir l'historique » est un lien, et « Supprimer la dépense » est tout en bas, bordé de rouge pâle.
5. Recettes, « Nouvelle recette ». **Attendu :** la case en pointillés « Ajouter une photo du plat » en haut, puis les tuiles « La recette », « Ingrédients », « Étapes » (et « Sa petite histoire » si le livre est allumé). « De qui vient la recette ? » montre « Personne de la famille » puis les ronds par foyer ; le champ « Origine » n'apparaît qu'avec « Personne de la famille ».
6. Les parts : « + » passe de « — » à 1, puis 2 ; « − » depuis 1 revient à « — ». Le bouton noir dit « Ajouter la recette ».
7. Une recette : les ingrédients et les étapes sont des tuiles avec une icône, et « Retirer la recette » est bordé de rouge pâle. La liste des recettes et les comptes gardent leurs cartes, sur le fond du thème.
8. Refais 1 et 5 avec le texte à 200 % et en thème sombre. **Attendu :** rien n'est coupé, et les tuiles des catégories passent sur deux colonnes.

## La carte du voyage, 1re partie : la position des étapes (récit 87, 21/11)

Rien ne change à l'écran. À l'enregistrement d'une étape, le téléphone cherche son lieu et garde un point (latitude, longitude) pour la carte, qui arrive dans la 2e partie.

**Confidentialité :** pour trouver le point, le nom du lieu est envoyé au service de géocodage du téléphone (celui d'Android, fourni par Google), sans compte ni clé ; Familia ne garde que le point (latitude, longitude) dans la fiche de l'étape.

1. Avec le réseau : ajoute une étape « Ajaccio » à un voyage. **Attendu :** elle s'enregistre comme avant, sans attente visible.
2. En mode avion : ajoute une étape « Chez Mamie ». **Attendu :** elle s'enregistre quand même (au plus 3 secondes de plus), sans message d'erreur.
3. Rouvre une étape et change seulement la note. **Attendu :** elle s'enregistre sans rechercher le lieu de nouveau.

**Après la fusion :** lancer « Publier Firebase » avant l'APK (la règle des étapes accepte deux nombres facultatifs, `lat` et `lng`).

## La carte du voyage, 2e partie : la carte (récit 87, 21/11)

Dans le détail d'un voyage, un bouton « La carte » (en bas de la carte du jour, ou un lien « La carte du voyage » dans l'ancienne présentation) ouvre la carte. Il n'apparaît qu'une fois qu'une étape a un point (étape enregistrée avec le réseau depuis la 1re partie).

1. Ouvre un voyage dont deux étapes au moins ont un lieu connu (« Ajaccio », « Bastia »). Touche « La carte ». **Attendu :** le paysage du voyage, les étapes reliées dans l'ordre par un chemin en pointillés, chacune avec son numéro. Le nord est en haut.
2. Touche un point. **Attendu :** il devient jaune et plus grand, et la fiche de l'étape apparaît sous la carte (lieu, rang « Étape 2 sur 4 », type et jour, « Bien arrivé » s'il a été dit). Touche un autre point : la fiche change.
3. Avec un compte qui participe : « Modifier l'étape » ouvre l'étape. Avec un compte qui suit sans partir : pas de bouton, la fiche seule.
4. Une étape dont le lieu n'a pas été trouvé (« Chez Mamie » enregistrée hors ligne) : elle n'est pas sur la carte, mais elle est listée sous la carte dans « Sans point sur la carte », avec son numéro.
5. Un voyage sans aucune étape placée : « Pas encore de carte », et le bouton « La carte » n'est pas proposé dans le détail.
6. Un voyage surprise : la carte est vue par ceux qui ont le droit de voir le voyage, pas par les autres (mêmes règles que les étapes).
7. Texte à 200 % et TalkBack : chaque point se lit « Étape 2 sur 4, Bastia », et le point choisi est annoncé comme sélectionné. Les points se touchent sans viser (56 dp).
8. Aucun GPS : la carte ne suit personne.

**Après la fusion :** rien de plus que « Publier Firebase » de la 1re partie (#463), à lancer avant l'APK.


## « À prévoir » réservé à ceux qui partent (récit 86, 21/11)

Celui qui suit un voyage sans y participer ne voit plus la liste « À prévoir » ni « Pour tout le monde ». Il garde les étapes, les photos de l'album et le « bien arrivé ». Pas de comptes ni de valises pour lui, comme avant.

1. Avec un compte qui participe à un voyage : ouvre le voyage. **Attendu :** la liste « À prévoir » (ou « Pour tout le monde » et les valises) est là et marche comme avant.
2. Avec un compte qui suit le même voyage sans y participer : ouvre le voyage. **Attendu :** les étapes, « Bien arrivé » et les photos s'affichent. La liste « À prévoir » n'apparaît pas, et aucun message d'erreur non plus.
3. Ajoute un participant au voyage depuis le premier compte. **Attendu :** au retour sur le voyage, le deuxième compte voit maintenant la liste.
4. Le rappel « À emporter » de 18 h ne part qu'aux participants avec l'appli.

**Après la fusion :** lancer « Publier Firebase » avant l'APK (les règles changent).

## La carte du voyage : « Position non trouvée » (retour de l'audit AVIS, 22/11)

Un lieu sans adresse précise (« Chez Mamie », « Le camping ») ne donne aucun point. Au lieu de ne rien dire, la carte le dit.

1. Ajoute une étape « Chez Mamie » à un voyage, sans autre étape placée. **Attendu :** « La carte » s'ouvre (même sans point) sur « Pas encore de carte », et dessous « Sans point sur la carte » liste l'étape avec « Position non trouvée ».
2. Avec un compte qui participe : touche « Saisir une adresse ». **Attendu :** l'étape s'ouvre ; écris « 12 rue de la Paix, Ajaccio » : au retour, l'étape a son point sur la carte.
3. Avec un compte qui suit sans participer. **Attendu :** « Position non trouvée » est écrit, sans bouton « Saisir une adresse ».
4. **Essai du géocodeur sur le plus vieux téléphone de la famille, avant d'allumer le module :** ajoute les étapes « Ajaccio », « Gare du Nord, Paris » et « Chez Mamie ». **Attendu :** les deux premières ont un point (en moins de 3 secondes avec le réseau), la troisième dit « Position non trouvée », et aucune n'empêche l'enregistrement. Si le téléphone n'a pas de service de géocodage, toutes disent « Position non trouvée » : c'est acceptable, la carte reste vide sans erreur.

## Le mot de l'étape, 1re partie : les données (récit 88, 21/11)

Rien ne change à l'écran : cette partie prépare le mot, ses cœurs et ses commentaires (règles Firestore, suppression avec l'étape, accès aux données). La page du mot arrive dans la 2e partie.

1. Supprime une étape d'un voyage. **Attendu :** elle disparaît comme avant, sans erreur.
2. Supprime un voyage entier. **Attendu :** il disparaît comme avant.

**Après la fusion :** lancer « Publier Firebase » avant l'APK (règles et fonctions : `onStepDeletedWord`). Un seul lancement pour tout le lot du mot de l'étape.

## Le mot de l'étape, 2e partie : la page du mot (récit 88, 22/11)

Chaque étape a une page « Le mot de l'étape », ouverte depuis l'étape (bouton « Le mot de l'étape ») ou depuis la carte (« Ouvrir l'étape »). Un participant y écrit un mot court et choisit jusqu'à 4 photos de l'album ; ceux qui suivent le lisent et mettent un cœur. Les commentaires arrivent dans la 3e partie.

1. Avec un compte qui participe : ouvre une étape, « Le mot de l'étape ». **Attendu :** le rappel de l'étape, « Ton mot » (compteur 0 / 280), « Les photos » (l'album en grille de 3), « Qui le voit ? » (le nombre de personnes qui suivent), et « Publier le mot » en bas, grisé tant que le mot est vide.
2. Écris un mot, choisis 3 photos : 1 puis 2 puis 3 apparaissent dans des pastilles noires, « 3 choisies sur 4 ». Touche la 2e photo : elle se retire et la 3e devient 2. Une 5e photo ne se choisit pas.
3. « Publier le mot ». **Attendu :** la page se ferme. Rouvre-la : le mot et les photos sont là, le bouton dit « Enregistrer », et « Retirer mon mot » (en rouge pâle) demande confirmation, puis le mot disparaît.
4. Avec un compte qui suit sans participer : ouvre la même étape. **Attendu :** le mot, ses photos (1 grande, 2 côte à côte, 1 grande et 2 petites, ou 4 en carré), le cœur de 112 × 56 avec le nombre, et « Touche le cœur, ou garde le doigt appuyé sur le mot ». Le cœur devient plein à la touche, le nombre monte, les visages de ceux qui en ont mis s'affichent ; touché de nouveau, il se retire. L'appui long sur le mot fait la même chose.
5. Un voyage sans mot : le compte qui suit lit « Pas encore de mot pour cette étape » ; un participant arrive sur la page d'écriture.
6. Un participant qui n'est pas l'auteur du mot : il le lit et met un cœur, sans pouvoir le changer ni le retirer.
7. Supprime une photo de l'album qui était dans le mot. **Attendu :** le mot s'affiche sans elle, sans erreur.
8. Texte à 200 % et TalkBack : le cœur se lit « Mettre un cœur, 5 », chaque photo à choisir se lit « Photo choisie, numéro 2 » ou « Photo de l'album, à choisir ».

**Après la fusion :** rien de plus que « Publier Firebase » de la 1re partie. Les phrases d'aide de cette page (help_*) restent à écrire par le [DEV] principal : elle réutilise pour l'instant l'aide « Voyage ».


## Le mot de l'étape, 3e partie : les commentaires (récit 88, 22/11)

Sous un mot publié, la page de l'étape a un bloc « Commentaires » (le même que celui des événements et des bonnes nouvelles), avec les `@` pour prévenir quelqu'un.

1. Ouvre une étape qui a un mot. **Attendu :** sous le mot (et le cœur), « Commentaires », la phrase « Pas encore de commentaire… » et le champ. Sans mot, ou pendant l'écriture d'un mot neuf : pas de bloc.
2. Écris un commentaire avec `@` et un prénom, envoie. **Attendu :** il apparaît signé, la personne citée est prévenue comme pour un événement.
3. Modifie puis retire ton commentaire. Un autre membre ne peut pas modifier le tien.
4. L'auteur du mot retire le commentaire d'un autre ; l'admin (admin principal) aussi ; un simple suiveur ne retire que les siens.
5. Compte qui ne suit pas le voyage : il n'ouvre pas la page. « Voir comme » : les commentaires se lisent, le champ n'envoie rien.
6. Texte à 200 % et TalkBack : même lecture que sous un événement.

**Après la fusion :** rien de plus que « Publier Firebase » de la 1re partie (les règles des commentaires y sont déjà).

## Le mot de l'étape, 4e partie : la carte au fil (récit 88, 22/11)

Chaque mot publié apparaît dans « Le fil » de l'Accueil, avec le mot en 3 lignes, l'étape et le voyage, le nombre de photos et de cœurs. Une touche ouvre la page de l'étape.

Interrupteurs : « Le fil » (`newsFeed`) et « Voyages » allumés.

1. Un participant publie un mot sur une étape d'un voyage que toute la famille suit. **Attendu :** sur le téléphone d'un autre membre, dans Le fil, une carte verte « Mot d'étape » signée de l'auteur : « Ajaccio · Nom du voyage », le texte (3 lignes au plus), « 📷 2 photos » et « ❤️ 3 » seulement s'il y en a.
2. Touche la carte. **Attendu :** la page du mot de cette étape s'ouvre.
3. Un voyage caché à quelqu'un (une surprise) : aucune carte de mot, même sur le téléphone de ceux qui le suivent.
4. Retire le mot ou supprime l'étape : la carte disparaît. Un mot de plus de 14 jours n'est plus dans Le fil (« Voir plus ancien » le rapporte).
5. Interrupteur « Voyages » éteint, ou « Le fil » éteint : aucune carte de mot.
6. Au plus 20 voyages sont lus pour Le fil ; un voyage de plus de 30 jours avant la période n'est pas lu.
7. Texte à 200 % et TalkBack : la carte se lit en entier (auteur, étape, texte, photos, cœurs).

**Après la fusion :** rien de plus que « Publier Firebase » du lot.

## Les chiffres du voyage (récit 89, 22/11)

Dans la page d'un voyage, sous les étapes (avant les photos), une tuile « Le voyage en chiffres » : Étapes, Jours, Lieux, Photos et Distance à vol d'oiseau, tous calculés seuls. Pas de classement, pas de comparaison, pas de « record ».

Aucun « Publier Firebase » : rien ne change côté serveur.

1. Un voyage de 5 étapes dont toutes ont un point sur la carte, 6 jours, 38 photos. **Attendu :** une grille de 2 colonnes (Étapes 5, Jours 6, Lieux 4, Photos 38) puis une case large « 412 km » (le total des trajets entre les étapes dans l'ordre). Sans étape sans position, aucune ligne sous la distance.
2. Une étape sans position (« Chez Mamie ») : **Attendu :** la distance ne la compte pas et la tuile dit « 4 étapes sur 5 : une étape sans position n'est pas comptée. »
3. Un voyage à peine commencé (1 étape) : **Attendu :** seulement « Étape 1 » et « Jour 1 » puis la phrase « La distance apparaît dès deux étapes placées sur la carte. Les photos et les lieux se comptent au fil du voyage. » Aucun chiffre à 0 ; « Lieux » ne s'affiche qu'à partir de 2 lieux différents ; « Photos » qu'à partir d'une photo.
4. Voyage sans étape : pas de tuile.
5. Ajoute une photo à l'album : « Photos » monte. Ajoute une étape : « Étapes » monte.
6. Texte à 130 % et plus : la grille passe sur 1 colonne. TalkBack lit chaque case d'un trait (« Étapes 5 »).
7. Un voyage surprise : la tuile n'apparaît que pour ceux qui voient le voyage.

## Le voyage jour par jour (récit 90, 22/11), 1re partie : la story d'un jour

Dans la page d'un voyage, sous les étapes, une tuile « Jour par jour » avec la rangée des jours (J1 · 11 avr…). Un point pêche sous un jour qui a un mot ; le jour sans mot est grisé et ne se touche pas ; le jour du jour (ou le dernier jour avec un mot) est en noir. « 3 jours à revoir » à droite. La tuile n'existe que si un jour a un mot. Touche un jour : une story plein écran, noire comme le diaporama du mois. Rien n'avance seul.

Aucun « Publier Firebase » : rien ne change côté serveur. Les voyages cachés (surprise) ne montrent rien à ceux qui ne les voient pas, comme le reste du voyage.

Cette partie : la story, ses écrans et leur navigation, le cœur, l'écran de fin. La carte du voyage du fil d'actualité qui ouvre le jour viendra après.

1. Ouvre un jour avec un mot et 2 photos. **Attendu :** en haut 3 segments (2 photos et le trajet), « Fermer » à gauche, « Jour 2 » et « lundi 12 avril » à droite ; la photo remplit le cadre ; en bas, sur un fond sombre, l'avatar de l'auteur, son prénom, l'étape, le mot en blanc (4 lignes au plus ; une touche sur le mot l'affiche en entier), un bouton cœur avec le nombre et un bouton « Commentaires ».
2. Touche le tiers droit de l'écran, la flèche ronde de droite, ou balaie vers la gauche : l'écran suivant. Le tiers gauche, la flèche de gauche ou un balayage vers la droite : le précédent. Il n'y a pas de flèche gauche sur le premier écran. **Attendu :** rien ne défile tout seul, même au bout d'une minute.
3. Touche le cœur : il se remplit, le nombre monte ; de nouveau, il se retire. « Commentaires » ouvre la page de l'étape, où l'on répond ; en revenant, on retrouve la story au même endroit.
4. Un jour dont le mot n'a pas de photo : le mot (grand, en gras) sur une carte blanche sur fond ciel, « Pas de photo ce jour-là », segments et « Fermer » en encre sombre.
5. Dernier écran du jour : le trajet du jour (les étapes du jour placées, reliées), « Le trajet du jour », « Bordeaux → La Samoure · 118 km à vol d'oiseau » ; si une étape du jour n'a pas de position : « … · Trajet non placé ». Un bouton blanc « Jour 3 » passe au jour suivant qui a un mot, « Revoir ce jour » revient au premier écran. Le dernier jour n'a que « Revoir ce jour » et « Fermer ».
6. Une photo retirée de l'album tombe de la story. Un mot retiré pendant la lecture : la story reste sur un écran qui existe.
7. Texte à 130 % et plus et TalkBack : « Suivant » et « Précédent » sont annoncés (les zones invisibles ne le sont pas), chaque jour de la rangée se lit « Jour 2, 12 avril, à revoir » ou « rien à revoir ».


## Livre du voyage : les mots d'étape et les chiffres en pages (récit 91)

Rien à publier pour ces essais : aucune nouvelle donnée ni règle. Il faut un voyage avec au moins deux étapes, un mot sur deux d'entre elles (avec une photo pour l'un) et des photos dans l'album.

1. Ouvre le voyage, **Voir les photos**, **Faire le livre photo**. Sous le format, une liste « Les mots et les chiffres du voyage » montre un interrupteur par mot (lieu, auteur, jour) et « La page des chiffres ». Tout est allumé au départ.
2. Éteins un mot : le nombre de pages du compteur baisse de 1. Éteins la page des chiffres : de 1 aussi.
3. Fais le livre. Dans le PDF : la couverture, une page par mot (jour et lieu en titre, photos en haut, mot en dessous signé de son auteur), les photos libres, la liste des étapes, puis la page des chiffres.
4. Une photo mise sur un mot n'est pas répétée sur les pages de photos.
5. Un voyage sans aucun mot ni chiffre : le livre est celui d'avant, rien ne change.
6. Un voyage avec des mots mais sans photo dans l'album : on peut quand même faire le livre.

## APK allégée par R8 (audit du 22/11)

L'APK de publication passe par R8 et le tri des ressources. L'admin a choisi (22/11) de la publier
directement : la famille essaie avec lui. Tout doit marcher comme avant ; un écran qui plante ou
une image qui manque vient sans doute de R8 (le plantage arrive dans Administration > Plantages).
Pour revenir en arrière : remettre isMinifyEnabled et isShrinkResources à false et republier.

1. Connexion avec Google, puis déconnexion et reconnexion.
2. Accueil, Planning (semaine, mois), page d'un événement avec ses tuiles, « Tu viens ? ».
3. Créer un événement, un sondage et voter, un coup de main, une bonne nouvelle.
4. Cadeaux : une fiche, une envie, « Je le prends ».
5. Photos : en ajouter une (appareil et galerie), l'ouvrir en grand, un album, le film d'un album.
6. Voyage : la carte, un mot d'étape avec photo, le livre du voyage en PDF.
7. Notifications : en recevoir une (commentaire d'un autre membre), la toucher ouvre le bon écran.
8. Apparence : changer l'icône de l'appli (l'icône change sur l'écran d'accueil du téléphone).
9. Partager une envie vers une messagerie, puis l'ouvrir depuis le lien reçu.
10. Administration : Consommation, Modules, « Voir comme ».
11. Mode avion : l'appli s'ouvre et montre ce qu'elle a déjà.
12. Mettre à jour : le bouton « Mettre à jour » télécharge et installe.

Taille : voir le résumé de la CI (« Taille des APK ») ; avant R8 : 31 Mo.


## La carte du voyage : « Le trajet » en liste (récit 94, temps 1)

Rien à publier : aucune règle ni function. (Le module « Globe animé du voyage » a disparu depuis : tout est actif.)

1. Ouvre la carte d'un voyage avec plusieurs étapes. Sous la carte, une tuile « Le trajet » : une ligne par étape (numéro, lieu, jour, « 1 mot », « 3 photos » quand il y en a). Un appui ouvre l'étape.
2. Une étape sans position (« chez Mamie ») est aussi dans la liste.
3. Active TalkBack : la liste passe au-dessus de la carte et chaque ligne est lue d'un bloc, « Étape 4 sur 5, La Samoure, 14 avril, 1 mot, 3 photos, bouton ».
4. Même chose en coupant les animations d'Android (Options pour les développeurs, échelle de durée d'animation à « Animation désactivée »).
5. Un voyage vu par quelqu'un qui n'y participe pas : la liste montre ce qu'il peut déjà lire, rien de plus.

## Liens de lieu sur l'étape (récit 96, temps 1)

(Plus d'interrupteur depuis : actif pour tous.)
1. Ouvrir la carte d'un voyage, toucher une étape qui a un lieu.
2. Sur la fiche de l'étape, trois boutons : « Restaurants près de… », « Hôtels à… », « Voir… sur Tripadvisor ».
3. Chacun ouvre la recherche dans Google Maps ou Tripadvisor (navigateur ou appli installée).
4. Étape sans lieu : pas de boutons.

## Globe, temps 2 : le moteur du vol (récit 94)

Rien à voir ni à essayer sur le téléphone : seul le moteur du vol (aperçu, vol, pause, étape suivante) est ajouté, avec ses tests. L'écran arrive au temps 4.

## Créer un voyage par sa destination (récit 95, temps 1)

Rien à publier : aucune règle ni function. (Plus d'interrupteur depuis : actif pour tous.)
1. « + » sur la liste des voyages : « Où allez-vous ? » s'ouvre d'abord.
2.  Taper « La Samoure », toucher « Chercher » : jusqu'à 5 lieux. En toucher un, puis « Continuer ».
3. Le formulaire s'ouvre avec le nom du voyage déjà rempli (« La Samoure »), modifiable. Départ et Retour restent obligatoires.
4. « Créer le voyage » : le voyage s'ouvre, puis le formulaire d'étape arrive avec le lieu déjà rempli. Le retour (flèche) laisse la première étape pour plus tard.
5. « Je tape un nom » : on passe directement au formulaire d'avant, sans lieu ni première étape.
6. Sans réseau ou lieu inconnu : « Aucun lieu trouvé », « Je tape un nom » reste possible.
7. Modifier un voyage existant : pas de « Où allez-vous ? », le formulaire s'ouvre directement.

## Compte à rebours du voyage (récit 95, temps 2, première partie)

Rien à publier : aucune règle ni function. Pas d'interrupteur : actif pour tous (décision de l'admin, 22/11).
1. Ouvrir un voyage qui commence dans plus de 2 jours : en haut de la carte « Résumé », « 4 nuits avant le départ ».
2. La veille : « Demain, c'est le départ ». Le jour du départ : « C'est le jour J ».
3. Pendant le voyage : « Jour 2 sur 6 ». Après le retour : rien.
Pas encore : la pastille sur la liste et la carte de l'Accueil (parties suivantes).

## « À savoir sur… » dans la page d'étape (récit 96, temps 2)

Rien à publier : aucune règle ni function, rien n'est enregistré. Pas d'interrupteur : actif pour tous (décision de l'admin, 22/11).
1. Ouvrir une étape d'un voyage dont le lieu est connu de Wikivoyage (« La Samoure », « Toulouse »), page « Le mot de l'étape ».
2. Dans la tuile « Découvrir La Samoure », ouvrir la ligne « À savoir sur La Samoure » : 3 lignes environ, « Lire la suite » (ouvre le navigateur) et « Source : Wikivoyage · CC BY-SA ».
3. Rien n'est cherché avant d'ouvrir la ligne ; pendant la recherche, « On cherche… », jamais d'indicateur qui tourne.
4. Lieu inconnu, sans réseau ou page qui nomme plusieurs lieux : « Rien trouvé sur … », avec quoi faire si le réseau est coupé.
## Voyage : plus d'interrupteurs, tout est actif (décision de l'admin, 22/11)

Rien à publier : aucune règle ni function. Les modules « Carte du voyage avec les rues », « Idées autour d'une étape », « Globe animé du voyage » et « Créer un voyage par sa destination » ont disparu de Administration > Modules : tout est actif pour tous.
1. « + » sur la liste des voyages : « Où allez-vous ? » s'ouvre d'abord (« Je tape un nom » reste possible).
2. Carte d'un voyage : le fond de rues quand l'APK a la clé Mapbox, sinon la carte dessinée (aussi sans réseau).
3. Fiche d'une étape sur la carte : « Restaurants près de… », « Hôtels à… », « Voir… sur Tripadvisor ».
4. Administration > Modules : plus de ligne pour ces quatre modules.

## Voyage : la valise sur son propre écran (récit 98, 1/2)

Rien à publier : aucune règle ni function. Pas d'interrupteur.
1. Ouvrir un voyage auquel on participe : la page n'a plus le bloc « À emporter ». Sous les boutons du jour, un rond « Valise » avec un point rouge (nombre de choses à faire : mes objets restants + les lignes sans responsable) ; une coche verte quand tout est prêt.
2. Toucher le rond : écran « Valise », puces « Pour tout le monde », « Ma valise » et une par enfant qui part. Une seule liste à la fois ; s'il reste des lignes sans responsable, « Pour tout le monde » s'ouvre d'abord.
3. Cocher, ajouter, retirer, « Je m'en charge », « Garder comme ma liste » : comme avant.
4. Liste des voyages, « À prévoir » : ouvre directement l'écran Valise ; retour vers le voyage.
5. Quelqu'un qui suit le voyage : pas de rond « Valise ».
6. TalkBack sur le rond : « Valise, 6 choses à faire ».
## « Autour de l'étape » dans la page d'étape (récit 96, temps 3)

Rien à publier : aucune règle ni function, rien n'est enregistré, aucune autorisation de position. Pas d'interrupteur.
1. Ouvrir une étape qui a un point sur la carte (lieu trouvé), page « Le mot de l'étape ».
2. Dans « Découvrir … », ouvrir « Autour de l'étape » : « À manger » par défaut, « À voir » à côté. Jusqu'à 5 lieux à moins de 5 km, du plus proche au plus loin, avec genre et distance (« Restaurant · 350 m »).
3. Toucher un lieu : il s'ouvre dans l'appli de cartes du téléphone. TalkBack lit « Le Cabanon, Restaurant, à 350 m, ouvre la carte ».
4. Sous la liste : « Données : © les contributeurs d'OpenStreetMap ».
5. Sans réseau : « Pas de réseau : les lieux proches reviendront… ». Rien de proche : « Aucun site trouvé à moins de 5 km de cette étape ».
6. Étape sans point sur la carte (« chez Mamie ») : la ligne n'apparaît pas.

## Voyage : trois menus puis deux ronds (récit 98, 2/2)

Rien à publier : aucune règle ni function. Pas d'interrupteur.
1. Page d'un voyage, carte du jour : trois boutons avec texte dans cet ordre, « Carnet », « La carte » (une fois une étape posée), « Photos ». À 130 % ils s'empilent.
2. Dessous, pour ceux qui partent : deux ronds de 48 dp centrés, « Comptes » (seulement un adulte qui part, comme avant) puis « Valise » avec son point de compteur, le mot sous chaque rond.
3. « Comptes » ouvre les comptes du voyage, « Valise » l'écran Valise. TalkBack : « Comptes du voyage », « Valise, 6 choses à faire ».
4. Quelqu'un qui suit : les trois boutons seulement, aucune rangée de ronds.

## Voyage : « Chercher plus loin » passe dans « Sur place » (récit 96, DESIGN-69)

Rien à publier : aucune règle ni function.
1. Carte du voyage, fiche d'une étape : les liens « Restaurants près de… », « Hôtels à… » et « Voir… sur Tripadvisor » n'y sont plus ; il reste « Ouvrir l'étape ».
2. Page d'une étape (« Le mot de l'étape »), dans « Découvrir … », sous « À savoir sur… » et « Autour de l'étape » : la ligne « Chercher plus loin » s'ouvre sur trois liens et la phrase « Ces liens ouvrent une autre appli… ». Toujours là, même sans réseau ou si l'étape n'a pas de position.
3. Une ligne ouvre Google Maps ou Tripadvisor avec le nom du lieu.

## Voyage : « Autour de l'étape » plus robuste et liens plus lisibles (retour d'essai du 22/11)

Rien à publier : aucune règle ni function.
1. Page d'une étape en Wi-Fi : « Autour de l'étape » charge les lieux (le service essaie un second serveur s'il est occupé).
2. Si les deux serveurs échouent alors que le téléphone est connecté : « Le service des lieux proches ne répond pas pour le moment » et un bouton « Réessayer » de 56 dp. Le message « Pas de réseau » ne vient que sans réseau (mode avion).
3. « Chercher plus loin » : trois zones grises arrondies de 56 dp, texte à gauche en couleur d'encre, petite icône « ouvrir ailleurs » ; plus de liens rouges centrés.
## Voyage : le globe Mapbox et « Lancer le voyage » (récit 94, temps 3 et 4)

Rien à publier côté Firebase. Seule l'« APK de publication » a la clé Mapbox : dans les APK d'essai de la CI, le bouton n'apparaît pas et la carte dessinée reste.
1. Carte d'un voyage (au moins 2 étapes placées), avec l'APK de publication : un bouton noir « Lancer le voyage » au-dessus de la carte. Il n'apparaît pas avec TalkBack ni « supprimer les animations ».
2. Toucher le bouton : le globe (la Terre est ronde de loin), une carte blanche en bas : phrase d'aide, « Lancer le voyage », « Voir directement la carte ». Rien ne démarre seul.
3. « Lancer le voyage » : la caméra descend vers l'étape 1, s'y arrête 3 s, vole vers l'étape 2, etc. Le trait se trace en foncé derrière, clair devant. La carte du bas dit « Étape 2 sur 5 », le lieu et la date.
4. Pause, Précédent, Suivant, « Voir la carte » : boutons de 56 dp, toujours visibles. Pause arrête le compte des 3 s ; Reprendre le relance.
5. Fin : « Voilà tout le trajet. », « Rejouer le survol » et « Voir la carte » (retour à la carte à plat).
6. Sans réseau ou si Mapbox ne démarre pas dans les 10 s : retour tout seul à la carte à plat, sans message.
## Voyage : globe en vue satellite et repli silencieux (récit 94 temps 5, récit 99 étape 1)

Rien à publier côté Firebase. Seule l'« APK de publication » a la clé Mapbox.
1. « Lancer le voyage » : la Terre est maintenant en vue satellite, ronde, dans un ciel étoilé ; le trait est jaune devant, blanc derrière.
2. Si le globe n'a pas démarré (avion, Mapbox en panne), l'appli revient à la carte à plat sans message, et le bouton « Lancer le voyage » reste caché 6 heures sur ce téléphone. Un globe qui démarre efface ce repli.
## Voyages : le globe en fond de la liste (récit 99, étape 2)

Rien à publier côté Firebase. Seule l'« APK de publication » a la clé Mapbox ; les APK d'essai gardent le paysage dessiné.
1. Liste Voyages, voyages avec lieu : fond de nuit, globe satellite qui tourne lentement (1 tour en 90 s), un point par voyage (le prochain en noir, les autres en jaune ; Souvenirs : points blancs bordés d'orange). Dessous, une feuille blanche arrondie avec la carte « Prochain voyage » et la suite. Un voyage sans lieu n'a pas de point.
2. Bouton « Arrêter » (56 dp) sur le globe : arrête la rotation ; « Reprendre » la relance.
3. Le globe s'arrête quand on quitte l'écran ou éteint le téléphone ; il reste fixe en économie d'énergie et avec « supprimer les animations ».
4. Sans réseau, Mapbox en panne ou globe pas dessiné en 6 s (écran noir) : retour au paysage dessiné, et pas de globe pendant 6 h sur ce téléphone. Avec TalkBack : toujours le paysage.
5. Pas encore là : vol vers le voyage au toucher d'un point, feuille tirable.
## Voyages : vol du globe vers le voyage (récit 99, étape 3)

Rien à publier côté Firebase. Avec l'« APK de publication ».
1. Liste Voyages avec le globe : toucher un voyage qui a un lieu (carte « Prochain voyage », ligne ou souvenir) : la rotation s'arrête, la caméra vole 2 s vers le lieu (le globe s'incline et se rapproche), puis le voyage s'ouvre.
2. Toucher encore pendant le vol : le voyage s'ouvre tout de suite.
3. Voyage sans lieu, « supprimer les animations », ou repli sur le paysage : le voyage s'ouvre sans vol.
## Voyage : l'accueil d'un voyage sur la carte satellite et une feuille à deux hauteurs (récit 100, étape 1)

Rien à publier côté Firebase. « APK de publication » (clé Mapbox) ; les APK d'essai gardent l'écran actuel.
1. Ouvrir un voyage dont au moins une étape a un lieu : la carte satellite en fond, les étapes en points reliés par un trait blanc pointillé (la prochaine étape en jaune, plus grosse), cadrées au-dessus de la feuille. Dessous, une feuille arrondie à 40 % avec une poignée, le jour, la carte du jour (Carnet, Carte, Photos, Comptes, Valise) et le carnet.
2. Toucher ou tirer la poignée : la feuille monte à 85 % (tout le carnet, Jour par jour, chiffres, album) ; la retoucher la redescend.
3. Si l'image n'est pas dessinée en 6 s, avec TalkBack, ou sans étape placée : l'écran d'avant (chemin illustré), et pas de carte pendant 6 h sur ce téléphone si elle a échoué.
4. Pas encore là : repères ronds avec la photo de l'étape, animation d'arrivée depuis la liste, recadrage sur la prochaine étape à la hauteur haute.
## Voyages : globe sur « Standard satellite » et repli si l'image ne vient pas (retour d'essai du 23/11)

Rien à publier côté Firebase. « APK de publication ».
1. Liste Voyages : le globe doit montrer la Terre en vue satellite (et plus un fond noir avec un seul point). Même chose pour « Lancer le voyage ».
2. Si l'image de la Terre n'est pas dessinée en 6 s (réseau lent), retour au paysage dessiné, pas d'écran noir.
## Voyage : repères numérotés et recadrage sur la prochaine étape (récit 100, étape 2)

Rien à publier côté Firebase. « APK de publication ».
1. Accueil d'un voyage en carte satellite : chaque étape est un rond noir numéroté (1, 2, 3…) avec son lieu dessous ; la prochaine étape est plus grosse, jaune, son lieu en surbrillance jaune.
2. Monter la feuille à 85 % : la carte se rapproche de la prochaine étape (0,6 s) ; la redescendre recadre toutes les étapes au-dessus de la feuille.
3. Pas encore là : la photo de l'étape dans le rond, l'animation d'arrivée depuis la liste, le regroupement des repères trop proches.
## Voyage : carte fidèle au prototype, sans Carnet ni Jour par jour (récit 101, règles 3, 4, 5, 6, 7, 8, 9, 23 et section 9)

Rien à publier côté Firebase. « APK de publication ».
1. Ouvrir un voyage avec des étapes placées : la carte part de l'Europe puis se recentre et zoome sur le voyage (environ 4 s). Toucher l'écran pendant l'animation l'arrête.
2. Aucun bouton + / − ni de géolocalisation, ni boussole. Un seul petit bouton en bas à droite de la carte, au-dessus de la feuille : « Réglages de la carte » avec Satellite / Rues et 2D / 3D. Les repères restent après un changement de style.
3. Repères : le départ sans numéro, puis 1, 2, 3… ; une coche verte pour une étape « Bien arrivé » ; la prochaine étape plus grosse en jaune avec son nom. Deux étapes proches se regroupent en un rond avec leur nombre ; toucher ce rond zoome dessus.
4. Toucher un repère : la carte zoome sur l'étape et écrit son nom. Retour : la carte revient sur tout le voyage.
5. Feuille : glisser vers le haut deux fois, elle prend tout l'écran avec une flèche en haut à gauche ; la flèche ou un glissé vers le bas la redescend. Retour la redescend aussi.
6. Plus de bouton « Carnet » ni de tuile « Jour par jour » ; le titre de la liste du jour devient « Programme, jour N ».
## Voyage : vraies photos du lieu, plus de choix du paysage (récit 102, partie 1 : règles 10, 12, 13, 14)

Rien à publier côté Firebase. « APK de publication » (le réseau est nécessaire pour les photos).
1. Nouveau voyage : choisir « Toulouse » puis Continuer. En haut du formulaire, une vraie photo de Toulouse, avec « Photo : auteur, licence, Wikimedia Commons » dans le coin. Plus de tuile « Le paysage ».
2. Un lieu sans photo sur Wikipédia : la vue satellite du lieu ; sans réseau : le paysage dessiné, jamais un trou.
3. Sous les dates : « 5 nuitées » (ou « Aller-retour dans la journée »). Sous le nom : « Il deviendra le nom du voyage… Tu pourras le changer plus tard. »
4. Modifier un voyage existant : la photo du lieu de sa première étape.
5. Ouvrir un voyage pas encore commencé : en haut de la feuille, les images des lieux défilent toutes les 4 s (jusqu'à 5), avec « Voyage programmé », le nom, le mois, les jours et les kilomètres ; le bouton pause les arrête. Animations du téléphone coupées : pas de défilement.
## Voyage : « Le trajet », les destinations et leurs nuits − / + (récit 102, partie 2 : règles 7, 15, 16, 18, 23)

Rien à publier côté Firebase (les règles des étapes ne changent pas). « APK de publication ».
1. Ouvrir un voyage avec deux étapes « Destination » (l'ancien type « Hébergement ») : la feuille montre « Le trajet », de « Le voyage commence » à « Le voyage se termine », avec « 7/7 nuits planifiées ». Les destinations sont numérotées 1, 2… avec leurs dates et « N nuitées », et les transports se placent entre elles avec « ≈ N km à vol d'oiseau ».
2. Sur la carte, les ronds portent les mêmes numéros que les destinations du trajet. Un transport n'a pas de numéro, une étape arrivée a une coche.
3. « + » sur la première destination : elle gagne une nuit et la suivante se décale d'un jour. « Annuler » s'affiche 5 s et remet tout comme avant. Contre la date de retour, « + » est grisé avec une phrase. « − » s'arrête à une nuit.
4. Pour qui suit le voyage sans partir : pas de − ni de +, seulement les nuits.
5. Plus de bande des jours ni de « Programme, jour N » : « Prochaine étape » garde « Bien arrivé » à portée de main.


## Voyage : page d'un hébergement, d'un restaurant ou d'un spot (récit 103, partie « lieux » 1 : règles 19, 21, 24, 26)

« Publier Firebase » (nouvelles règles et une fonction), puis « APK de publication ». La page s'ouvre depuis le panneau d'une destination quand le fil voyage l'aura branché ; avant, rien ne change à l'écran.
1. Panneau d'une destination, « Ajouter » sous Restaurants : la page « Ton restaurant » avec Nom, Heure d'arrivée au restaurant, Notes (plusieurs lignes, compteur sur 600), Coût dans la monnaie du voyage, « Voir sur Tripadvisor ». Le bouton du bas dit « Ajouter au voyage ».
2. Enregistrer sans nom : « Écris le nom du lieu. ». Coût « beaucoup » : « Écris un montant, par exemple 80 ou 12,50. ».
3. Rouvrir le restaurant depuis le panneau : « Modifier ton restaurant », l'heure et la note sont là ; changer l'heure puis Retour : « Quitter sans enregistrer ? ».
4. En bas de la page : « Supprimer ce restaurant », avec confirmation. Il disparaît du panneau.
5. Un membre qui suit le voyage sans partir : la page se lit, sans champ ni bouton.
6. Supprimer la destination : ses hébergements, restaurants et spots disparaissent aussi.

## Voyage : recherches dédiées à chaque type de lieu (récit 103, partie « lieux » 2 : règle 20)

Seulement « APK de publication » (ni règle ni serveur changés). Il faut une destination placée sur la carte, dans un voyage où l'on part.
1. Panneau d'une destination, « + Restaurant » : « Trouver un restaurant » s'ouvre, avec les restaurants nommés à moins de 10 km, les plus proches d'abord (type, distance, adresse quand OpenStreetMap la connaît). Même chose pour « + Hébergement » (hôtels, gîtes, campings…) et « + Spot » (musées, plages, points de vue…).
2. Taper « pizza » : la liste se met à jour un court instant après la dernière lettre. La ligne « Ajouter « pizza » » est en haut.
3. Toucher un restaurant de la liste : la page « Ton restaurant » s'ouvre avec son nom et son adresse ; ajouter une heure et enregistrer : il apparaît dans le panneau de la destination.
4. Toucher « Ajouter « Chez Paulo » » : la page s'ouvre avec ce nom, sans adresse.
5. Rouvrir un restaurant enregistré : « Choisir un autre restaurant » rouvre la recherche ; en choisir un autre : le nom et l'adresse changent, l'heure, les notes et le coût restent. Retour depuis la recherche : on revient sur la page, sans rien changer.
6. Retour depuis la recherche avant d'avoir choisi : on revient au voyage.
7. Mode avion : « OpenStreetMap ne répond pas… » avec « Réessayer » ; « Ajouter « … » » marche toujours.
8. Une destination sans point sur la carte : seul « Ajouter « … » » est proposé, avec une phrase qui l'explique.

## Voyages : le globe de la liste, ses points et la photo du prochain voyage (récit 102, partie 3 : règles 1, 2, 3, 10, 12)

Rien à publier côté Firebase. « APK de publication ».
1. Liste Voyages, onglet « À venir » : un point par voyage qui a un lieu, le prochain en noir, les suivants en jaune.
2. Deux voyages au même endroit : un seul point avec « 2 » dedans.
3. Appuyer sur un point : le globe s'arrête, vole vers le lieu en 2 s, puis le voyage s'ouvre. Un deuxième appui pendant le vol l'ouvre tout de suite. Avec deux voyages au même point, c'est le premier de la liste qui s'ouvre.
4. Passer sur « Souvenirs » puis revenir : les points changent avec l'onglet (blancs à contour orange pour les souvenirs), sans recharger le globe.
5. La carte « Prochain voyage » montre la photo du lieu avec son crédit ; sans photo, la vue satellite ; sans réseau, le paysage dessiné.

## Voyage : le programme sous chaque destination du trajet (récit 103, panneaux 1 : règles 18, 19, 20)

Rien à publier côté Firebase (les lieux et leurs règles sont arrivés avec #524). « APK de publication ».
1. Ouvrir un voyage dont on fait partie, section « Le trajet » : sous chaque destination, trois boutons « + Hébergement », « + Restaurant » et « + Spot ».
2. « + Restaurant » ouvre la page « Ton restaurant » de cette destination. Après l'enregistrement, le restaurant apparaît sous la destination, en plus petit, avec son heure.
3. L'ordre sous une destination : d'abord l'hébergement, puis les restaurants et les spots, chacun par heure.
4. Un appui sur un lieu ouvre sa page (modifier l'heure ou la note, le supprimer).
5. Pour qui suit le voyage sans partir : les lieux sont visibles, sans les boutons « + ».

## Voyage : plus de bouton « La carte » sous la carte satellite, et retouches du trajet (récit 103 : règle 23)

Rien à publier côté Firebase. « APK de publication ».
1. Ouvrir un voyage avec la carte satellite : la carte du jour n'a plus le bouton rond « La carte », puisque la carte est déjà ouverte au-dessus.
2. Avec TalkBack, ou sans carte satellite : le bouton « La carte » est toujours là et ouvre l'ancienne carte.
3. Dans « Le trajet », un restaurant avec une heure s'écrit « Restaurant · 12 h 30 », comme les autres heures de l'appli.
4. Avec un texte très grand ou un petit écran : « + Hébergement », « + Restaurant » et « + Spot » passent à la ligne sans être coupés.

## Voyage : la carte reste ouverte au-dessus de la modification d'une étape (récit 103 : règles 4, 6, 8, 9, 23)

Rien à publier côté Firebase. « APK de publication ».
1. Dans un voyage, toucher une étape pour la modifier : la carte satellite du voyage est en haut et l'étape y est choisie, avec son nom. Le formulaire est dans la feuille du bas.
2. Sur la carte, on peut déplacer et pincer pour zoomer.
3. Tirer la poignée vers le haut : la feuille monte à 85 %, puis prend tout l'écran avec une flèche en haut à gauche. Retour, la flèche ou un glissement vers le bas la redescendent.
4. Changer un champ puis Retour : « Quitter sans enregistrer ? » s'affiche toujours.
5. Avec TalkBack, ou sans carte : le formulaire seul, comme avant.

## Voyage : la carte reste ouverte au-dessus de la modification du voyage (récit 103 : règles 4, 6, 9)

Rien à publier côté Firebase. « APK de publication ».
1. Ouvrir un voyage qui a des étapes placées, puis « Modifier » : la carte satellite du voyage est en haut, et le formulaire (nom, dates, qui part) est dans la feuille du bas.
2. La carte se déplace et se zoome. La feuille se tire vers le haut et redescend avec Retour ou la flèche.
3. Créer un nouveau voyage : il n'y a pas encore d'étape, donc le formulaire s'affiche seul, comme avant.

## Voyage : la carte au-dessus d'une étape sans clignotement, et le clavier (récit 103 : règles 4, 8)

Rien à publier côté Firebase. « APK de publication ».
1. Ouvrir la modification d'une étape : le formulaire ne saute pas quand la carte arrive. Il reste en place, et la carte apparaît au-dessus.
2. Toucher le champ du lieu ou du commentaire : le clavier s'ouvre, la feuille prend tout l'écran et le champ reste visible au-dessus du clavier.
3. Fermer le clavier puis appuyer sur la flèche : la feuille redescend et la carte réapparaît.
4. Modifier un voyage avec des étapes placées : sous la carte, la feuille commence directement par le nom et les dates. L'image du lieu n'est plus répétée, puisque la carte la montre déjà.

## Voyage : les photos rangées sous chaque destination (récit 104, partie 1 : règle 31)

Rien à publier côté Firebase. « APK de publication ».
1. Ouvrir un voyage qui a des photos et des destinations datées : sous chaque destination, une bande de petites photos montre celles prises pendant ses jours (au plus 4, puis « + N »).
2. Toucher une petite photo : elle s'ouvre en grand dans les photos du voyage.
3. Une photo prise un jour de changement de destination va sous celle qui commence ce jour-là.
4. Les photos prises hors des jours des destinations restent visibles : un bouton « N photos sans étape » ouvre les photos du voyage.
5. Rien n'est réécrit : les photos gardent leur fiche, et personne ne voit plus de photos qu'avant.

## Voyage : ajouter des photos depuis une destination (récit 104, partie 2 : règle 31)

**Publier Firebase : oui** (règles Firestore : champ stepId des photos d'un voyage). « APK de publication » ensuite.
1. Ouvrir un voyage dont on fait partie : sous chaque destination, un carré « Ajouter des photos » (icône photo) suit les vignettes.
2. Le toucher, choisir deux photos : elles s'envoient et apparaissent sous cette destination, même si elles ont été prises un autre jour.
3. Avec plus de 4 photos, toucher « + N » : l'album s'ouvre sur la 5e photo.
4. Avec TalkBack : chaque vignette dit « Photo de <prénom> », « + N » dit le nombre de photos de la destination, le carré dit « Ajouter des photos à <destination> ».
5. Supprimer la destination : ses photos restent et reviennent sous la destination de leur jour, ou dans « photos sans étape ».
6. Un membre qui suit le voyage sans y participer ne voit pas le carré d'ajout ; un membre qui ne suit pas le voyage ne voit toujours aucune photo.

## Voyage : l'étape d'une photo est un identifiant simple (suite du récit 104, partie 2)

**Publier Firebase : oui** (firestore.rules). Rien ne change à l'écran : ajouter des photos depuis une destination marche comme avant.


## Voyage : les photos annoncées en une seule notification (récit 104, partie 4 : règle 34)

**Publier Firebase : oui** (une nouvelle fonction, `onTripPhotoCreated`, et firestore.rules), avant l'APK.
1. Avec deux téléphones : sur le premier, ajouter 3 photos à un voyage que le second suit. Aucune notification n'arrive tout de suite.
2. Entre 10 et 25 min après la dernière photo, le second reçoit une seule notification « <voyage> : 3 nouvelles photos », « Par <prénom>. ». La toucher ouvre le voyage.
3. L'auteur, quand il est seul, ne reçoit rien. Un membre qui ne suit pas le voyage ne reçoit rien non plus.
4. En ajoutant une photo toutes les 5 min, la notification part quand même au plus tard 45 à 60 min après la première.

## Voyage : l'ajout rapide pendant le voyage (récit 104, partie 3a : règle 35)

Rien à publier côté Firebase. « APK de publication ».
1. Pendant un voyage dont on fait partie (aujourd'hui entre le départ et le retour), un bouton rond avec un appareil photo apparaît au-dessus de « Ajouter une étape ».
2. Le toucher : une feuille s'ouvre, avec le titre « Ajouter à <destination du jour> » et les choix « Photo » et « Mot court ».
3. Choisir « Photo » puis une photo : elle apparaît sous la destination du jour. Aucune notification ne part tout de suite : les suiveurs en reçoivent une seule, 10 à 25 min plus tard, pour toutes les photos (#538).
4. Choisir « Mot court » : la page « Le mot de l'étape » de la destination du jour s'ouvre.
5. Avant le départ, après le retour, ou pour quelqu'un qui suit le voyage sans y participer : pas de bouton rond.

## Voyage : la note vocale de l'ajout rapide (récit 104, partie 3b : règle 35)

**Publier Firebase : oui** (firestore.rules, storage.rules et deux fonctions), avant l'APK.
1. Pendant un voyage dont on fait partie, toucher le bouton rond, puis « Note vocale ». La première fois, Android demande le micro : accepter.
2. Toucher « Enregistrer » et parler, puis « Arrêter » : « Note de 0:12 prête à envoyer ». « Recommencer » efface et reprend. Toucher « Envoyer ».
3. Sous la destination du jour apparaît « Note vocale de <prénom>, 0:12 » avec un bouton ▶ de 56 dp. Le toucher fait entendre la note, et le toucher encore l'arrête.
4. Au bout de 2 min, l'enregistrement s'arrête tout seul.
5. L'auteur, ou le créateur du voyage, voit une corbeille. Elle demande confirmation, puis supprime la note.
6. Un membre qui suit le voyage sans y participer l'écoute, mais n'a ni le choix « Note vocale » ni la corbeille.
7. Supprimer la destination : ses notes vocales partent avec elle.
8. Avec TalkBack : le bouton dit « Écouter » ou « Arrêter l'écoute », et le compteur d'enregistrement est lu.

## Voyage : couleurs de « Le programme » rangées dans une palette (retour C1 de #527)

**Publier Firebase : non.** Rien ne doit changer à l'écran.
1. Ouvrir un voyage planifié : la carte blanche « Le programme » garde son encre foncée, ses ronds bleu foncé et ses « + » bleu foncé, en thème clair comme en thème sombre.
2. Changer un nombre de nuits puis attendre le bandeau : « Annuler » reste jaune sur bleu foncé.
3. Sur la photo du haut, l'étiquette « Voyage programmé » reste jaune avec une encre foncée.

## Voyage : Retour remet la carte où elle était (règle 25)

**Publier Firebase : non.**
1. Ouvrir un voyage avec au moins deux destinations placées : la carte satellite fait son arrivée (vers le continent, puis sur le voyage).
2. Déplacer la carte du doigt et zoomer sur une destination, puis faire défiler la feuille jusqu'à « Le programme ».
3. Toucher une destination ou un lieu pour ouvrir sa page, puis Retour : la carte est exactement où on l'avait laissée, l'arrivée ne se rejoue pas, et la feuille est à la même hauteur et au même endroit de la liste.
4. Pareil après « Mot de l'étape », « Photos », « Valise », et après avoir tourné le téléphone.
5. Quitter le voyage (Retour jusqu'à la liste) puis le rouvrir : l'arrivée se joue de nouveau, cadrée sur tout le voyage.
6. Avec « Supprimer les animations » d'Android : pas d'arrivée, et Retour remet aussi la carte où elle était.

## Voyage : compte à rebours, nuits et jours (récit 109 : règles 15, 16 et 26)

**Publier Firebase : non.**
1. Ouvrir un voyage qui part dans 4 jours : sous la photo, une carte blanche dit « 4 nuits avant le départ ». La veille, elle dit « Demain, c'est le départ », le jour même « C'est le jour J », puis « Jour 2 sur 6 » pendant le voyage. Une fois le voyage fini, plus de carte.
2. Liste Voyages : la pastille d'un voyage à venir dit « Dans 4 nuits » (et non plus « Dans 4 jours »), puis « Demain » et « Aujourd'hui ».
3. Accueil, la veille du départ, pour quelqu'un qui part : la carte « Demain, départ pour <première destination> » avec « Valise » et « Voir le trajet ». « Valise » ouvre la valise du voyage, « Voir le trajet » ouvre le voyage. Le jour J : « C'est le jour J : départ pour … ». Le lendemain, la carte « En ce moment » reprend sa place. Sans destination placée, la carte dit le nom du voyage.
4. Même voyage, pour quelqu'un qui le suit sans partir : pas de carte la veille. Aucune notification ne part.
5. Nouveau voyage avec un départ passé (l'an dernier) : sous les dates, « Combien de jours ? » avec − et +. « + » avance la date de retour d'un jour, et « − » s'arrête à 1 jour. Avec un départ aujourd'hui ou plus tard, cette ligne n'apparaît pas.
6. Modifier une étape, champ « Une note » : l'aide dit « Plusieurs lignes possibles : … ». Le champ grandit jusqu'à 6 lignes, puis il défile au lieu de grandir encore.

## Voyage : réglages de carte enregistrés (récit 110, partie 1 : règle 5 et section 9)

**Publier Firebase : non.**
1. Ouvrir un voyage avec la carte satellite, toucher le bouton discret en bas à droite : « Satellite / Rues » et « 2D / 3D », puis « Annuler » et « Enregistrer ». Il n'y a ni Lire, ni Terrain, ni Hiver, ni profil altimétrique (décision 155).
2. Choisir « Rues » et « 3D » : la carte change tout de suite. Toucher « Annuler » : elle revient comme avant.
3. Choisir de nouveau « Rues » et « 3D », puis « Enregistrer ». Quitter le voyage, en ouvrir un autre : il s'ouvre en Rues 3D. Le choix reste aussi après avoir fermé l'appli.
4. Toucher en dehors de la fenêtre revient au même qu'« Annuler ».

## Voyage : la photo de l'étape dans son repère (récit 110, partie 2 : règle 7)

**Publier Firebase : non.**
1. Ouvrir un voyage avec la carte satellite, dont une destination a déjà des photos : son repère rond montre la première photo de la destination, avec un anneau blanc et le numéro de l'étape dans un petit rond foncé (✓ une fois « Bien arrivé »).
2. La prochaine étape a un rond plus grand, avec un anneau jaune.
3. Une destination sans photo garde le rond foncé numéroté.
4. Ajouter la première photo d'une destination : son repère prend la photo sans quitter l'écran.
5. Dézoomer : les repères proches se regroupent en un rond avec leur nombre, photos comprises, puis se séparent au zoom.
6. Toucher un repère avec photo : il est choisi comme un repère simple.
7. Sans réseau, ou si une photo ne se charge pas : le rond simple reste, la carte ne bascule pas sur le dessin.

## Voyage : « Où allez-vous ? » sur le globe (récit 110, partie 3 : règle 11)

**Publier Firebase : non.**
1. Voyages → « Nouveau voyage » : au-dessus de « Où allez-vous ? », le globe satellite tourne doucement.
2. Chercher « La Samoure » et choisir un lieu : le globe s'arrête, puis vole jusqu'au lieu, qui est marqué d'un point foncé. Choisir un autre lieu de la liste : le globe y vole à son tour.
3. « Continuer » mène à la suite de la création, comme avant, avec le nom du voyage déjà rempli.
4. Avec TalkBack, sans réseau, ou si le globe a échoué récemment : le formulaire reste seul, sans globe, et tout marche pareil.

## Voyage : repères avec photo, regroupement et chargement (retours C1 et C2 de #547)

**Publier Firebase : non.**
1. Ouvrir un voyage avec deux destinations proches qui ont des photos, puis dézoomer : les deux repères avec photo se fondent dans la même bulle numérotée, et aucune photo ne reste par-dessus la bulle. Zoomer : ils se séparent avec leur photo.
2. Ouvrir un voyage avec beaucoup de destinations qui ont des photos : les photos des repères arrivent presque ensemble, et non plus l'une après l'autre.

## Voyage : l'arrivée de « Modifier », comme la vidéo de référence (récit 111, partie 1 : règle 4)

**Publier Firebase : non.**
1. Ouvrir un voyage qui a des destinations placées, puis « Modifier » : la feuille du formulaire s'ouvre haute, puis descend ; la carte recule jusqu'à la Terre entière, puis replonge sur toutes les étapes, au-dessus de la feuille, en un seul mouvement d'environ 2,5 s.
2. Recommencer et toucher la carte pendant le mouvement : il s'arrête là, et la carte se déplace et se zoome au doigt.
3. Tirer la feuille vers le haut pendant l'arrivée : elle reste où on l'a mise.
4. Depuis la modification, tourner le téléphone ou ouvrir le clavier puis le fermer : l'arrivée ne se rejoue pas.
5. Modifier une étape : pas d'arrivée, la carte s'ouvre directement sur l'étape, comme avant.
6. Avec « Supprimer les animations » dans les réglages d'Android, ou TalkBack : pas d'arrivée.
7. Nouveau voyage : rien ne change (pas encore de carte au-dessus du formulaire).

## Voyage : tous les écrans du voyage se tirent au-dessus de la carte (récit 111, partie 2 : règle 8)

**Publier Firebase : non.**
1. Ouvrir un voyage qui a des destinations placées, puis « Valise » : la carte satellite du voyage reste en haut, et « Valise » s'ouvre dans la feuille du bas, avec sa poignée.
2. Tirer la poignée vers le haut : la feuille monte, puis prend tout l'écran avec la flèche en haut à gauche ; la flèche, un glissement vers le bas ou Retour la redescendent. Retour quand la feuille est basse quitte l'écran, comme avant.
3. Pareil pour « Documents », « Phrases utiles », « Sécurité », « Monnaie », « Comptes » (la liste, une dépense, son historique), la page d'un hébergement, d'un restaurant ou d'un spot, et « Le mot de l'étape ».
4. Depuis « Le mot de l'étape » et l'ajout d'un lieu à une destination : la carte choisit cette destination.
5. La carte se déplace et se zoome au doigt ; pas de bouton + / −, seulement le réglage discret en bas à droite.
6. Feuille basse ou haute : le titre de l’écran n’a pas de vide au-dessus de lui. Plein écran : le titre est sous la barre d’état, sans la chevaucher.
7. Ouvrir le clavier dans un champ (une dépense, une note) : la feuille prend tout l'écran.
8. Avec TalkBack, sans réseau, ou pour un voyage sans destination placée : ces écrans restent des pages classiques, comme avant.
9. Les photos du voyage restent en plein écran (c'est une visionneuse).

## Voyage : le film de l'étape sur le téléphone (récit 108, partie 1 : règle 32)

**Publier Firebase : non.**
1. Ouvrir une étape (« Le mot de l'étape ») qui a au moins 2 photos ajoutées depuis elle : la tuile « Film de l'étape » est sous le mot.
2. « Voir le film de l'étape » : le film se prépare (barre et « Annuler »), puis se lance tout seul dans le lecteur vidéo du téléphone. Chaque photo reste environ 2,5 s, avec un zoom lent, des plus anciennes aux plus récentes, sans son.
3. Revenir : « Voir le film de l'étape » le relance sans le refaire. Le menu ⋮ propose « Partager », après le rappel habituel.
4. Une étape avec 0 ou 1 photo : le bouton est grisé et le texte dit qu'il faut 2 photos ajoutées depuis l'étape.
5. Les photos d'une autre étape ou de « Voir les photos » sans étape n'entrent pas dans ce film.
6. Le film du voyage dans « Voir les photos » et les films d'album d'un événement ne changent pas (photos fixes).
7. Poids : un film de 15 photos (≈ 38 s) fait autour de 7 Mo (à voir dans « Partager » → taille du fichier).

## Voyage : le film du voyage fait des films d'étape (récit 108, partie 2 : règle 32)

**Publier Firebase : non.**
1. Ouvrir un voyage dont plusieurs étapes ont des photos, puis « Voir les photos » → « Faire le film ».
2. Le film suit l'ordre du trajet : pour chaque étape qui a des photos, une carte bleu foncé « Étape 1 » avec son nom, puis ses photos des plus anciennes aux plus récentes, avec le zoom lent. Les photos ajoutées sans étape viennent à la fin, sans carte.
3. Une étape sans photo n'a pas de carte.
4. Avec beaucoup de photos, le film reste sous 3 minutes : les images passent un peu plus vite (pas sous 1,2 s), puis certaines photos sont laissées de côté, au moins une par étape.
5. Film d'une étape : ajouter une photo depuis l'étape après avoir vu son film, puis revenir sur l'étape : « Voir le film de l'étape » refait le film avec la nouvelle photo (retour C1 de #555).
6. Les films d'album d'un événement et le diaporama du mois ne changent pas.

## Voyage : publication du film de la journée, côté serveur (récit 108, partie 3a : règles 32, PRD 156 et 157)

**Publier Firebase : oui** (règles Firestore et Storage, fonctions `onTripFilmCreated` et `onTripFilmDeleted`).
Rien à toucher dans l'appli pour l'instant : le bouton « Publier le film de la journée » arrive dans la partie 3b. Après Publier Firebase :
1. Ouvrir la console Firebase → Functions : `onTripFilmCreated` et `onTripFilmDeleted` sont listées et actives.
2. Les essais automatiques couvrent le reste : un seul film par étape et par jour, envoyé seulement par un participant, 10 Mo au plus, en `video/mp4`, lu seulement par ceux qui voient le voyage, une seule notification à ceux qui suivent (rien pour un voyage surprise, plafond quotidien respecté), et le fichier effacé quand le film ou l'étape est supprimé.

## Voyage : suite de la relecture du film de la journée (récit 108, partie 3a bis)

**Publier Firebase : oui** (règles Firestore et fonction `onTripFilmCreated`).
Rien à voir dans l'appli. Les essais automatiques couvrent :
1. Un film publié n'efface plus les photos en attente d'être annoncées (celles d'une autre étape gardent leur avis).
2. Un film ne peut être daté que d'un vrai jour du voyage, entre son début et sa fin.

## Voyage : publier le film de la journée (récit 108, partie 3b : règle 32, PRD 156 à 158)

**Publier Firebase : non** (les règles et les fonctions sont arrivées avec #559 et #560).
Il faut deux téléphones : un participant du voyage (A) et quelqu'un qui le suit sans y participer (B).
1. A ouvre une étape d'un voyage en cours et y ajoute 2 photos aujourd'hui. Dans « Film de l'étape », le menu ⋮ à côté de « Voir le film de l'étape » propose « Publier le film de la journée ».
2. A publie : « Le film du … se prépare, puis part… » avec une barre et « Annuler », puis « Le film du … est publié ». Une ligne « Film du …, par A » apparaît sous la tuile ; la toucher lance le film (muet, 2,5 s par photo, avec le zoom lent).
3. B reçoit une seule notification « {voyage} : le film du … ». Dans son fil, une carte « Film du jour » (étape · voyage, « Le film du …, n photos ») ouvre l'étape, où la ligne du film le lance. B ne voit pas « Publier » (il ne participe pas).
4. Le lendemain, sans avoir publié la veille : en ouvrant l'étape, A voit « Le film du … n'est pas encore publié. » avec « Publier ». Aucune notification pour ce rappel. Il disparaît deux jours après.
5. Deux participants qui publient le même jour la même étape : le second lit « Quelqu'un a déjà publié le film du … » et rien de lui ne reste dans Storage.
6. Un voyage surprise ou caché à quelqu'un : pas de carte dans le fil, pas de notification.
7. Film du voyage dans « Voir les photos » : après avoir fait le film, ajouter une photo puis revenir : « Faire le film » le refait (retour C2 de #557).

## Voyage : télécharger un film dans la galerie (récit 108, partie 4 : règle 32)

**Publier Firebase : non.**
Sur un téléphone en Android 10 ou plus :
1. Film d'une étape : « Voir le film de l'étape », puis le menu ⋮ → « Télécharger ». La ligne « Film enregistré dans la galerie… » s'affiche. Dans Galerie (ou Google Photos) → dossier Familia des films, le film y est, nommé d'après l'étape.
2. Film publié d'une étape : à droite de « Film du …, par … », le bouton d'enregistrement (TalkBack lit « Télécharger le film du … ») le copie dans la galerie, depuis le réseau.
3. Film du voyage (« Voir les photos » → « Faire le film ») : sous « Partager », « Télécharger » fait de même.
4. Sans réseau, le film publié dit « Le film n'a pas pu être enregistré… ». Les films faits sur le téléphone s'enregistrent quand même.
5. Les films d'album d'un événement n'ont pas « Télécharger » (seulement les films de voyage, règle 32).
6. Sur Android 8 ou 9, « Télécharger » n'apparaît pas : « Partager » reste, avec son rappel.

## Voyage : faire un vrai film avec une IA (récit 108, partie 6 : règle 33)

**Publier Firebase : non.**
1. Dans une étape qui a des photos, sous « Film de l'étape », ouvrir le menu ⋮ puis « Faire un vrai film avec une IA ». Une feuille s'ouvre : 8 ambiances (Souvenir, Road trip, Cinéma, Carnet de voyage, Drôle, Documentaire, Fête de famille, Zen & nature), avec une phrase qui décrit celle choisie ; puis 3 durées (30 s, 1 min, 2 min) et deux interrupteurs, « Musique » (allumé) et « Voix off des commentaires » (éteint).
2. Changer une ambiance, une durée ou un interrupteur : l'aperçu du prompt suit aussitôt. Il cite la destination, le nombre de photos et le mot de l'étape.
3. « Copier le prompt » affiche « Prompt copié… ». Le coller dans une IA donne le texte complet.
4. « Exporter vers une IA (photos + commentaires + prompt) » montre d'abord le rappel de partage. Après « Continuer », les photos se préparent (barre), puis le partage Android s'ouvre avec les photos (20 au plus) et le prompt en texte.
5. Dans « Voir les photos » du voyage, sous le film, « Faire un vrai film avec une IA » fait de même pour tout le voyage : une séquence par destination, dans l'ordre du trajet.
6. Sans photo liée à une étape, l'entrée n'apparaît pas. Sans réseau, l'export dit « Les photos n'ont pas pu être préparées… ».

## Voyage : « Phrases utiles » dit quand la voix manque (règle 44)

**Publier Firebase : non.**
1. Sur un téléphone sans la voix d'une langue (par exemple sans la voix néerlandaise), ouvrir « Phrases utiles » d'un voyage aux Pays-Bas : sous le titre de la langue, la ligne « La voix en néerlandais n'est pas installée sur ce téléphone… » avec « Installer ». Il n'y a pas de haut-parleur à côté des phrases.
2. « Installer » ouvre l'écran Android des voix. Après l'installation, revenir : la ligne disparaît et les haut-parleurs apparaissent, sans quitter l'écran.
3. Une langue dont la voix est là n'a pas la ligne. Pendant le tout premier chargement des voix, aucune ligne ne s'affiche.
4. Sur un téléphone qui n'a pas d'écran des voix, « Installer » disparaît après le toucher et une phrase indique le chemin dans les Paramètres.

## Voyage : le film du voyage comme celui d'une étape (récit 108 : règle 32, DESIGN-79 B)

**Publier Firebase : non.**
1. Dans « Voir les photos » d'un voyage, en haut : une tuile « Film du voyage » avec un seul gros bouton, « Voir le film du voyage », et à côté le menu ⋮. La phrase dessous dit comment le film est fait (films des étapes bout à bout, 3 minutes au plus).
2. Toucher « Voir le film du voyage » : la barre « Le film se prépare… » s'affiche, puis le film se lance tout seul dès qu'il est prêt.
3. Film prêt : « Voir le film du voyage » le relance. Le menu ⋮ propose « Partager » (avec le rappel de partage), « Télécharger » (Android 10 ou plus) et « Faire un vrai film avec une IA ».
4. Avant que le film soit fait, le menu ⋮ propose seulement l'IA (s'il y a des photos liées à une étape).
5. Les films d'album d'un événement et du diaporama du mois gardent leurs boutons « Faire le film », « Regarder », « Partager », sans « Télécharger » ni IA.

## Voyage : la carte ne se coupe plus en silence (retour d'essai du 24/11, DESIGN-100 A)

**Publier Firebase : non.** Avec l'« APK de publication » (clé Mapbox).
1. Mode avion, ouvrir un voyage qui a des étapes placées : la feuille garde ses hauteurs (poignée en haut). Au-dessus, sur le ciel, « Carte indisponible pour le moment. » et « Réessayer » (56 dp). Plus d'ancienne page qui défile sans feuille.
2. Couper le mode avion, toucher « Réessayer » : la carte satellite revient sans quitter l'écran.
3. Fermer puis rouvrir le voyage : la carte est retentée à chaque ouverture, même juste après un échec. Rien n'est coupé pendant des heures : après un échec, le globe de la liste et « Lancer le voyage » reviennent au bout de 3 minutes, ou dès le prochain lancement de l'appli.
4. Valise, Documents, Argent ou une page de lieu ouverte en mode avion : même ligne « Carte indisponible » au-dessus de la feuille, et la feuille ne saute pas en plein écran au bout de 15 s.
5. Téléphone lent ou réseau faible : la carte a maintenant 15 s pour afficher son style (au lieu de 6 s), et elle compte comme réussie dès que le style est là, même si quelques tuiles arrivent encore.
6. Après un échec, relancer l'appli, puis Administration → Plantages : une ligne « MapUnavailable$Timeout » (ou NoNetwork, SdkError, ViewFailed, NoToken, BadToken), avec « Écran : Carte … : délai 15 s, dernière erreur … ». « Copier pour Claude » la copie. Une seule ligne par raison et par écran tant que l'appli tourne.

## Voyage : « Enrichir avec une IA » se tire au-dessus de la carte (règle 8)

**Publier Firebase : non.**
1. Ouvrir un voyage qui a des étapes placées, puis « Enrichir avec une IA ». L'écran s'ouvre dans la feuille au-dessus de la carte, comme Valise, Documents ou Argent.
2. Tirer la feuille vers le haut : l'écran prend toute la hauteur. La redescendre : la carte réapparaît.
3. Avec TalkBack, sans réseau ou sans étape placée, l'écran s'affiche seul, comme avant.

## Voyage : la feuille à trois positions du prototype (DESIGN-98 A)

**Publier Firebase : non.** « APK de publication » (carte satellite).
1. Accueil d'un voyage : la feuille s'ouvre tout en bas, sur environ un quart de l'écran (22 %). La carte prend le reste.
2. Glisser la poignée vers le haut : la feuille monte au milieu (48 %). Glisser encore : elle prend tout l'écran, avec la flèche en haut à gauche. La flèche ou un glissé vers le bas la redescend d'un cran. Un appui sur la poignée passe de tout en bas au milieu, et inversement.
3. Même chose dans « Modifier », Valise, Documents, Argent et les pages d'une étape ou d'un lieu.
4. Carte indisponible : la feuille garde ces trois positions, et la ligne « Carte indisponible » est au-dessus.

## Voyage : la photo de la destination, jamais une vue de carte (DESIGN-104 A)

**Publier Firebase : non.**
1. Un voyage vers La Samoure (sa page Wikipédia n'a pas de photo) : en tête de l'accueil, sur la carte « Prochain voyage » de la liste et à la création, une vraie photo prise tout près (moins de 10 km : par exemple le zoo ou le phare), avec son crédit. Plus jamais de vue satellite.
2. Un voyage vers Toulouse : la photo de sa page, comme avant.
3. Sans réseau, ou sans aucune photo autour : le paysage dessiné.

## Voyage : ajouter par les « + » du trajet (DESIGN-99 A, E-10, E-11, E-17)

**Publier Firebase : non.**
1. Accueil d'un voyage, pour quelqu'un qui y va : plus de bouton jaune « Ajouter une étape » qui flotte sur les cartes.
2. Dans « Le trajet », un petit « + » rond (56 dp) sous « Le voyage commence » et sous chaque élément. TalkBack lit « Ajouter au début du voyage » ou « Ajouter après La Samoure ».
3. Toucher un « + » ouvre un menu : Destination, Transport, Hébergement, Restaurant, Spot et « Enrichir avec une IA ». Hébergement, Restaurant et Spot n'apparaissent que si le voyage a déjà une destination : ils vont sous la destination d'avant, ou sous la suivante pour le « + » du début.
4. « Destination » ouvre le formulaire sans « Quel type d'étape ? », avec la date du jour où ce « + » se trouve (la fin de la destination d'avant). Une fois enregistrée, elle apparaît dans le trajet avec ses nuits − / +.
5. « Transport » ouvre le formulaire avec seulement Avion, Train, Bus et Voiture.
6. Modifier une destination existante : pas de choix du type. Une ancienne étape « Activité » peut encore changer de type, par exemple pour devenir une destination.
7. Quelqu'un qui suit le voyage sans y aller : aucun « + ».

## Voyage : « Bien arrivé » seulement le jour de l'étape (DESIGN-102 A, E-9)

1. Ouvrir un voyage qui commence dans plusieurs semaines, en tant que participant.
2. Attendu : pas de carte « Prochaine étape », pas de bouton « Bien arrivé », pas de bouton « Le mot de l'étape » ; seul le compte à rebours dit quand on part.
3. Le jour d'une étape (changer la date de l'étape pour aujourd'hui) : la carte « Prochaine étape » revient avec « Bien arrivé ».
4. Appuyer sur « Bien arrivé » : la carte passe à l'étape suivante du jour, ou disparaît s'il n'y en a plus.
5. Le lendemain d'une étape non signalée, « Bien arrivé » est encore proposé ; deux jours après, plus rien.
6. En tant que simple suiveur, avant le jour de l'étape, « Pas encore signalé. » n'est plus affiché.

## Voyage : la cause sous « Carte indisponible » (retour d'essai du 24/11)

**Publier Firebase : non.** « APK de publication ».
1. Si l'accueil d'un voyage montre « Carte indisponible pour le moment », une ligne en petit dessous dit pourquoi : par exemple « Cause : délai 15 s », « Cause : STYLE: … 401 », « Cause : hors ligne » ou « Cause : IllegalStateException: … ». Une capture d'écran suffit pour la transmettre.
2. Même chose dans Valise, Documents, Argent et « Modifier », posés sur la carte.
3. Couper le réseau, ouvrir un voyage, attendre 15 s : « Cause : délai 15 s » (ou « hors ligne »). Remettre le réseau, « Réessayer » : la carte revient.
4. Au lancement suivant, la même cause arrive dans Administration > Plantages, une fois par écran et par lancement.
5. Un voyage à plusieurs destinations s'ouvre cadré sur toutes ses étapes, au-dessus de la feuille.

## Voyages : la feuille de la liste a les trois positions du prototype, sans échelle sur le globe (E-24, E-25)

**Publier Firebase : non.** « APK de publication » (globe satellite).
1. Ouvrir Voyages : la feuille « Prochain voyage » est au milieu (environ la moitié du bas), le globe au-dessus. Plus d'échelle « 0 · 5000 km · 10000 km » sur le titre.
2. Glisser la poignée vers le bas : la feuille descend tout en bas (environ un quart), le globe grandit et reste centré au-dessus. « Arrêter » suit le haut de la feuille.
3. Glisser vers le haut deux fois : la feuille prend tout le bas de l'écran, avec la flèche en haut à gauche ; la flèche, un glissé vers le bas ou le bouton Retour la redescendent au milieu.
4. Toucher la poignée : passe de tout en bas au milieu, et inversement.
5. Sans globe (TalkBack, économie de batterie, pas de jeton) : la liste prend tout l'écran comme avant, sans poignée.
6. Avec « Supprimer les animations » dans les réglages du téléphone, ouvrir un voyage à plusieurs destinations éloignées : la carte s'ouvre cadrée sur toutes les étapes, pas sur leur milieu (C1 de #580).

## Voyage : l'arrivée sur la carte dure environ 6 s (DESIGN-101 B)

**Publier Firebase : non.** « APK de publication » (carte satellite).
1. Ouvrir un voyage avec des étapes placées : la carte s'éloigne vers le continent puis plonge sur le trajet, en environ 6 secondes (avant, environ 3 s).
2. Modifier une étape puis revenir : la carte s'éloigne jusqu'à la Terre entière puis revient sur le trajet, aussi en environ 6 secondes.
3. Pendant l'une ou l'autre, toucher la carte : le mouvement s'arrête tout de suite, là où il est, et la carte se laisse déplacer.
4. Revenir d'une page ouverte depuis la carte : l'arrivée ne rejoue pas.
5. Avec « Supprimer les animations » dans les réglages du téléphone : pas d'arrivée, comme avant.

## Voyage : des propositions pendant la frappe dans « Où allez-vous ? » (DESIGN-103 A, E-20)

**Publier Firebase : non.**
1. Nouveau voyage, « Où allez-vous ? » : taper « La R » sans toucher « Chercher ».
2. Attendu : après une courte pause (moins d'une demi-seconde), « Recherche en cours… » puis jusqu'à 5 propositions (par exemple Toulouse).
3. Continuer à taper « Toulouse » : les propositions se mettent à jour, sans clignoter à chaque lettre.
4. Toucher une proposition puis « Continuer » : le voyage prend le nom « Toulouse », avec sa majuscule.
5. Deux lettres seulement : pas de proposition, l'indication reste. « Chercher » marche toujours.
6. Sans réseau : « Aucun lieu trouvé », comme avant.

## Voyage : une couche refusée par Mapbox ne coupe plus la carte (plantage du 24/11 16 h 47)

**Publier Firebase : non.** « APK de publication » (R8 et carte satellite).
1. Ouvrir un voyage dont les étapes sont placées : la carte satellite s'affiche avec ses ronds numérotés et le chemin en pointillé.
2. Toucher un rond : un anneau blanc l'entoure, sans disque noir dedans.
3. Basculer Satellite / Rues puis 2D / 3D plusieurs fois : la carte reste, sans « Carte indisponible ».
4. Si une couche secondaire (nom, numéro, anneau) était encore refusée, la carte reste affichée et Administration > Plantages reçoit au lancement suivant « SdkError » avec « couche <id>: <message> ».
5. Dans Plantages, une carte indisponible porte désormais son vrai nom (ViewFailed, Timeout, SdkError…).

## Voyages : l'écran d'accueil comme le prototype (E-28 à E-32)

**Publier Firebase : non.**
1. Ouvrir l'onglet Voyages (admin ou chef de famille) : en bas à droite, une pilule jaune « + Nouveau voyage » flotte au-dessus de la liste, avec une ombre ; plus de barre sombre sur toute la largeur. La toucher ouvre la création d'un voyage. Un enfant ne la voit pas.
2. Juste sous la poignée du panneau, centrés : « À venir » et « Souvenirs (n) » dans une pilule blanche ; l'onglet choisi est foncé, texte clair.
3. La carte du prochain voyage : la photo remplit toute la carte (sans photo, le paysage dessiné). En haut à gauche, « ● Voyage programmé » sur fond sombre ; en haut à droite, « Dans N nuits » sur fond blanc. En bas, sur un dégradé sombre, le nom du voyage en gros, puis le mois (l'année dessous), le nombre de jours (JOURS) et les kilomètres (KILOMÈTRES, seulement à partir de deux étapes placées).
4. Plus de boutons « Étapes », « À prévoir », « Comptes » sur la carte : la toucher n'importe où ouvre le voyage.
5. Faire défiler jusqu'en bas : la dernière carte n'est pas cachée par le bouton jaune.

## Voyage : l'en-tête tient sur une ligne et les lieux prennent leurs majuscules (E-4, E-6)

**Publier Firebase : non.**
1. Ouvrir un voyage à quatre participants ou plus : sous le titre, deux prénoms puis « et 2 autres » (par exemple), sans « … ». Avec TalkBack, tous les prénoms sont lus.
2. Un voyage à deux : les deux prénoms, « X et Y ».
3. En haut à droite, un crayon remplace le mot « Modifier » (pour l'admin ou un chef de famille qui gère le voyage) ; il ouvre la modification du voyage.
4. Ajouter une étape en tapant « la ciotat » : le clavier met une majuscule à chaque mot, et l'étape s'enregistre « La Ciotat ». « saint-jean-de-luz » devient « Saint-Jean-de-Luz ».
5. Une ancienne étape « La ciotat » s'affiche « La Ciotat » dans la carte du jour.
6. Nouveau voyage, taper « La R » : des propositions apparaissent ; effacer jusqu'à « La » : les propositions disparaissent (remarque C de #583).

## Voyage : l'écran d'un voyage selon la fiche F1

**Publier Firebase : non.**
1. Ouvrir un voyage avec au moins une étape placée : la carte satellite remplit l'écran, jusque sous la barre d'état. Par-dessus, en haut : le rond « Retour », une pilule blanche avec le nom du voyage (police arrondie, petit crayon pour qui peut modifier) et « Camille, Inès et 1 autre » dessous, puis les ronds « Partager » (si le partage est permis) et « ? ».
2. Sous la barre, la bulle blanche « Départ dans N nuits » (la veille « Demain, c'est le départ », le jour même « C'est le jour J », pendant le voyage « Jour 2 sur 6 », rien après). À droite, en petit, « © Mapbox © OpenStreetMap ». Plus de carte blanche « N nuits avant le départ » dans le panneau.
3. Le rond blanc des couches de carte est en haut à droite, sous la bulle ; il ouvre les réglages de carte comme avant.
4. Le panneau s'ouvre au milieu (environ la moitié de l'écran). Glisser vers le bas : il descend à environ un cinquième ; vers le haut : il prend tout l'écran, la barre du haut disparaît, une flèche ↓ en haut à gauche le fait redescendre. La poignée est une barre grise fine.
5. En tête du panneau, la grande carte photo (210 dp, angles arrondis) : « ● Voyage programmé » (« En cours » pendant, « Terminé » après), le bouton pause si plusieurs photos, le nom du lieu de la photo dans une petite pastille, le nom du voyage en gros, puis le mois (l'année dessous), les JOURS et les KILOMÈTRES, et les points du diaporama en bas à droite.
6. Dessous : « Du lun. 2 au lun. 9 août 2027 · 8 jours » avec un crayon (il ouvre la modification du voyage pour qui peut), les ronds de ceux qui partent puis leurs prénoms, et la pilule pêche « Enrichir le voyage avec une IA » (pour ceux qui partent).
7. Plein écran, après « Le trajet » : les boutons blancs « Comptes », « Valise » (avec le nombre de choses à faire), « Documents », sur deux colonnes.
8. Pendant le voyage, pour ceux qui partent : le bouton d'ajout rapide est un rond blanc avec l'appareil photo.
9. Avec TalkBack (pas de carte) : la même barre du haut et la bulle s'affichent en haut de l'écran, au-dessus du contenu ; « La carte » est dans les boutons du bas.

## Voyage : plus de gros bouton « Sans heure » dans une étape (E-18)

**Publier Firebase : non.**
1. Modifier une étape : sous « Départ » et « Arrivée », le jour et l'heure côte à côte, sans gros bouton noir « Sans heure » qui prend une rangée.
2. Sans heure choisie, la case dit « Choisir » : l'étape s'enregistre sans heure.
3. Choisir une heure : un petit lien « Sans heure » apparaît à droite, dessous ; le toucher efface l'heure.
4. Avec une très grande police : jour et heure l'un sous l'autre, le lien « Sans heure » toujours petit.

## Voyage : nettoyage après la fiche F1 (C de #588)

**Publier Firebase : non.**
1. Ouvrir un voyage sur la carte satellite : le crédit « © Mapbox © OpenStreetMap » en haut à droite reste lisible sur une zone claire (ombre sombre sous le texte).
2. Avec TalkBack (pas de carte satellite), le bouton « La carte » en bas du voyage se lit « Ouvrir la carte du voyage, avec toutes ses étapes », une seule fois.

## Voyages : le globe tourne et ne laisse plus la place à l'image (E-33, E-34)

**Publier Firebase : non.**
1. Ouvrir Voyages avec au moins un voyage qui a un lieu : le globe satellite apparaît et tourne seul, lentement, d'ouest en est (un tour en 90 s), sans geste.
2. Attendre une minute sur l'écran : le globe reste, il ne laisse jamais la place au paysage dessiné ou à la photo, même si l'imagerie arrive lentement.
3. Faire glisser le globe du doigt : il suit le doigt et ne tourne pas dessous ; environ 3 s après avoir levé le doigt, il repart de là où il a été laissé.
4. « Arrêter » l'arrête, « Reprendre » le relance.
5. Mode avion avant d'ouvrir Voyages : après environ 15 s au plus, le paysage s'affiche à la place, et « Plantages » (Administration) dit pourquoi.

## Voyage : TalkBack dit quelle heure « Sans heure » retire (C1 de #590)

**Publier Firebase : non.**
1. Modifier une étape, choisir une heure de départ et une heure d'arrivée : deux petits liens « Sans heure ».
2. Avec TalkBack, le premier se lit « Retirer l'heure de départ », le second « Retirer l'heure d'arrivée » ; chacun n'efface que la sienne.

## Voyages : liste au plus près du prototype (E-35 à E-40)

**Publier Firebase : non.**
1. Liste Voyages avec le globe : l'onglet se lit « Souvenirs (n) », avec le nombre, même 0.
2. La carte du prochain voyage est posée directement sur le panneau bleu clair, sans bande beige autour ; ses angles sont arrondis.
3. Le bouton « + Nouveau voyage » a le même jaune que la pastille active de la barre du bas.
4. Sur le globe : des points jaunes (le prochain voyage un peu plus gros) avec, dessous, une étiquette blanche arrondie au nom du lieu ; dans Souvenirs, points blancs bordés d'orange, avec leur nom.
5. En bas à droite du globe, une petite case sombre « Anim » : la toucher arrête la rotation (« Anim » barré), la retoucher la relance. TalkBack : « Animation du globe, activée / désactivée ».
6. Le globe occupe environ 80 % de la largeur de l'écran.
7. Nouveau voyage, choix de la destination : le petit globe garde sa taille.

## Voyage : frise, menu du « + », « Ajouter une destination » et « Nouvel élément » (fiche F2)

**Publier Firebase : non.**
1. Ouvrir un voyage, panneau plein écran : sous « Enrichir le voyage avec une IA », plus de cadre blanc ni de titre « Le trajet ». Un fil gris-bleu relie, à gauche, le rond foncé « maison » (« Le voyage commence », date en majuscules, pastille « 7/7 nuits planifiées » à droite) au rond gris-bleu « drapeau » (« Le voyage se termine »).
2. Entre les blocs, des ronds blancs « + » bordés de crème, sur le fil. Chaque destination est une carte blanche arrondie : photo du lieu avec son numéro, « Séville › », les dates soulignées, puis « − 7 nuitées + ». Dessous, les hébergements, restos, spots, photos et notes vocales de la destination, en lignes compactes.
3. Avec TalkBack : le premier bloc se lit « Le trajet, Le voyage commence, … » comme titre ; « − » et « + » disent « Une nuit de moins / de plus à Séville ».
4. Toucher un « + » : menu gris clair arrondi « Ajouter une destination », « Ajouter un transport », « Ajouter un hébergement », « Ajouter un spot », « Ajouter un restaurant », « Enrichir ici avec une IA ». Sans aucune destination, seuls « destination », « transport » et l'IA sont proposés.
5. En bas à droite du panneau, un rond foncé « + » (60 dp) : le même menu, qui ajoute à la fin du voyage. Pendant le voyage, l'appareil photo blanc est au-dessus.
6. « Ajouter une destination » : écran bleu clair, rond retour et titre, champ « Recherchez un lieu », onglets « Villes | Régions | Pays ». Avant de taper, les lieux où la famille est déjà allée (drapeau du pays). À partir de 3 lettres, les lieux trouvés par le téléphone (5 au plus), triés par onglet. Toucher un lieu : « Séville ajouté au voyage », retour au voyage, une nuit à partir du jour du « + ».
7. « Ajouter un transport » : la carte reste en haut avec, par-dessus, le rond retour, la pilule « Nouvel élément » / « Voiture · Été » et l'aide ; le panneau s'ouvre à mi-hauteur avec le bandeau « Dans le voyage · … », les tuiles, et le bouton « Ajouter l'élément ». En plein écran, la barre de titre revient dans le panneau.
8. « Ajouter un hébergement / spot / restaurant » : la recherche de lieux d'abord (inchangée), puis la même page « Nouvel élément » sur la carte, avec « Hébergement · Séville ».

## Voyage : Valise, Documents et Phrases utiles au style du prototype (fiche F3)

**Publier Firebase : non.**
1. Ouvrir un voyage où l'on part, puis le bouton rond « Valise » : la page est bleu clair, même en thème sombre ; en haut, un rond blanc de retour, « Valise » en grand avec le titre du voyage dessous.
2. Deux pilules : « Tout le monde » (sombre quand elle est choisie) et « Ma valise » (blanche, avec une pastille pêche du nombre d'objets restant, si il en reste). Les valises des enfants qui partent suivent, en onglets plus petits.
3. « Tout le monde » : le titre « Pour tout le monde », puis une carte blanche aux angles très arrondis ; chaque ligne a une case sombre, le texte en gras et « Responsable : Lou » dessous quand quelqu'un s'en charge. En bas de la carte, « + Ajouter une ligne ».
4. Toucher une ligne entière la coche ; TalkBack la lit comme une case à cocher.
5. « Ma valise » : la carte blanche des objets, cases sombres, « + Ajouter un objet », « Garder comme ma liste de départ ».
6. Bouton « Documents » : même page bleu clair ; chaque document est une ligne blanche, une icône dans un carré bleu pâle, le titre en gras, « par Sam · PDF » dessous, et un ✕ rouge pour qui peut le retirer (une confirmation est demandée). « Ajouter un document » est le grand bouton sombre fixé en bas.
7. Une étape à l'étranger, « Phrases utiles » : « Espagne · espagnol » en titre, puis une carte blanche avec un trait entre les phrases ; chaque phrase en gras, « Bonjour · *o-la* » dessous, et un rond crème de 56 dp avec le haut-parleur qui la dit.
8. La page d'une étape à l'étranger : dans « Pratique sur place », la ligne « Phrases utiles en … » s'ouvre et montre les phrases de la même façon.

## Voyage : nouveau voyage sur le globe, calendrier des dates, carnet en Fredoka (fiche F4)

**Publier Firebase : non.**
1. Voyages, « + Nouveau voyage » : le globe satellite occupe le haut sur un fond de nuit et tourne ; « Nouveau voyage » en blanc, un rond blanc de retour à gauche, un rond blanc d'aide à droite.
2. En bas, un panneau bleu clair arrondi : sa poignée, « Où allez-vous ? » en grand, un champ blanc « Recherchez un lieu » avec une loupe, et « Continuer » en bas, gris tant que rien n'est choisi.
3. Taper « Ajac » : le panneau monte avec le clavier ; jusqu'à 5 lieux arrivent dans une carte blanche. En choisir un : le globe vole dessus et « Continuer » devient sombre.
4. Fermer le clavier, toucher la poignée : le panneau prend tout l'écran ; la retoucher le redescend sur le globe.
5. « Je tape un nom » (souligné, sous la recherche) mène toujours au formulaire sans lieu.
6. Avec TalkBack : pas de globe, le même panneau sur fond bleu clair.
7. Dans le formulaire, toucher « Départ » ou « Retour » : l'écran crème « Dates du voyage » s'ouvre sur le mois du départ. Les mois défilent de haut en bas, les jours passés sont plus pâles mais restent touchables (voyage déjà fait).
8. Toucher le 2 puis le 9 : deux ronds sombres et une bande sable entre les deux, l'en-tête dit « 2 août 2027 › 9 août 2027 », en bas « 7 nuits sélectionnées ». Un même jour touché deux fois : « 1 jour sélectionné ».
9. « Effacer les dates » vide tout ; « Enregistrer » reste gris tant que la fin n'est pas choisie, puis remplit les deux cases du formulaire.
10. TalkBack sur un jour : « samedi 2 août 2027, début du voyage ».
11. Carnet de baroudeur : le titre, le rang, le grand chiffre, « PASSEPORT », « CONTINENTS » et les noms des tampons sont dans la police arrondie.

## Voyage : la page d'une destination sur la carte (fiche F5)

**Publier Firebase : non.**
1. Ouvrir un voyage et toucher une destination de « Le trajet » : la carte se zoome sur elle, un panneau bleu clair monte à mi-hauteur ; en haut, le rond de retour, la pilule « Séville » avec les voyageurs dessous, l'aide. Toucher un transport ouvre toujours son formulaire.
2. Dans la carte blanche : le nom en grand, « 7 nuits », la météo et l'heure sur place (vraies ; rien sans réseau), puis « ARRIVÉE » et « DÉPART » dans deux cases, et une phrase d'aide.
3. Toucher « Départ » : le calendrier crème « Départ de Séville » ; seuls les jours après l'arrivée et jusqu'au dernier possible se touchent. Choisir 2 jours plus tard et « Enregistrer » : les nuits changent et les étapes suivantes se décalent, comme avec le + de la frise. Trop loin : « au retour » est dit.
4. Le crayon à droite du nom ouvre le formulaire de la destination.
5. Hors de France : la carte « Phrases utiles » juste dessous, et la monnaie hors zone euro.
6. HÉBERGEMENT, RESTAURANTS, SPOTS : les lieux programmés (toucher ouvre leur page) et « + Ajouter » sous chacun. Pour qui suit sans partir : ni « + Ajouter », ni Départ touchable, ni crayon.
7. Plus bas : les photos de la destination et ses notes vocales, l'anecdote Wikipédia, et « Tout savoir sur Séville » qui ouvre « Le mot de l'étape ».
8. En bas, la barre blanche des destinations (si plusieurs) : la destination ouverte en bleu foncé avec son numéro jaune ; en toucher une autre change la page et la carte.
9. Pendant le voyage, sur la destination du jour, le rond appareil photo (ajout rapide) au-dessus de la barre.
10. Le retour d'Android ferme la page et revient au voyage.

## Voyage : « Enrichir avec une IA » en trois étapes, la feuille « Monnaie du voyage » (fiche F6)

**Publier Firebase : non.**
1. Ouvrir un voyage où l'on part, « Enrichir le voyage avec une IA » : page bleu clair, rond retour, « Enrichir avec une IA » et dessous « Tout le voyage ▾ ». En haut, « 1 Copier — 2 Coller — 3 Valider », le 1 en rond sombre.
2. Toucher « Tout le voyage ▾ » : la liste « Pour » (tout le voyage ou une destination). En choisir une : le sous-titre devient son nom et le prompt ne parle que d'elle.
3. Carte blanche bordée de bleu : « Copie le prompt », une phrase d'aide, le gros bouton sombre « Copier le prompt » : « Prompt copié » s'affiche.
4. « Voir ou personnaliser le prompt » déplie le prompt dans un champ : le modifier puis « Copier le prompt » copie la version modifiée. En quittant l'écran, la modification est oubliée.
5. « J'ai la réponse de l'IA › » passe à l'étape 2 : un champ « Réponse de l'IA » et « Analyser » en bas. Coller « bonjour » puis « Analyser » : on reste à l'étape 2, le message rouge dit que ce n'est pas le format demandé.
6. Coller une vraie réponse puis « Analyser » : étape 3, les propositions dans une carte blanche, toutes cochées (cases sombres) ; « Laissé de côté » dit pourquoi un élément manque. Le bas dit « Ajouter la sélection (n) » et suit les cases.
7. « Ajouter la sélection » : « n éléments ajoutés au voyage. » ; les lieux apparaissent sur la page des destinations.
8. Toucher « 1 Copier » ou « 2 Coller » ramène à l'étape ; « 3 Valider » ne se touche qu'une fois une réponse lue. Pour qui suit sans partir : la phrase « Seuls ceux qui partent enrichissent le voyage. ».
9. Depuis un voyage, « Monnaie » (ou « Convertir » d'une destination hors zone euro) : le voyage reste dessous, assombri ; une feuille crème arrondie monte du bas avec « Monnaie du voyage » et un rond blanc ✕.
10. Pour qui gère le voyage : « Rechercher une monnaie (nom ou code) » puis des pilules (la monnaie actuelle en sombre, celles des pays du voyage, puis les plus courantes). Taper « dir » ou « mad » : le dirham. En toucher une : son taux du jour et le convertisseur s'affichent tout de suite.
11. « Enregistrer » (gris tant que rien ne change) : la feuille se ferme et la monnaie du voyage a changé. Sans réseau : elle se ferme aussi et la monnaie part au retour du réseau.
12. Le taux n'est jamais tapé : « 1 € = … » avec sa date et sa source, touchable. Pour qui suit sans gérer : la monnaie, son taux et le convertisseur, sans pilules ni « Enregistrer ».
13. Toucher la partie assombrie, le ✕ ou le retour d'Android ferme la feuille.

## Voyage : la recherche d'un lieu (« Trouver un restaurant »), retours E-41 à E-46

**Publier Firebase : non.**
1. Depuis une destination, « + Ajouter » sous RESTAURANTS : l'écran « Trouver un restaurant » prend tout l'écran, sans flèche ↓ de feuille ; une seule en-tête (rond retour, titre, aide).
2. Le champ est blanc, arrondi, avec la loupe, sans bord rouge, même pendant la frappe.
3. Dessous, une phrase courte « Autour de … (10 km), les plus proches d'abord. » ; tout en bas, en petit, « © les contributeurs d'OpenStreetMap ».
4. Taper un nom : la ligne « Ajouter « … » » est blanche comme les résultats, son « + » en encre, pas en rouge.
5. Taper vite plusieurs lettres : une seule recherche part à la fin (les précédentes sont arrêtées), ce qui évite le refus « trop de demandes ».
6. Si OpenStreetMap ne répond pas, le message dit pourquoi : pas de réseau (ou Wi-Fi qui bloque), trop de demandes, ou trop lent. « Réessayer » est en encre.
7. Retour d'Android ou rond retour : on revient à la destination, la carte et sa poignée réapparaissent.

## Voyage : documents privés par défaut, ou partagés avec les voyageurs choisis (DESIGN-105)

**Publier Firebase : oui** (règles Firestore et Storage, fonction `arrivalReminder`).
1. Après la publication, attendre au plus 30 min : les documents d'avant restent visibles par tous ceux qui partent, avec leurs visages dessous.
2. Ouvrir un voyage où l'on part, « Documents », « Ajouter un document », choisir un PDF : sous le nom et le type, « Qui le voit ? » avec « Privé : toi seul » coché.
3. « Envoyer » : le document affiche « Privé » avec un cadenas. Sur le téléphone d'un autre voyageur : il n'apparaît pas.
4. Sur le sien, toucher « Partager… » : « Partagé avec… » puis « Tous les voyageurs » coche tout le monde ; les voyageurs sont rangés par foyer (une case par foyer). « Enregistrer » : leurs visages s'affichent sous le document, et il apparaît chez eux.
5. Décocher quelqu'un et enregistrer : le document disparaît de chez lui.
6. Un document d'un autre : pas de « Partager… », seulement ses visages ou rien.
7. Quelqu'un qui suit le voyage sans partir : toujours « Les documents sont réservés à ceux qui partent. ».
8. Seul sur un voyage : « Tu es seul à partir : le document reste privé. ».

## Voyage : la photo d'un lieu qui ne s'affichait pas, retour E-47

**Publier Firebase : non.**
1. Ouvrir un voyage dont la destination est une petite ville ou une station (pas une grande ville) : la couverture de la liste des voyages et celle de la destination montrent une vraie photo, avec son crédit, au lieu du paysage dessiné.
2. Faire de même pour deux ou trois autres destinations déjà créées : leurs photos s'affichent toujours, nettes en plein écran (photo demandée en 960 px).
3. Couper le réseau, vider le cache de l'appli puis ouvrir un voyage : le paysage dessiné s'affiche, sans erreur ni écran vide. Remettre le réseau et rouvrir : la photo revient.
4. « À savoir sur… » d'une destination et son anecdote s'affichent comme avant.
5. Pour qui suit les journaux (Logcat, filtre « PlaceCover ») : quand une photo ne s'affiche pas, une ligne dit son adresse et la cause, puis la photo suivante des environs est essayée une fois avant le dessin.

## Voyage : un voyageur retiré ne lit plus les documents des autres

**Publier Firebase : oui** (règles Storage, fonction `onTripParticipantsChanged`).
1. Sur un voyage où Lou et Sam partent, Lou partage un document avec Sam. Sam le voit et l'ouvre.
2. Le créateur retire Sam des voyageurs. Sam ne voit plus le document de Lou ; sur le téléphone de Lou, le document n'affiche plus le visage de Sam.
3. Les documents que Sam avait ajoutés restent à Sam (ils suivent la suppression habituelle).
4. Remettre Sam dans le voyage : le document de Lou ne revient pas tout seul ; Lou le partage à nouveau avec « Partager… ».

## Voyage : un globe aux vraies couleurs, retour E-48

**Publier Firebase : non.**
1. Ouvrir « Voyages » avec le globe : la Terre a ses vraies couleurs (océans bleu profond, forêts vertes, déserts ocre, glaces blanches), un halo bleu vif autour, un ciel noir étoilé. Le globe occupe environ 85 % de la largeur.
2. Appui long sur le globe : « Globe : variante B. Rouvre « Voyages » pour la voir. » Quitter puis rouvrir « Voyages » : halo plus doux, globe un peu plus grand.
3. Nouvel appui long : variante C, le globe d'avant (Standard Satellite), pour comparer. Un appui long de plus revient à A.
4. Les points des voyages, leurs noms et le toucher d'un point qui ouvre le voyage marchent dans les trois variantes.
5. La carte d'un voyage et le globe d'une nouvelle destination ne changent pas (Standard Satellite).
6. Dire au fil design la variante retenue : elle devient celle de tout le monde, et l'appui long sera retiré.
7. Carte d'un voyage, look Satellite (retour E-49) : la vraie imagerie en couleurs, avec les routes et les noms par-dessus (plus de fond gris-rose ni d'eau ardoise). Les noms sont en français (« Afrique », « Amérique du Sud », retour E-54).
8. Dézoomer au maximum la carte d'un voyage (retour E-53) : le globe entier reste au-dessus du panneau, centré dans la partie visible, avec une petite marge. Monter puis descendre le panneau : le centre suit.
9. Si l'imagerie manque encore : « Plantages » montre une ligne « Carte … : SOURCE … » qui dit quelle source est refusée et pourquoi (jeton, quota, réseau).
10. Ouvrir un voyage de plusieurs étapes (retour E-51) : toutes les étapes tiennent dans la carte, la première comme la dernière, avec leur nom, sans toucher le bord ni passer sous le panneau.

## Voyage : le bouton « Enregistrer » des dates toujours visible, retour E-63

**Publier Firebase : non.**
1. « Nouveau voyage », toucher les dates : en bas, au-dessus de la barre de gestes Android (ou des trois boutons), deux rangées : « Effacer les dates » à gauche et « Touche le premier jour » à droite, puis le bouton plein « Enregistrer », grisé.
2. Toucher un premier jour : « Enregistrer » reste grisé. Toucher le dernier jour : « 7 nuits sélectionnées », le bouton devient foncé.
3. Faire défiler le calendrier : la barre du bas et l'en-tête ne bougent pas.
4. Toucher deux fois le même jour : « 1 jour sélectionné », « Enregistrer » est actif.
5. Toucher « Enregistrer » : retour au formulaire avec les deux dates remplies. Rouvrir, changer, puis la flèche retour : les dates d'avant restent.
6. Même essai sur un voyage existant (« Modifier ») et sur « Départ » d'une destination : « Enregistrer » est visible et change bien la date.
7. Le titre « Dates du voyage » et la flèche ne passent pas sous la barre d'état en haut.

## Voyage : une frise plus serrée, retours E-50 et E-57

**Publier Firebase : non.**
1. Ouvrir un voyage avec des destinations et des transports, puis la frise en plein écran : chaque « + » tient sur une rangée de 56 dp ; s'il y a un transport à cet endroit, sa ligne (« Voiture · … ») est sur la même rangée, à droite du « + », sans grand vide avant ni après.
2. Entre deux destinations sans transport : un seul « + », puis la destination suivante. Le fil vertical passe toujours par les ronds.
3. La bande jaune « n nuits sans destination » est juste sous le départ, basse (40 dp).
4. Sous une destination sans lieux, sans photos ni notes : plus de ligne vide avec une seule icône photo. Avec des photos : la ligne des photos et son bouton d'ajout.
5. Toucher un « + » : le menu d'ajout s'ouvre comme avant ; toucher une ligne de transport : sa page s'ouvre.
6. Dans le panneau du voyage, les titres « Photos » et « Prochaine étape » sont en encre foncée, plus en rouge.
7. Retour E-58 : allumer l'économiseur de batterie d'Android puis ouvrir un voyage : la bannière commence par « Économiseur de batterie d'Android activé. ». L'éteindre, batterie sous 20 % et débranchée : elle commence par « Batterie à n %. ».

## Voyage : la feuille « Réglages de la carte », retour E-56

**Publier Firebase : non.**
1. Sur la carte d'un voyage, toucher le rond des réglages : une feuille crème monte du bas, coins arrondis, la carte assombrie dessus. Titre « Réglages de la carte » à gauche, rond blanc ✕ à droite.
2. « Mode de vue » : deux tuiles blanches de même largeur, 2D et 3D, chacune avec un aperçu au-dessus de son nom. « Style de carte » : Satellite et Rues, pareil. La tuile choisie a un contour foncé, les autres aucun.
3. Toucher une tuile : la carte change tout de suite derrière. « Enregistrer » (bouton foncé, texte blanc) garde le choix pour la prochaine fois.
4. Le ✕, un toucher sur la carte assombrie ou le retour d'Android ferment la feuille et remettent la carte comme avant. Pas de bouton « Annuler » rouge.
5. Avec TalkBack : le titre et les deux sections sont des titres ; chaque tuile dit son nom et si elle est choisie.

## Voyages : le globe entier au-dessus de la feuille, sans écritures, retours E-65 à E-68

**Publier Firebase : non.**
1. Ouvrir « Voyages » (feuille à mi-hauteur) : le globe est entier, centré dans la partie au-dessus de la feuille, avec une petite marge ; il ne passe pas sous la feuille.
2. Descendre la feuille (basse) : le globe glisse en douceur et se recentre dans la partie visible, plus grand s'il y a la place. Remonter : il suit et rapetisse si besoin.
3. Sur le globe : aucun nom de pays, aucune frontière, aucune route ; seuls les points des voyages (et leurs noms) restent.
4. Ouvrir un voyage : sa carte garde les noms en français et les routes.
5. Feuille basse : le bouton jaune « Nouveau voyage » disparaît, il ne cache plus « À venir | Souvenirs ». Il revient dès qu'on remonte la feuille.
6. Feuille basse : la feuille descend jusqu'en bas de l'écran, sous la barre de gestes ; la carte du voyage s'arrête proprement au-dessus de cette barre.
7. Sans globe (économie de batterie) : la liste ne change pas.

## Voyages : jamais de globe noir, et la raison d'une photo absente dans « Plantages » (retour du 24/11 soir)

**Publier Firebase : non.**
1. Ouvrir « Voyages » avec un bon réseau : le globe satellite s'affiche comme avant, aux vraies couleurs.
2. Si les images satellite ne viennent pas dans les 8 s : le globe passe tout seul sur une Terre dessinée (océans, continents, sans écritures), avec les points des voyages. Il ne reste plus noir.
3. Dans ce cas, Administration > Plantages montre au prochain lancement une ligne « globe : imagerie absente 8 s, Terre dessinée », et avant elle la ligne « Carte … : SOURCE … » qui dit pourquoi Mapbox a refusé les images, s'il l'a dit.
4. Une destination sans photo (le dessin s'affiche) : au prochain lancement, « Plantages » montre une ligne « Photo du lieu : … » avec la raison, par exemple « refusé 403 fr.wikipedia.org », « délai dépassé » ou « image HttpException… ». Le nom du lieu n'y est jamais.
5. Avec une photo qui s'affiche : aucune ligne nouvelle.
6. Le globe de « Voyages » prend les mêmes images que la carte d'un voyage (Satellite Streets), sans noms ni routes. Sur le téléphone où la carte d'un voyage montrait de vraies photos mais où le globe restait noir, le globe a maintenant ses couleurs.

## Voyage : une feuille plus facile à monter et descendre, retour E-59

**Publier Firebase : non.**
1. Sur un voyage avec la carte : poser le doigt n'importe où sur toute la largeur du haut de la feuille (pas seulement la petite barre) et glisser d'un petit centimètre vers le haut : la feuille monte d'un cran ; vers le bas : elle descend d'un cran.
2. Un geste rapide, même court, suffit aussi. La feuille se cale toujours sur une des trois hauteurs (bas, milieu, plein écran).
3. Toucher le haut de la feuille sans glisser : bas → milieu → plein écran ; en plein écran, le toucher la remet au milieu. La flèche ↓ en haut à gauche aussi.
4. Feuille au milieu, liste tout en haut : glisser vers le bas au milieu de la liste fait descendre la feuille. Liste défilée : elle défile d'abord, puis la feuille descend au geste suivant.
5. Feuille au milieu : toucher la carte hors des ronds fait descendre la feuille d'un cran. Toucher un rond ouvre toujours son étape.
6. Même chose sur « Voyages » (globe) et sur la page d'une destination.

## Voyage : départ et arrivée d'un trajet en deux champs, retour E-64

**Publier Firebase : non.**
1. Dans un voyage, « + » puis « Transport » : sous « Où ? », deux champs l'un sous l'autre, « Départ de » (exemple gris « Paris ») puis « Arrivée à » (exemple « Bordeaux »), et l'aide « Les deux villes du trajet. ».
2. Les champs vides ont un bord crème, pas rouge. Toucher un champ : bord bleu foncé. Le rouge n'apparaît qu'après « Ajouter » avec les deux champs vides (« Indique le lieu. »).
3. Taper « toulouse » puis « camilles », ajouter : l'étape s'appelle « Toulouse → Camilles » dans le trajet. La rouvrir : « Toulouse » et « Camilles » reviennent chacun dans son champ.
4. Une ville seule suffit : « Départ de » rempli et « Arrivée à » vide, l'étape s'enregistre avec ce seul nom.
5. Une ancienne étape avec un seul lieu : il s'affiche dans « Départ de ».
6. Les quatre tuiles Vol, Train, Bus, Voiture tiennent sur une seule ligne, bord crème, la tuile choisie avec un bord foncé épais. En très grand texte : deux par ligne.
7. « + » puis « Destination » : un seul champ « Lieu » (exemple « Nom du lieu »).
8. Toucher un champ pour que le clavier monte : la feuille prend tout l'écran avec UNE seule en-tête (rond retour, titre, « ? »), sans poignée à flèche au-dessus. Retour : la feuille redescend, puis un second retour quitte.
9. Avec un voyage au nom long, le bandeau « Dans le voyage · … » s'affiche en entier, sur deux lignes si besoin.

## Voyage : un voyage qui s'ouvre tout de suite, et un globe qui tourne avant de plonger, retours E-60 et E-61

**Publier Firebase : non.**
1. Sur « Voyages », toucher un point du globe ou un voyage de la liste : l'écran du voyage s'ouvre en moins d'une demi-seconde (le globe commence à voler vers lui, puis le voyage le recouvre).
2. À l'ouverture d'un voyage : la feuille et le titre sont là tout de suite ; derrière, le globe entier tourne d'environ un demi-tour vers le voyage (vite, puis plus doucement), puis plonge sur les étapes ; le tout en 6 s environ.
3. Toucher la carte pendant ce mouvement : il s'arrête là où il est.
4. Pour les chiffres (Logcat, filtre « TripOpen ») : « écran : n ms après le toucher » puis « carte : n ms après le toucher ».

## Voyages : le globe répond au doigt, plus de fausse alerte « imagerie absente », photo cherchée plus loin (E-69, retours du 24/11 23 h 56)

**Publier Firebase : non.**
1. Ouvrir « Voyages » : le globe satellite s'affiche. Glisser le doigt sur le globe (au-dessus de la feuille) : il tourne sous le doigt, puis reprend sa rotation après une pause.
2. Toucher le point d'un voyage sur le globe : le voyage s'ouvre.
3. Admin : appui long sur le globe : un message « Globe : variante B » s'affiche et le globe change tout de suite. Encore deux appuis longs : C (Standard Satellite), puis A. Ça marche aussi sur la Terre dessinée.
4. Dès l'ouverture, avant les images satellite : le globe est une Terre dessinée (terres beiges, mers bleues), plus jamais noir ; les images la recouvrent en quelques secondes. Ensuite le globe reste en satellite, il ne passe pas sur la Terre dessinée, et « Plantages » n'a pas de ligne « globe : imagerie absente ».
5. Sans réseau dès l'ouverture : au bout de 8 s, Terre dessinée, et la ligne « globe : imagerie absente 8 s (0 sources), Terre dessinée ».
6. Une destination dont le nom exact n'a pas de page Wikipédia (« Samoure, Charente », un camping…) : la photo vient du nom avant la virgule, sinon de la recherche Wikipédia, sinon d'une page à moins de 10 km. « Plantages » ne montre plus « refusé 404 ».
7. Si aucune photo n'est trouvée : une ligne « Photo du lieu : aucune photo : nom, recherche, Wikidata, 10 à 40 km » (ou « lieu sans position »), sans le nom du lieu.

## Voyages : l'avatar en haut à droite, retour E-62

**Publier Firebase : non.**
1. Ouvrir « Voyages » : en haut à droite, de droite à gauche, l'avatar de l'admin (le même rond que sur les autres onglets), le « ? », puis le carnet.
2. Toucher l'avatar : le panneau du compte s'ouvre (Mon profil, Apparence, Notifications, Aide…), comme depuis l'accueil. Le fermer : on reste sur « Voyages ».
3. Sur un petit téléphone ou avec un grand texte (Réglages Android, taille de police maximale) : le titre « Voyages » se coupe avec « … » ; les trois ronds gardent leur taille.
4. TalkBack sur l'avatar : il annonce l'ouverture du compte.
5. Les écrans « Nouveau voyage » et le carnet n'ont pas d'avatar (seule la liste en a un).

## Voyage : le temps d'ouverture écrit une fois par toucher (notes C de la 605)

**Publier Firebase : non.**
1. Avec le journal Android filtré sur « TripOpen » : toucher un voyage. Une ligne « écran : … ms » puis une ligne « carte : … ms ».
2. Changer le style de la carte du voyage (Satellite ↔ Rues) : aucune nouvelle ligne « carte ».
3. Revenir, toucher un autre voyage : de nouveau une ligne « écran » et une ligne « carte ».

## Voyages : un globe aux couleurs plus soutenues, et le relief en variante B (retours du 25/11 matin)

**Publier Firebase : non.**
1. Ouvrir « Voyages » (variante A) : les continents sont plus colorés qu'avant, forêts plus vertes, déserts plus chauds, océans plus profonds ; pas d'ombrage des montagnes.
2. Admin : appui long sur le globe : « Globe : variante B. ». Les mêmes couleurs, et les grandes chaînes de montagnes ombrées (Alpes, Andes, Himalaya), visibles sans zoomer.
3. Encore un appui long : C, Standard Satellite comme avant, sans changement de couleur.
4. Encore un : retour à A. Le choix reste au prochain lancement.
5. Zoom (retour du 25/11, 7 h 05) : deux doigts écartés sur le globe le rapprochent, jusqu'à une vallée ; un double toucher rapproche d'un cran. Une fois rapproché, le globe ne tourne plus tout seul : on le promène au doigt.
6. En zoomant sur des montagnes (Alpes, Pyrénées) : le relief se dresse en 3D, incliner avec deux doigts vers le haut le montre mieux.
7. Rapproché, les points des voyages restent touchables et ouvrent leur voyage. Monter ou baisser la feuille remet le globe entier.
8. Deux doigts rapprochés : retour au globe entier, et il reprend sa rotation 3 s après.

## Voyages : un seul globe, la variante C choisie par l'admin (25/11, 7 h 50)

**Publier Firebase : non.**
1. Ouvrir « Voyages » : le globe est en Standard Satellite (variante C), sans écritures, avec les points des voyages.
2. Appui long sur le globe : rien ne se passe, plus de message « Globe : variante … ».
3. Sur un téléphone qui gardait A ou B : le globe est en C dès l'ouverture.
4. Le zoom reste : deux doigts écartés pour s'approcher, le globe se promène au doigt, le relief se dresse en 3D sur les montagnes en gros plan ; deux doigts rapprochés pour revenir au globe entier.
5. Toucher le point d'un voyage, de loin ou en gros plan : le voyage s'ouvre.

## Voyage : le « + » d'un transport sur sa propre ligne, au-dessus (retour du 25/11 soir)

**Publier Firebase : non.**
1. Ouvrir un voyage avec un transport (« Voiture · … ») : le « + » n'est plus à gauche du transport, il est sur sa propre ligne, juste au-dessus, entre l'étape d'avant et le transport.
2. Le transport commence au même retrait que les autres blocs, aligné sous le « + ».
3. Toucher ce « + » : le menu d'ajout s'ouvre ; ce qui est ajouté se place avant le transport.
4. Deux transports qui se suivent : chacun a son « + » au-dessus de lui.
5. Les « + » après une destination ne changent pas.

## Voyage : photo d'une destination par OpenStreetMap et Wikidata (DEV-1, 25/11)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Une destination placée sur la carte, dont le nom n'a pas de page Wikipédia en français (un village à l'étranger, une petite île) : la photo vient maintenant de l'élément Wikidata du village ou du site d'OpenStreetMap à cet endroit, avec son auteur et sa licence en crédit.
2. Une destination qui avait déjà une photo par Wikipédia : la même photo qu'avant.
3. Si rien n'est trouvé : la photo d'une page à moins de 10 km, sinon le dessin, comme avant. « Plantages » ne montre rien pour ce cas.

## Voyage : photo de la vignette cherchée jusqu'à 40 km (demande du 25/11 soir)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Un voyage dont la vignette restait dessinée (une destination isolée : campagne, montagne, petite île) : ouvrir « Voyages ». Le dessin s'affiche d'abord, puis, quelques secondes plus tard, la photo d'une ville ou d'un village à moins de 20 km, sinon 30, sinon 40, avec son auteur en crédit.
2. Revenir sur « Voyages » sans quitter l'appli : la photo revient tout de suite, sans nouvelle attente.
3. Une destination au milieu de nulle part (plus de 40 km de tout village connu) : le dessin reste, comme avant, et rien dans « Plantages ».


## Photos des lieux : plus de « Plantage » sans réseau (retour du 25/11 soir)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Mettre le téléphone en mode avion, ouvrir « Voyages » puis un voyage : les vignettes montrent le dessin, comme avant.
2. Relancer l'appli avec le réseau : « Administration > Plantages » ne montre aucune ligne « Photo du lieu : UnknownHostException ».
3. Un vrai refus du site (429, 403) reste signalé comme avant.

## Voyage : le globe tourne même sans aucun voyage (retour du 25/11 soir)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Un compte sans aucun voyage (ni à venir, ni passé) : ouvrir « Voyages ». Le globe tourne en haut, sans point ; la feuille dessous dit « Aucun voyage prévu pour l'instant… », et « Nouveau voyage » reste en bas à droite.
2. La feuille se tire en haut et en bas comme d'habitude ; « Anim » arrête et relance la rotation.
3. Économie de batterie ou TalkBack : le dessin du chemin, comme avant.

## Voyage : les dates de début et de fin sur la carte du prochain voyage (demande du 25/11 soir)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Ouvrir « Voyages », onglet « À venir » : sous le nom du prochain voyage, une ligne « Du 11 au 16 avril 2027 » (premier et dernier jour), puis le mois, les jours et les kilomètres comme avant.
2. Un voyage sur deux mois : « Du 28 mars au 2 avril 2027 ». Sur deux années : « Du 30 décembre 2026 au 3 janvier 2027 ».
3. Un voyage d'un seul jour : « Le 11 avril 2027 ».
4. Un nom de voyage sur deux lignes : la carte est un peu plus haute, rien n'est coupé.

## Voyage : le calendrier des dates se ferme au dernier jour, sans jour passé (retours du 25/11 soir)

**Publier Firebase : non.** Seulement « APK de publication ».
1. « Nouveau voyage », toucher les dates : le calendrier commence au mois en cours ; les jours avant aujourd'hui sont pâles et ne réagissent pas.
2. Toucher le premier jour puis le dernier : la bande des jours s'affiche un court instant, puis l'écran se ferme tout seul avec les deux dates remplies.
3. Le même jour deux fois : un voyage d'un jour, l'écran se ferme aussi.
4. « Enregistrer » est maintenant en haut à droite, à côté du titre : il reste visible sur tous les téléphones (en bas, il passait sous la barre de gestes).
5. « Effacer les dates » en bas efface et laisse l'écran ouvert.
6. Modifier un voyage déjà daté dans le passé : ses jours restent touchables à partir de son premier jour.
7. « Départ » d'une destination dans un voyage : seuls les jours après l'arrivée sont touchables, et toucher le jour de départ ferme l'écran.

## Voyage : crédits des photos repliés en bas du voyage (retour du 25/11 soir)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Dans « Voyages », la carte du prochain voyage : plus de ligne « Photo : … » sur l'image.
2. Ouvrir le voyage : plus de crédit sur la grande photo non plus.
3. Tout en bas du voyage, sous les photos : « Crédits des photos », replié. Le toucher : « Nom du lieu : auteur, licence, Wikimedia Commons » pour chaque photo ; le toucher encore le replie.
4. Un voyage sans photo trouvée (dessin seul) : pas de rubrique « Crédits des photos ».

## Voyage : le temps de route en voiture et en bus (retour du 25/11 soir)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Un voyage avec deux destinations et une « Voiture » entre elles : sur la frise, la ligne de la voiture montre d'abord « ≈ … km à vol d'oiseau », puis, une seconde après, « 4 h 35 de route · 452 km » (trajet le plus rapide, autoroutes comprises).
2. Même chose pour un « Bus ».
3. Un « Vol » ou un « Train » : toujours « ≈ … km à vol d'oiseau ».
4. Mode avion : la voiture garde le vol d'oiseau, sans erreur.

## Voyage : le lieu choisi à la création devient la première destination (retours du 25/11 soir)

**Publier Firebase : non.** Seulement « APK de publication ».
1. « Nouveau voyage » : choisir un lieu dans « Où allez-vous ? », puis les dates, puis « Enregistrer ».
2. Le voyage s'ouvre directement ; l'ancien écran « Nouvel élément » (Vol, Train, Bus…) n'apparaît plus.
3. Sur la frise, le lieu choisi est la première destination, du premier au dernier jour ; ses nuits se règlent avec − et +.
4. Dans « Voyages », la carte du voyage montre la photo et les kilomètres de ce lieu.
5. Créer un voyage en tapant juste un nom (« Taper un nom ») : le voyage s'ouvre sans destination, comme avant.

## Voyage : toutes les feuilles à trois hauteurs s'ouvrent au milieu (retour du 25/11 soir)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Ouvrir, sur un voyage qui a des étapes placées : « Modifier » le voyage, une étape (ex. une voiture), Valise, Documents, Phrases, Sécurité, Monnaie, Comptes, un lieu, le mot de l'étape. Chaque écran s'ouvre avec la feuille à mi-hauteur, la carte au-dessus.
2. « Modifier » le voyage : la feuille monte un instant en haut puis redescend au milieu (plus en bas).
3. « Voyages » et la page d'un voyage s'ouvrent toujours au milieu, comme avant.
4. Tirer la feuille en bas ou en haut marche comme avant ; le clavier la monte toujours en haut.

## Voyage : le texte d'« Enrichir avec une IA » demande d'abord une confirmation (retour du 25/11 soir)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Dans un voyage, « Enrichir avec une IA », copier le texte : sous « Règles de la réponse », on lit « Demande confirmation des étapes proposées », « Je peux te challenger dans tes propositions » et « Lorsque je valide, propose un objet JSON valide… dans un bloc prévu à copier… ».
2. Le coller dans une IA : elle propose les étapes et attend la validation ; après « Je valide », elle donne le JSON dans un bloc avec un bouton copier.
3. Coller ce JSON dans Familia : il est lu comme avant (le bloc de code autour est ignoré).

## Voyage : une seule photo par destination, jamais un montage (demande du 25/11 soir)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Ajouter une destination dans une grande ville dont la page Wikipédia montre un montage (par exemple Ajaccio, Toulouse ou Nice) : la vignette montre une seule photo, pas trois ou quatre photos collées.
2. Si aucune autre photo n'existe, le dessin habituel remplace la photo, sans erreur.
3. Les destinations qui avaient déjà une vraie photo la gardent.
4. Dans un voyage avec un trajet en voiture puis une destination, le diaporama de la grande photo ne montre que les destinations : jamais le lieu de départ du trajet. Dans la liste des voyages, la photo du prochain voyage est celle de sa première destination.

## Voyage : « Autre photo » change la photo d'une destination pour toute la famille (demande du 25/11 soir)

**Publier Firebase : oui** (nouvelles règles `trips/{tripId}/covers`), puis « APK de publication ».
1. Ouvrir un voyage dont on est participant : sur la grande photo, en haut à droite, un rond avec une flèche qui tourne (« Autre photo pour Samoure » avec TalkBack).
2. Un appui : le défilement s'arrête sur cette destination et, après un court instant, une autre photo prise près d'elle la remplace. Chaque appui donne la suivante, puis on revient à la première.
3. Sur un autre téléphone de la famille, le même voyage montre la même photo, et la carte du voyage dans « Voyages » aussi (si c'est la première destination).
4. « Crédits des photos » en bas du voyage donne l'auteur de la nouvelle photo.
5. Quelqu'un qui suit le voyage sans y participer ne voit pas le bouton.
6. En mode avion, l'appui affiche « La photo n'a pas pu être changée » ou « Pas d'autre photo près de… », sans plantage ; la photo d'avant reste.
7. Une destination sans point sur la carte n'a pas le bouton.

## Voyage : les photos en hauteur reviennent (retour du 25/11, « les photos ne chargent plus »)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Ouvrir un voyage dont la grande photo montrait le dessin depuis la version précédente (par exemple une destination au bord de mer) : une photo revient, même si elle est plus haute que large (un phare, une église).
2. Un montage de plusieurs photos reste écarté.

## Voyage : un voyage sans séjour retrouve ses photos (retour du 25/11, « les photos ne chargent plus »)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Ouvrir un ancien voyage qui n'a que des vols, des trajets ou des activités, sans destination : la grande photo montre le lieu d'arrivée des trajets et les activités, jamais un lieu de départ.
2. Dans la liste des voyages, sa tuile montre la photo du premier de ces lieux.
3. Un voyage avec des destinations ne montre toujours que ses destinations.

## Voyage : le jour d'un resto ou d'un spot, les nuits d'un hébergement (récit 122, partie 1)

**Publier Firebase : oui** (règles), puis « APK de publication ».
1. Dans un voyage, ouvrir un restaurant ou un spot d'une destination de plusieurs nuits : une tuile « Jour » montre « Pas encore de jour (à caser) ».
2. Toucher « Changer » : la feuille « Quel jour pour « … » ? » montre une case par jour du séjour, trois par ligne, et « Pas encore de jour (à caser) ». Choisir un jour, la tuile le montre (« Lun. 12 avril · J2 »), « Enregistrer ».
3. Rouvrir le lieu : le jour est gardé. Le remettre « à caser » et enregistrer.
4. Ouvrir un hébergement : la tuile « Nuits » montre « 5 nuits, dim. 11 → ven. 16 » (tout le séjour). « Changer » : choisir l'arrivée puis le matin du départ ; « Tout le séjour » revient au séjour entier.
5. Un membre qui suit le voyage sans y participer lit le jour et les nuits, sans bouton.
6. Le rangement par jour sous la destination viendra dans la partie 2.

## Voyage : l'étape se range par jour (récit 122, partie 2, DESIGN-GAZETTE-1 A)

**Publier Firebase : non** pour cette PR (les règles des jours sont arrivées avec la partie 1), puis « APK de publication ».
1. Ouvrir une destination de plusieurs nuits qui a un hébergement, des restaurants et des spots : l'hébergement est en haut dans une tuile crème (« Hébergement · 5 nuits, dim. 11 → ven. 16 »), puis une section par jour (« Lun. 12 avril · J2 ») avec ses lieux triés par heure, puis « À caser » en jaune pointillé.
2. Les lieux saisis avant cette version sont tous dans « À caser ». « Choisir le jour » ouvre la feuille des jours ; un jour choisi range le lieu sous ce jour, chez tout le monde. « Pas encore de jour (à caser) » le remet en bas.
3. « ＋ Ajouter » d'un jour propose Restaurant ou Spot ; la page du lieu s'ouvre avec ce jour rempli. « ＋ Hébergement » ajoute un hébergement.
4. Un jour sans rien : « Rien de prévu, journée libre ».
5. Dans « Le trajet », sous la carte de la destination : l'hébergement, seulement les jours qui ont quelque chose, et « À caser » ; pas de jours vides ni de « ＋ Ajouter ».
6. Raccourcir l'étape d'une nuit (−) : les lieux du jour supprimé repassent dans « À caser ».
7. Quelqu'un qui suit sans participer voit les jours, sans « ＋ Ajouter » ni « Choisir le jour ».

## Carnet de baroudeur : un voyage de plusieurs destinations ajoutées à la main compte pour un (retour du 26/11)

**Publier Firebase : non.** Seulement « APK de publication ».
1. Dans le carnet, ajouter à la main trois destinations qui se suivent (ex. le 1er juin pour 2 jours, le 3 juin pour 1 jour, le 4 juin pour 3 jours) : « Voyages » augmente de 1, pas de 3 ; « Jours sur la route » compte du 1er au 6 juin, soit 6.
2. Une destination ajoutée avec un jour d'écart ou plus compte comme un autre voyage.
3. Les destinations restent chacune sur la carte et dans « destinations ».

## Carnet de baroudeur : « Ajouter un voyage » avec plusieurs lieux (récit 123)

**Publier Firebase : oui** (les règles acceptent `tripId` et `tripName`), puis « APK de publication ».
1. Carnet de baroudeur, « Ajouter un voyage » : nom facultatif (« Le tour des îles »), « Départ » (une date passée), « Lieux visités » avec le lieu 1.
2. Chercher et choisir un lieu : la carte montre « 6 sept. → 9 sept. » et « − 3 j + ». « ＋ Ajouter un autre lieu » ajoute le lieu 2, qui commence le jour où le lieu 1 se termine. Changer les jours du lieu 1 décale les dates du lieu 2.
3. Le bouton est grisé tant qu'un lieu n'est pas choisi ou que le départ manque ; ensuite, il affiche « Ajouter au carnet · 8 jours ».
4. Après l'ajout : « Au compteur » donne 1 voyage de plus, les jours du voyage et toutes ses destinations ; le planisphère a un point par lieu.
5. « Ajoutés à la main » : « Le tour des îles », « sept. 2025 · 8 j · 3 lieux », puis les lieux avec leurs jours. « Retirer » demande confirmation, puis retire tout le voyage.
6. Un voyage à un seul lieu sans nom s'ajoute comme avant.
7. Les anciennes destinations dont les dates se suivent apparaissent regroupées en un seul voyage, sans rien refaire.

## Carnet de baroudeur : « Modifier le voyage » (demande du 26/11)

**Publier Firebase : non** (les règles ne changent pas : les lieux sont remplacés, jamais modifiés).
1. Carnet de baroudeur, « Ajoutés à la main » : chaque voyage a un crayon à côté de « Retirer ». Toucher la ligne ou le crayon ouvre « Modifier le voyage », déjà rempli : nom, départ, lieux numérotés avec leurs jours.
2. Changer le nom du voyage, le départ, les jours d'un lieu : les dates des lieux suivants se décalent, le bouton affiche « Enregistrer · N jours ».
3. Corriger le nom d'un lieu dans « Nom du lieu » (par exemple « Samoure 281 00 » en « Samoure »).
4. Faire glisser un lieu par sa poignée ⠿ au-dessus ou au-dessous d'un autre : les numéros et les dates suivent. Avec TalkBack, la poignée propose « Monter » et « Descendre ».
5. « ＋ Ajouter un autre lieu » ajoute un lieu ; la croix ✕ retire un lieu ; sur le dernier lieu, elle demande s'il faut retirer le voyage.
6. « Enregistrer » : la feuille se ferme, « … modifié » s'affiche, et les compteurs, les pays et le planisphère suivent. Un groupe d'anciennes destinations modifié devient un seul voyage enregistré.
7. « Annuler » ferme sans rien changer. « Retirer ce voyage », en rouge, demande confirmation puis retire tout le voyage.
8. « Voir comme » : ni crayon, ni ligne à toucher.

## Voyages : la photo d'après le nom du voyage (récit 124)

**Publier Firebase : oui** (« Autre photo » peut se ranger sous `_trip`, la photo du nom du voyage), puis « APK de publication ».
1. Créer (ou renommer) un voyage « Les Cyclades » avec une destination « Naxos ». La grande photo montre d'abord les Cyclades (l'étiquette dit « Cyclades »), puis Naxos. La tuile de la liste des voyages montre la photo des Cyclades.
2. « Voyage aux Cyclades 2026 », « Week-end à Rome », « Vacances en Bretagne été 2027 » trouvent aussi le lieu (les mots autour du nom sont laissés de côté).
3. Un nom qui n'est pas un lieu sûr (« Vacances de Mamie », « Printemps ») : rien ne change, la photo est celle de la première destination, sinon le dessin.
4. Sur la photo des Cyclades, « Autre photo » propose les autres photos autour des Cyclades ; sur Naxos, celles autour de Naxos. La tuile de la liste suit le choix.
5. Renommer ensuite le voyage « Printemps » : la photo choisie à la main reste en premier, sous le nom du voyage, sans « Autre photo ».
6. « Crédits des photos », en bas du voyage, cite aussi la photo du nom.

## Voyages : envoyer sa propre photo de couverture (récit 124 b)

**Publier Firebase : oui** (règles Firestore et Storage, et la fonction qui retire les partages d'un membre), puis « APK de publication ».
1. Avec le créateur du voyage (ou l'admin principal, ou un chef de famille qui part) : sur la première photo du voyage, le bouton ⟳ ouvre « Photo du voyage » : « Autre photo », « Choisir dans la galerie ».
2. « Choisir dans la galerie », prendre une photo : elle devient la première photo du voyage et la tuile de la liste, pour tous ceux qui suivent le voyage (voyage surprise compris, jamais pour celui à qui il est caché). « Crédits des photos » dit « Photo de » et le prénom.
3. Rouvrir « Photo du voyage » : « Retirer la photo envoyée » revient à la photo trouvée (celle du nom, ou celle choisie avec « Autre photo », sinon la première destination). En choisir une autre la remplace.
4. Avec un participant qui n'est pas chef de famille : le bouton ⟳ fait seulement « Autre photo », comme avant. Un membre qui ne part pas ne voit pas le bouton.
5. Sans réseau : « La photo n'a pas pu être envoyée. Réessaie avec du réseau. », rien ne change.

## Voyages : une seule photo en haut du voyage (demande du 29/11 soir)

**Publier Firebase : non.**
1. Ouvrir un voyage à plusieurs destinations (« Les Cyclades ») : en haut, une seule photo, sans points ni bouton pause, qui ne défile plus.
2. C'est la même que sur la tuile de la liste des voyages : la photo envoyée avec « Choisir dans la galerie » si elle existe, sinon celle trouvée d'après le nom du voyage, sinon celle de la première destination.
3. ⟳ reste : « Autre photo » pour les participants, « Photo du voyage » (« Autre photo », « Choisir dans la galerie », « Retirer la photo envoyée ») pour le créateur, l'admin et un chef de famille qui part.
4. « Crédits des photos », en bas, ne cite plus que cette photo.

## Voyages, « Souvenirs » : un voyage du carnet = un souvenir (retour du 29/11)

**Publier Firebase : non.**
1. Ajouter au carnet de baroudeur un voyage de 3 lieux (« Ajouter un voyage »), puis ouvrir Voyages, onglet « Souvenirs ».
2. Une seule carte pour ce voyage : drapeau du premier lieu, nom du voyage (sinon le premier lieu), « Septembre 2026 · 6 jours », puis ses lieux avec leurs jours (« Samoure · 3 j, Camilles · 2 j, Noé · 1 j »), et « Ajouté à la main ». Toucher la carte ouvre le carnet.
3. Le compteur « Souvenirs (N) » compte ce voyage une fois. Les anciennes destinations dont les dates se suivent forment aussi une seule carte, comme dans le carnet.

## Carnet de baroudeur : présentation soignée des voyages ajoutés (demande du 29/11)

**Publier Firebase : non.** Maquette : `design/voyages/carnet-presentation-voyage.png`.
1. Dans « Ajoutés à la main », chaque voyage est une carte crème. Elle montre le drapeau dans un rond, le nom en gras, puis « sept. 2026 · 8 jours · 7 lieux » sur une seule ligne, et le crayon dans un rond à droite. Il n'y a plus de « Retirer » rouge dans la liste.
2. « avec … » s'affiche avec une pastille d'initiale à la couleur du membre.
3. Les lieux forment une frise de points reliés, pleins pour le premier et le dernier. La durée est dans une pastille « 2 j » à droite. Un nom comme « Samoure 281 00 » s'affiche sans le code postal.
4. Un voyage de plus de 3 lieux est replié sur ses 3 premiers. « Voir les N lieux » le déplie, puis « Réduire » le replie. Un voyage de 1 à 3 lieux n'a pas ce bouton.
5. Toucher la carte ou le crayon ouvre « Modifier le voyage ». Pour retirer le voyage, utiliser « Retirer ce voyage » en bas de cette feuille.
6. Un voyage partagé par un autre membre n'a pas de crayon : une croix propose de le retirer de son carnet, après confirmation.
7. « Voir comme » : ni crayon ni croix.

## Carnet de baroudeur : les km d'un voyage ajouté à la main (retour du 29/11)

**Publier Firebase : non.**
1. Le carnet a un voyage ajouté à la main avec plusieurs lieux. Dans « Au compteur », « km parcourus » additionne les distances à vol d'oiseau d'un lieu au suivant, dans l'ordre du voyage. Le nombre de tours de la Terre et le trophée « 10 000 km » en tiennent compte.
2. Un voyage d'un seul lieu ajouté à la main ne compte aucun km.
3. Sous le compteur, une phrase explique que les km d'un voyage ajouté à la main vont d'un lieu à l'autre et que les photos viennent des voyages de l'appli. Elle n'apparaît que si le carnet a un voyage ajouté à la main.

## Voyages, « À venir » : les voyages de « Ensuite » en grande carte (retour du 29/11)

**Publier Firebase : non.**
1. Avoir au moins trois voyages à venir. Ouvrir Voyages, onglet « À venir ».
2. Le prochain voyage est en haut, en grande carte photo, comme avant.
3. Sous « Ensuite », chaque autre voyage a la même grande carte, l'un sous l'autre : photo du lieu (ou paysage dessiné), pastille « Voyage programmé », « Dans N nuits », titre, dates, et mois, jours et km. Toucher une carte ouvre le voyage.
4. Un voyage en cours en même temps qu'un autre reste en ligne sous « En ce moment ».

## Voyage, « Le trajet » : la phrase des nuits seulement quand elle est vraie (retour du 29/11)

**Publier Firebase : non.**
1. Ouvrir un voyage dont toutes les nuits sont prises, jusqu'au retour, avec 4 destinations. Le « + » de chaque destination est grisé. Sous les trois premières, aucune phrase n'apparaît.
2. Sous la dernière destination seulement : « Dernière étape : pour une nuit de plus, recule la date de retour. »
3. Ouvrir la page d'une destination du milieu et choisir un départ trop tard : « Toutes les nuits sont prises : enlève-en une ailleurs. » Pour la dernière destination, c'est la phrase de l'étape 2.
4. Retirer une nuit à une destination : le « + » des autres redevient actif, et la phrase disparaît.

## Voyages, « Souvenirs » : un voyage du carnet a la carte du carnet (retour du 29/11)

**Publier Firebase : non.**
1. Avoir un voyage de plusieurs lieux ajouté à la main dans le carnet de baroudeur, puis ouvrir Voyages, onglet « Souvenirs ».
2. Le voyage prend toute la largeur, avec la même carte que dans le carnet : fond crème bordé, drapeau dans un rond blanc, titre, « sept. 2026 · 8 jours · 3 lieux », frise des lieux repliée à 3 avec « Voir les N lieux ». Il n'a ni crayon ni croix.
3. Toucher la carte ouvre le carnet. « Voir les N lieux » déplie la frise sans ouvrir le carnet.
4. Les voyages de l'appli restent deux par ligne, au-dessus et en dessous, dans l'ordre des dates.

## Voyages, Croisière et Road trip : navire, Bateau, « À bord » et km entre arrêts (récit 125)

**Publier Firebase : oui** (champ `shipName` du voyage, type d'étape `boat` dans les règles, rappel de départ du bateau dans les fonctions), fait par la publication automatique après la fusion.
1. Voyages, « + » : choisir 🛳️ Croisière dans « Type de voyage ». Le champ « Nom du navire (facultatif) » apparaît dessous. Le remplir (« Belle Étoile »), créer le voyage.
2. Dans « Le trajet », ajouter un transport avec le « + » : le type proposé est « Bateau » (nouveau choix, aussi dans la liste des transports). Ajouter deux escales : sous chacune, une tuile crème « À bord · Belle Étoile » avec ses nuits, tant qu'aucun hébergement n'y est ajouté. La page de l'escale la montre aussi.
3. Modifier le voyage, passer en 🚐 Road trip : le nom du navire disparaît, l'enregistrement passe. Le transport proposé par le « + » redevient « Voiture ».
4. Road trip avec deux arrêts placés sur la carte et sans transport entre eux : « 🚗 105 km » s'affiche entre les deux. Le total compte dans « km parcourus » du carnet de baroudeur.
5. Repasser en Classique : plus de « À bord » ni de km entre arrêts.
6. Dans n'importe quel voyage, « Quel type d'étape ? » propose Vol, Train, Bus, Voiture et Bateau : trois tuiles puis deux, de la même taille (deux par ligne en grand texte).
7. Une étape Bateau avec une heure de départ envoie le rappel du départ, comme un vol (voir « Voyages : le rappel du départ »).

## Voyages : le rappel du départ (récit 112, AUDIT-31)

**Publier Firebase : oui** (les heures et le texte), puis « APK de publication » (toucher la notification ouvre le trajet ; avant cette version, elle ouvre le voyage). Il faut un voyage à venir dont tu fais partie, et ses transports.

1. Ajoute un vol « Nantes → Lisbonne » demain à 14 h 10, avec « AF 1234 » dans la note. **Attendu :** à 19 h (ou dans la demi-heure si tu l'ajoutes plus tard, même après 22 h), « Demain : vol AF 1234 à 14 h 10 », et dessous « Nantes → Lisbonne · (nom du voyage) ».
2. Le jour du vol. **Attendu :** à 11 h (3 h avant, à la demi-heure d'avant : 14 h 40 donne 11 h 30), « Aujourd'hui : vol AF 1234 à 14 h 10 ». Un vol à 9 h ou 9 h 20 sonne à 6 h, jamais avant ; un vol avant 9 h n'a que le rappel de la veille. Sans heure de départ : 7 h.
3. Le dernier jour du voyage, ou un trajet qui revient à la ville du premier départ sans rien après. **Attendu :** « Demain, retour : vol AF 1235 à 18 h 05 ».
4. Une note sans numéro sûr (« Siège 12A », « Airbus A320 »). **Attendu :** « Demain : vol à 14 h 10 ».
5. Touche la notification, appli ouverte puis fermée. **Attendu :** le voyage s'ouvre avec la feuille du trajet par-dessus (les villes, le départ, l'arrivée, la note) ; la fermer laisse sur la page du voyage. Un trajet supprimé entre-temps : la page du voyage seule.
6. Mes notifications, « Voyages » éteint. **Attendu :** aucun rappel du départ.
7. Un retour depuis un autre fuseau : 19 h la veille et 3 h avant sont à l'heure du lieu de départ.

## Voyages : la photo principale seulement ajoutée à la main (demande du 29/11 soir)

**Publier Firebase : oui** (les règles n'acceptent plus que la photo ajoutée à la main), puis « APK de publication ».
1. Un voyage sans photo ajoutée : en haut du voyage et sur sa tuile dans la liste, le paysage dessiné, jamais une photo trouvée sur internet (même pour « Les Cyclades »).
2. Avec le créateur, l'admin ou un chef de famille qui part : le bouton photo, en haut à droite, ouvre « Photo du voyage » : « Choisir dans la galerie », puis « Retirer la photo envoyée » une fois qu'il y en a une. La photo s'affiche en haut et sur la tuile pour tous ceux qui suivent le voyage.
3. Avec un autre participant : pas de bouton. « Autre photo » et « Crédits des photos » ont disparu.
4. Les photos des lieux (tuiles des destinations dans « Le trajet », pages des lieux) gardent leur photo trouvée.

## Voyages, « Ensuite » : correctif de compilation (29/11)

**Publier Firebase : non.**
1. Rien de neuf à l'écran : l'appli se construit de nouveau. Sous « Ensuite », chaque voyage a toujours la grande carte du premier, avec sa photo ajoutée à la main ou son paysage dessiné.

## Capsule temporelle, refonte 1 : liste, enveloppe du jour J, capsule scellée, carte de gazette (récit 132)

**Publier Firebase : non.** Aucune donnée ni règle nouvelle. L'état « À lire » est gardé sur le téléphone : une capsule ouverte sur un téléphone reste « à lire » sur un autre.
1. Tout Familia, « Capsule » : fond photo du thème, cartes en verre crème, « ＋ Nouvelle capsule » flottant en bas à droite. Sans capsule : le sablier et « Écris à la famille de demain ».
2. Avec une capsule reçue le jour même : elle est en tête, sous « À lire », rond pêche 💌, « Ouverte aujourd'hui · pour toi » et « ✨ Nouvelle ».
3. La toucher : une enveloppe fermée, « Une capsule pour toi », « De Camille · écrite le … ». « Ouvrir la capsule » montre « 📬 De Camille », « Écrite le … · ouverte aujourd'hui », le message sur une feuille claire et les photos en sépia léger. Toucher une photo l'ouvre en plein écran.
4. Revenir : la capsule est passée dans « Déjà ouvertes » (rond bleu 📬). La rouvrir montre directement la feuille, sans enveloppe.
5. Sous « Mes capsules scellées » (rond jaune 🔏, rappel « toi seul peux les lire ») : la première ligne de son message, « S'ouvre le … · pour Noé ». L'ouvrir : « 🔏 Scellée jusqu'au … », « Pour Noé · de toi », le bandeau jaune « Encore scellée… », « ✍️ Ton message », puis « Supprimer la capsule » en rouge. Il demande confirmation ; « Garder » ne supprime rien.
6. Accueil, le jour où une capsule s'ouvre pour soi : une carte pêche « Capsule temporelle », « La capsule de Camille s'ouvre aujourd'hui », « Écrite il y a N mois · pour toi » et « Ouvrir ». Le lendemain, la carte n'est plus dans le fil : la capsule reste dans « Capsules temporelles ».
7. En grand texte (200 %) : l'enveloppe, la liste et les boutons restent lisibles, tous de 56 dp au moins.

## Capsule temporelle, refonte 2 : écrire en deux temps, confirmer avant de sceller (récit 132)

**Publier Firebase : non.** Les règles du récit 39 ne changent pas : un mois à cinq ans, 4000 caractères, 3 photos.
1. Capsules, « ＋ Nouvelle capsule » : fond photo du thème, « Étape 1 sur 2 », puis « ✍️ Ton message » (texte, compteur, photos) et « Pour qui ? » par foyer.
2. « Suivant : le jour » sans message ni destinataire : les deux manques sont signalés, on reste à l'étape 1. Avec les deux : « Étape 2 sur 2 ».
3. « Quand l'ouvrir ? » : « 🎄 Noël prochain », « Dans 1 an », « Dans 5 ans », « 📅 Choisir un jour ». Le bouton choisi a le bord brun. Dessous : « S'ouvre le … » et « Elle s'ouvrira dans 1 an et 1 mois. » (jamais plus de 5 ans).
4. Après le 25 novembre, « Noël prochain » choisit le Noël de l'an prochain : celui de cette année est à moins d'un mois.
5. « ← » (ou le retour d'Android) à l'étape 2 ramène au message, intact ; à l'étape 1, il quitte.
6. « 🔏 Sceller la capsule » sans jour : le manque est signalé. Avec un jour : une feuille « Sceller pour le … ? ». « Annuler » ne scelle rien ; « 🔏 Sceller » envoie les photos, scelle et ouvre la capsule.
7. Arrêter l'appli à l'étape 2 puis la rouvrir : le brouillon revient à la même étape.

## Carte du voyage : la vue satellite et le relief reviennent (01/12)

**Publier Firebase : non.** La carte ne charge plus de style par défaut avant le sien, et se corrige seule si un autre style s'affiche.
1. Un voyage avec des étapes situées, « Carte » : avec « Satellite » et « 3D » choisis dans les réglages de la carte, on voit les images satellite et la carte est inclinée.
2. Réglages de la carte, « Plan » : la carte passe en plan. « Satellite » : elle revient en images satellite.
3. « 2D » puis « 3D » : la carte se met à plat, puis s'incline de nouveau.
4. Quitter la carte et y revenir : la vue choisie est toujours là, sans repasser par le plan.

## Voyages, Documents sans réseau (récit 137)

**Publier Firebase : non.** Rien ne change côté serveur : les copies restent dans l'espace privé de l'appli.
1. Un voyage où l'on part, qui commence dans moins de 14 jours (ou en cours), avec un PDF et une image dans « Documents ». En Wi-Fi, rouvrir l'appli : sous chaque document, « En préparation » puis « ✓ Disponible sans réseau » (jamais de cercle qui tourne). Le haut de la page dit que les documents sont copiés pour s'ouvrir sans réseau.
2. Mode avion : toucher un document « ✓ Disponible sans réseau » l'ouvre dans le lecteur du téléphone.
3. Mode avion, un document encore « En préparation » : « Ce document n'est pas encore sur ton téléphone… ».
4. Un voyage dans plus de 14 jours : un cadre « Garder sans réseau ». Le toucher, en données mobiles : les documents passent à « ✓ Disponible sans réseau » sans attendre le Wi-Fi.
5. Avec du réseau : un document supprimé par son auteur, un partage retiré, ou ne plus partir du voyage : la copie disparaît (vérifier en mode avion que le document ne s'ouvre plus).
6. Un voyage suivi sans partir : ni mention ni bouton.

## Page d'un voyage, refonte 2 : le menu du « + » (01/12)

**Publier Firebase : non.** Présentation seulement : les mêmes actions qu'avant.
1. Un voyage avec une destination, toucher un « + » du trajet : un menu blanc en trois groupes. « SUR LE TRAJET » : « Ajouter une destination », « Ajouter un transport ». Puis « DANS {destination} » : hébergement, spot, restaurant. Enfin, séparé, « Enrichir ici avec une IA » (pour ceux qui ont l'IA).
2. Chaque icône est dans un rond de couleur : bleu pour le trajet, jaune pour l'hébergement, vert pour le spot, rose pour le restaurant, violet pour l'IA.
3. Chaque ligne ouvre le même écran qu'avant. Un « + » avant toute destination ne propose que le trajet (et l'IA).

## Page d'un voyage, refonte 3 : une carte par jour (01/12)

**Publier Firebase : non.** Présentation seulement : mêmes lieux, mêmes écrans.
1. Dans « Le trajet », une destination : son nom en entier (sur deux lignes s'il le faut), ses dates, et sur la ligne du dessous « Nuits », « − 5 nuitées + ».
2. Sous elle, une bande jaune pour l'hébergement (comme avant), puis une carte blanche par jour du séjour : « Dim. 11 avril · J1 », avec « ＋ Ajouter » pour ceux qui partent.
3. Dans un jour : l'arrivée à l'hébergement (rond jaune, « Hébergement · arrivée · 5 nuits », l'heure à droite s'il y en a une), le départ le matin du dernier jour, les spots (rond vert) et les restaurants (rond rose), rangés par heure, avec l'heure à droite. Toucher une ligne ouvre le lieu.
4. Un jour vide montre « Rien de prévu ».
5. « ＋ Ajouter » d'un jour : une feuille avec le jour en titre, « Ajouter un restaurant » et « Ajouter un spot ». Le formulaire s'ouvre déjà daté de ce jour.
6. Les lieux sans jour restent dans « À caser », en jaune pointillé, avec « Choisir le jour ».
7. La page d'une destination montre les mêmes cartes, avec en plus « Ajouter un hébergement ».

## Page d'un voyage, refonte 4 : plusieurs destinations repliées (01/12)

**Publier Firebase : non.** Présentation seulement.
1. Un voyage de 1 ou 2 destinations : tout est déplié, comme avant. Chaque destination a un rond avec une flèche, à droite de son nom.
2. Un voyage de 3 destinations ou plus : seule celle en cours (ou la prochaine, ou la dernière une fois le voyage fini) est dépliée. Les autres tiennent sur une ligne : photo, nom, dates, et « 3 nuits · 2 spots · 1 restaurant » (« À bord » pour une croisière sans hébergement).
3. Toucher la flèche déplie ou replie la destination. Faire défiler, ouvrir un lieu puis revenir : le choix est gardé tant qu'on reste dans le voyage.
4. Dans une destination dépliée, le premier jour porte la pastille « Arrivée » et le dernier « Départ ». Le jour où l'on change de destination apparaît sous les deux.
5. Les « + » du trajet entre deux destinations et les nuitées « − / + » ne bougent pas.


## Page d'un voyage, refonte 1 : le haut de la page (01/12)

**Publier Firebase : non.** Présentation seulement : rien n'est ajouté ni retiré.
1. Ouvrir un voyage : la photo ne porte plus que la pastille « Voyage programmé » (et le type), le nom du voyage et, s'il commence par un transport « Ville → Ville », « Départ de Ville » (sinon sa première destination). Plus aucun chiffre sur la photo.
2. Le créateur, l'admin ou un chef de famille qui part voit en haut à droite de la photo un rond crème : il ouvre « Photo du voyage », comme avant. Les autres ne le voient pas.
3. Sous la photo, une barre blanche : le mois et l'année du départ, les jours, et les kilomètres dès que deux étapes sont sur la carte.
4. Dessous, les dates sur une ligne (« 30 août → 12 sept. 2027 ») et, pour qui peut modifier, le crayon dans un rond blanc : il ouvre « Modifier le voyage ».
5. Ceux qui partent, puis à droite la petite pastille « ✨ Avec l'IA » (pour ceux qui partent) : elle ouvre l'IA comme avant.
6. Juste dessous, « 🧳 Valise » (avec le nombre à faire) et « 📄 Documents », pour ceux qui partent. « Comptes » reste plus bas, dans les outils.
7. Batterie sous 20 % (ou mode économie d'Android), en rouvrant le voyage : plus de globe ni de carte, et un troisième bouton « 🗺️ Carte » ouvre la carte simple du voyage. Au-dessus de 25 %, en rouvrant : la carte satellite revient et le bouton disparaît.
8. Quand toutes les nuits sont planifiées, « Le voyage commence » montre « ✓ 13/13 » sur fond vert (sinon le petit anneau et « 7/13 nuits planifiées »).
9. Faire défiler la feuille vers le bas : quand la photo est passée, un bandeau reste en haut avec le nom du voyage et ses nuits. Il disparaît en remontant.

## Journal de la carte d'un voyage dans « Plantages » (01/12)

**Publier Firebase : non.** Seulement pour l'admin : les autres téléphones n'écrivent rien.
1. Avec le compte admin, ouvrir un voyage avec des étapes situées : la carte s'affiche derrière la feuille.
2. Toucher le bouton des réglages de la carte, choisir « Satellite » puis « 3D », « Enregistrer ». Attendre quelques secondes.
3. Revenir à la liste des voyages (la carte se ferme), puis fermer complètement l'appli et la rouvrir.
4. Administration, « Plantages » : une ligne « Journal carte … ». Elle montre, ligne par ligne avec l'heure : l'ouverture (réglage, 2D ou 3D, réseau, jeton), chaque « style demandé » et « style chargé » (avec le réglage attendu et l'inclinaison), les réglages choisis, enregistrés ou annulés, les erreurs Mapbox (tuiles, imagerie, style) et les échecs de loadStyle, puis la fermeture.
5. Avec un compte qui n'est pas admin : ouvrir et fermer la carte, relancer l'appli : aucun « Journal carte » n'arrive.

## Retrait des comptes d'un voyage et d'un événement (01/12)

**Publier Firebase : oui.** Le serveur n'envoie plus la notification du soir des comptes. Aucune dépense n'est effacée.
1. Ouvrir un voyage où partent plusieurs foyers : plus de bouton « Comptes » sous « Le trajet », ni de lien « Comptes du voyage » en bas de page. Valise, Documents, Monnaie (depuis une destination) marchent comme avant.
2. Ouvrir un événement où l'on a répondu « Je viens » : sous la date, seul « Ajouter à mon agenda » reste, plus de « Comptes de l'événement ».
3. Après la publication du serveur : le soir, aucune notification « Comptes · … » n'arrive, même sur un voyage où des dépenses avaient été notées.
4. Depuis la liste des voyages, ouvrir un voyage : il s'ouvre en haut comme avant.

## Voyages : retrait de « Prévenir ma famille » (01/12)

**Publier Firebase : oui.** Les règles n'acceptent plus d'alerte, et la fonction serveur `onTripAlertWritten` est supprimée au déploiement. Aucune donnée n'est effacée.
1. Ouvrir une étape à l'étranger (un pays avec des numéros d'urgence) : la tuile « Pratique sur place » montre toujours les numéros, sans rien ouvrir. Toucher un numéro ouvre le composeur. Il n'y a plus de bouton « Prévenir ma famille ».
2. Nulle part dans les voyages on ne trouve « Prévenir ma famille ».
3. Une étape en France : pas de tuile « Pratique sur place ».

## Retrait de l'écran « Sécurité » d'un voyage (01/12)

**Publier Firebase : non.** Au choix de l'admin, l'écran n'avait plus d'entrée depuis le retrait de « Prévenir ma famille ».
1. Une étape à l'étranger (pays connu) : sa page montre toujours « Urgences · {pays} » dans « Pratique sur place », avec les numéros d'urgence ; toucher un numéro ouvre le téléphone avec le numéro tapé.
2. Une étape en France : pas de tuile « Pratique sur place ».
3. Nulle part dans un voyage on ne trouve d'écran « Sécurité » séparé.

## Page d'un voyage, refonte 5 : la fiche d'un lieu (01/12)

**Publier Firebase : non.** Présentation seulement : mêmes champs, mêmes droits.
1. Dans un voyage, toucher un hébergement, un restaurant ou un spot déjà enregistré : une fiche à lire s'ouvre. Un bandeau de sa couleur (jaune hébergement, rose restaurant, vert spot) avec son icône, son nom en entier, « Restaurant · {destination} ».
2. Dessous : « Séjour et arrivée » (nuits et heure d'arrivée) pour un hébergement, « Jour et heure » pour un restaurant ou un spot (« Pas encore de jour » s'il est à caser), et le coût s'il y en a un. Puis l'adresse avec « Itinéraire » (ouvre l'appli de cartes), les notes (« Pas de note. » sinon) et « Voir sur Tripadvisor ».
3. Pour ceux qui peuvent modifier : « ✎ Modifier » en bas ; « ⋯ » en haut à droite propose « Supprimer le restaurant », avec confirmation. Un membre qui suit le voyage sans partir voit la fiche sans ces boutons.
4. « ✎ Modifier » : le titre devient « Modifier le restaurant ». Trois tuiles : le lieu (nom, adresse, « Choisir un autre restaurant »), « Jour et heure » (ou « Séjour et arrivée »), « Notes et coût ». « Enregistrer » reste grisé tant que rien ne change. « Supprimer le restaurant » en bas de page. Retour : on revient à la fiche (avec la question de sortie si quelque chose a changé).
5. Ajouter un lieu (« + » du trajet ou « + Ajouter » d'un jour) : pas de fiche, le formulaire s'ouvre directement, titré « Nouveau restaurant » (« Nouvel hébergement », « Nouveau spot »), avec le bouton « Ajouter le restaurant » et sans « Supprimer ».

## Page d'un voyage, refonte 6 : le formulaire du voyage (01/12)

**Publier Firebase : non.** Présentation seulement : aucun champ ajouté ni retiré.
1. « ＋ Nouveau voyage » : « Créer le voyage » en bas reste grisé tant que le nom, le départ ou le retour manquent, puis devient actif.
2. Tuile « Qui part ? » : « 1 part » (ou « 4 partent ») en haut. Un foyer par ligne, avec sa case (tout le foyer, à moitié cochée s'il part en partie), « 1 / 2 » et une flèche.
3. En création, seul ton foyer est ouvert, et tu y es déjà choisi (ta pastille ne se décoche pas). Les autres foyers sont repliés ; la flèche les ouvre.
4. Foyer ouvert : une pastille par personne, avec sa photo de profil ronde (sinon son initiale sur sa couleur) et son prénom en entier ; elles passent à la ligne toutes seules. Toucher une pastille la choisit : fond bleu clair, contour brun. La case du foyer suit.
5. « Modifier le voyage » : tous les foyers sont repliés ; « Enregistrer » reste grisé tant que rien ne change. « Supprimer le voyage » toujours en bas.
6. « Qui suit le voyage ? » ne change pas.

## Voyage, vague 2 : les titres disent ce qu'on ajoute (transport, destination)

1. Sur la frise, « + » puis « Ajouter un transport » : le titre est « Nouveau transport » (plus « Nouvel élément »), le bouton du bas « Ajouter le transport ». Il reste grisé tant qu'il manque une ville de départ ou d'arrivée, ou le jour de départ.
2. Remplir une ville et le jour : le bouton devient actif. Une note trop longue n'est dite qu'après avoir touché le bouton, comme avant.
3. Toucher un transport existant : titre « Modifier le transport », bouton « Enregistrer » grisé tant que rien ne change, et « Supprimer le transport » tout en bas. La confirmation dit « Supprimer « Port-Joie → Ajaccio » ? ».
4. Sur la page d'une destination, toucher ✎ : titre « Modifier la destination », « Supprimer la destination » tout en bas.
5. « + » puis « Ajouter une destination » : le menu garde ce texte, mais l'écran de recherche s'appelle maintenant « Nouvelle destination ».
6. Hébergement, spot, restaurant : rien ne change (« Nouveau spot », « Ajouter le spot »… depuis la fiche d'un lieu).

## Voyage, vague 2 : les dates en feuille bleue

1. « Nouveau voyage » ou « Modifier le voyage », toucher les dates : l'écran est bleu clair. En haut, le rond retour, « Dates du voyage » et « Enregistrer » (toujours en haut, rien ne passe sous la barre de gestes).
2. Dessous, une carte blanche avec deux champs à contour sombre : « Départ » et « Retour » (par exemple « dim. 11 avr. 2027 »), puis « 5 nuitées » (ou « Touche le premier jour », « Touche le dernier jour », « 1 jour sélectionné »), toujours visible sans faire défiler.
3. Le calendrier est sur une carte blanche : les jours du voyage en bleu clair, le premier et le dernier en rond bleu foncé. Les jours passés restent pâles et intouchables ; le retour n'est jamais avant le départ. Toucher le dernier jour enregistre et ferme, comme avant.
4. En bas, seul « Effacer les dates » reste.
5. Page d'une destination, « Départ » : l'écran dit « Arrivée » et « Départ » au lieu de « Départ » et « Retour » ; seul le départ se choisit, comme avant.

## Voyage, vague 2 : « Où allez-vous ? » et « Nouvelle destination » (propositions sur deux lignes)

1. Liste des voyages, « Nouveau voyage » : le globe tourne en fond, plus aucun titre par-dessus. La feuille bleue commence par la poignée, puis le rond retour, « Où allez-vous ? » et le rond d'aide.
2. Le champ de recherche a un contour sombre et arrondi. Taper « Berg » : jusqu'à 5 propositions, chacune avec une pastille ronde et une épingle rouge, le nom en gras, « région · pays » dessous (par exemple « Vestland · Norvège ») et une flèche ›, séparées par un trait fin.
3. Toucher une proposition : l'épingle devient une coche, le globe vole vers le lieu, « Continuer » devient actif. Sans choix, « Continuer » reste grisé.
4. Sous la liste, « ✎ Je tape un nom » puis, en petit, « Jusqu'à 5 propositions pendant que tu écris. ». « Je tape un nom » ouvre toujours le formulaire du voyage.
5. Avec TalkBack ou quand le globe a échoué : la même feuille bleue en plein écran.
6. Dans un voyage, « + » > « Ajouter une destination » : chaque lieu trouvé montre aussi « région · pays » sous son nom, à côté de son drapeau. Les lieux déjà visités par la famille gardent le pays seul.

## Nettoyage : lieux fictifs dans le code et les tests (appli)

Rien à essayer dans l'appli : seuls des exemples changent (aperçus, tests, commentaires, essais). Les essais qui ont besoin d'une vraie ville (photo Wikipédia, géocodeur) prennent maintenant Toulouse.

## Nettoyage : lieux fictifs dans le serveur et ses tests

Rien à essayer : un commentaire des règles, un commentaire d'une fonction et des tests du serveur prennent un lieu fictif (« Clairval »). Les règles publiées ne changent pas de sens.

## Voyage, vague 2 : les Documents

1. Ouvrir « Documents » d'un voyage. Les groupes Billets, Réservations, Papiers restent. Chaque document : une pastille ronde de son type, son nom, « Ajouté par Sam · 2 déc. », puis qui le voit en mots : « Privé : toi seul », ou « Partagé avec Lou et Noé ».
2. Toucher la ligne ouvre toujours le document.
3. Le rond ⋯ à droite ouvre un menu : « Ouvrir », « Partager… » (seulement sur mes documents), « Supprimer » en rouge (seulement pour qui peut). « Supprimer » demande toujours confirmation. Plus de croix rouge ni de bouton « Partager… » sur la ligne.
4. Sans réseau : la ligne verte « Disponible sans réseau » (ou « en préparation ») reste sous le document.
5. « Ajouter un document » en bas et la fenêtre d'ajout ne changent pas.

## Voyage, vague 2 : la Valise

1. Ouvrir « Valise » d'un voyage où l'on part avec un enfant. Les onglets « Tout le monde », « Ma valise » (avec le nombre restant) et le prénom de l'enfant ont maintenant la même taille.
2. « Ma valise » : à côté de « Encore 4 à mettre dans la valise », une barre se remplit à chaque objet coché. Les objets cochés sont barrés. Un trait fin sépare les lignes. « Retirer » est en gris, plus discret, et demande toujours confirmation.
3. « Tout le monde » : un objet libre a la pastille « Je m'en charge » à droite. La toucher : à droite, ton prénom et « Je ne m'en charge plus » souligné. Un objet pris par quelqu'un d'autre montre son prénom à droite.
4. Le crayon gris à droite de chaque ligne ouvre toujours la modification (nom, qui s'en charge, supprimer).
5. « Ajouter un objet » et « Garder comme ma liste de départ » ne changent pas.

## Voyage, vague 2 : la page d'une destination

1. Ouvrir une destination depuis la frise. La carte blanche garde le nom, le ✎ (participants seulement, maintenant dans un rond pâle), les nuitées, la météo et l'heure locale.
2. « Arrivée » et « Départ » : le libellé est dans le champ. Le champ « Départ » a un contour sombre quand on peut le changer ; le toucher ouvre le calendrier (« Arrivée » et « Départ » en haut), comme avant.
3. Un titre « Au programme » au-dessus des jours (même carte par jour que la page du voyage), et un titre « Souvenirs » au-dessus des photos et des notes vocales.
4. Voyage à plusieurs destinations : en bas, une barre blanche avec ‹ à gauche, « 2 · Nom · 2 sur 3 » au milieu, › à droite. ‹ va à la destination d'avant, › à celle d'après ; aux bouts, la flèche est pâle et ne fait rien. TalkBack dit « Destination d'avant : Nom ».
5. Une seule destination : pas de barre. Le rond caméra reste au-dessus de la barre.

## Voyages : la liste, option A (« À venir » et la pastille « Souvenirs »)

1. Onglet Voyages : le globe s'affiche entier à l'arrivée, comme avant (rien ne change sur le globe, ses points, son vol ni « Anim »).
2. Sous la poignée de la feuille, « À venir » en grand à gauche et, à droite, une pastille blanche « 📷 Souvenirs », sans nombre. Plus de bascule à deux boutons.
3. Toucher « 📷 Souvenirs » : le titre devient « Souvenirs », la pastille montre les deux valises et « À venir ». Les points du globe passent à l'orange, comme avant. Toucher « À venir » revient.
4. Dans « À venir », les voyages qui suivent le premier n'ont plus de titre « Ensuite » : leurs grandes cartes suivent directement.
5. TalkBack : le titre est lu comme titre, la pastille comme « Voir : Souvenirs » (ou « Voir : À venir »).

## Voyages, outils : Monnaie du voyage

1. Ouvrir « Monnaie » d'un voyage à l'étranger. La feuille qui monte est bleue (comme les pages des voyages), coins arrondis, le voyage reste voilé derrière. Le ✕ blanc est un peu plus petit, toujours facile à toucher ; toucher le voile ferme aussi.
2. Recherche et pastilles des monnaies : la monnaie choisie est en brun foncé, les autres en blanc.
3. Carte blanche « Taux du jour » : « 1 € = … » en grand, puis la ligne « Taux du …, source … » soulignée ; la toucher ouvre le site de la source.
4. Carte blanche « Convertir » : « Montant en … » et « Montant en € » côte à côte. Taper dans l'un calcule l'autre, comme avant.
5. Depuis la tuile d'une étape dont la monnaie diffère : « Monnaie de l'étape » dans sa propre carte en haut, avec son taux et son convertisseur, puis la monnaie du voyage.
6. « Enregistrer » en bas : bouton crème à contour sombre, grisé tant que la monnaie n'a pas changé. Pour qui ne peut pas changer la monnaie : pas de bouton, pas de pastilles. Taux indisponible : le message et « Réessayer » restent dans la carte « Taux du jour ».

## Voyages, outils : Phrases utiles

1. Ouvrir « Phrases utiles » d'un voyage avec une étape à l'étranger. Sous le titre, le nom du voyage.
2. Chaque langue a son titre (« Pays · langue ») précédé d'un rond blanc avec le drapeau du pays. TalkBack lit le titre, pas le drapeau.
3. Chaque phrase : la phrase locale en gras, puis « français · prononciation » (prononciation en italique). Le haut-parleur est un rond crème plus petit, mais toute la zone autour reste touchable ; le toucher lit la phrase, comme avant.
4. Voix pas installée sur le téléphone : le message est dans un encadré crème, « Installer » à droite. Si le téléphone n'ouvre pas l'écran des voix, « Installer » disparaît et le chemin par les Paramètres s'affiche dans le même encadré.
5. Page d'une étape à l'étranger : la tuile des phrases garde le même haut-parleur rond.

## Voyages : Enrichir avec une IA (copier, coller, valider)

1. Page d'un voyage, pastille « Enrichir le voyage avec une IA » (pour ceux qui partent). En haut, les étapes ① Copier, ② Coller, ③ Valider dans des ronds plus grands : l'étape en cours en sombre, les étapes passées en vert avec ✓ ; toucher une étape passée y revient. « Tout le voyage ▾ » sous le titre change la cible, comme avant.
2. ① Carte « Copie le prompt » : « Copier le prompt » en bouton sombre ; une fois touché, « Prompt copié… » s'affiche en vert avec une coche.
3. Dessous, une carte montre le début du prompt, qui s'efface en bas ; « Voir ou personnaliser le prompt » l'ouvre en champ modifiable. « J'ai la réponse de l'IA » est un bouton à contour.
4. ② La zone « Réponse de l'IA » est plus haute, en police à chasse fixe. « Analyser » en bas, grisé tant que la zone est vide. Coller un texte qui n'est pas au bon format : le message rouge est dans une carte rosée.
5. ③ Carte « Valide ce qui est ajouté » : la nouvelle destination et ses dates, puis chaque lieu avec sa case cochée, un rond de sa couleur (hébergement crème, restaurant rose, spot vert) et son détail. « Laissé de côté » est dans sa propre carte avec la raison de chaque ligne.
6. « Ajouter la sélection (N) » en bas, « Ajout en cours… » pendant l'écriture, puis le message de fin ; rien n'est ajouté sans ce bouton.

## Voyages : les photos du voyage, par jour

1. Ouvrir « Photos » d'un voyage avec des photos de plusieurs jours. Le fond est bleu comme les autres pages des voyages. Sous le titre : « Nom du voyage · 24 photos de 3 voyageurs ».
2. Le film du voyage est en haut, en grande vignette.
3. Les photos sont rangées par jour, le plus récent d'abord, sous un titre « Mar. 13 avril · Nom de l'étape » ; trois photos par ligne. Une photo qui part encore apparaît sous « Aujourd'hui ».
4. Chaque photo porte en bas à gauche le petit visage de qui l'a ajoutée (sa photo de profil, sinon son initiale). TalkBack dit toujours « Photo de … ».
5. Pour qui part : « Ajouter des photos » flotte en bas de l'écran ; le nombre de places restantes reste écrit en haut. À 30 photos, le bouton flottant disparaît et « 30 photos au plus » reste écrit.
6. Toucher une photo l'ouvre en grand, comme avant. « Faire le livre photo » reste à sa place.
7. Un album de famille (hors voyage) ne change pas : une seule grille, « Ajouter des photos » en haut.

## Voyages : le mot de l'étape (écrire, lire)

1. Participant, ouvrir le mot d'une étape. Carte du haut : pastille ronde du type (crème pour un hébergement), lieu, « Étape 2 sur 5 · jour · heure », « Bien arrivé » s'il y a lieu, et « ✎ Modifier l'étape ».
2. Carte « Ton mot » : le champ et le compteur à droite, comme avant.
3. Carte « Les photos » : le compteur « 2 choisies sur 4 » est maintenant à droite du titre ; les photos choisies portent leur numéro dans un rond sombre.
4. Carte « Qui le voit ? » : quatre visages au plus (ta photo de profil en premier, l'initiale sans photo), puis « Ceux qui suivent le voyage · N personnes », et l'aide dessous.
5. « Publier le mot » en bas est grisé tant que rien n'est écrit ou changé. En modification, « Enregistrer » pareil, et « Retirer mon mot » en bas avec son contour rouge pâle.
6. Lecteur : la carte du mot commence par la photo et le prénom de l'auteur, la date et l'heure ; le texte est un peu plus grand ; les photos en mosaïque comme avant.
7. Cœur : une pastille rose « ♥ 5 ». La toucher met ou retire ton cœur ; l'appui long sur le texte marche toujours. Visages et prénoms de ceux qui ont mis un cœur à droite.
8. Les commentaires sont dans une carte blanche sous le mot.

## Voyages : la grande vignette des films

1. Ouvrir la page d'une étape avec au moins 2 photos ajoutées depuis l'étape. « Film de l'étape » est maintenant une grande vignette : la première photo du film, un ▶ blanc au milieu, en bas « Voir le film de l'étape » et « 12 photos · 30 s ».
2. Toucher la vignette : le film se prépare (barre et « Annuler », comme avant), puis se lit.
3. ⋯ blanc en haut à droite de la vignette : les mêmes actions qu'avant (Partager, Télécharger quand le film est prêt, Publier le film de la journée, Faire un vrai film avec une IA).
4. Moins de 2 photos : la vignette est grisée et ne fait rien ; le texte dessous dit toujours qu'il faut 2 photos.
5. « Photos du voyage » : le film du voyage a la même grande vignette, « Voir le film du voyage » et sa durée.
6. Le lendemain d'une journée avec des photos non publiées en film : « Le film du … n'est pas encore publié » est dans un encadré crème, « Publier » à droite. Les films publiés montrent « Film du …, par … », leur durée dessous, et un rond ⬇ pour télécharger.

## Voyages : carte satellite saturée (erreur 429 de Mapbox)

1. Ouvrir la carte d'un voyage en Satellite, 3D. La carte est inclinée un peu moins qu'avant (45° au lieu de 60°) : le relief se voit toujours, mais Mapbox reçoit beaucoup moins de demandes de tuiles d'un coup.
2. Déplacer et zoomer : les tuiles arrivent comme avant ; la carte ne charge plus les niveaux de zoom voisins à l'avance.
3. Si Mapbox refuse l'imagerie satellite (au moins 8 tuiles refusées pour « trop de demandes ») : la carte passe d'elle-même en Rues pour cette ouverture, et un message en haut dit « L'imagerie satellite est saturée : la carte passe en Rues. Réessaie dans une minute. », avec « Réessayer » et une croix. Le réglage enregistré (Satellite) ne change pas.
4. « Réessayer » redemande le satellite une fois ; la croix ferme le message et garde les Rues.
5. Journal de la carte (admin, Plantages) : une rafale de refus est notée une fois puis toutes les 20, plus 80 lignes en 2 secondes, et « imagerie satellite saturée : passage en Rues » apparaît.

## Voyages : ajouter un resto ou un spot sous chaque jour (dates sur le fil)

1. Ouvrir un voyage et déplier une destination : il n'y a plus d'en-tête de jour. La date est à gauche, sur le fil (« lun. 12 » puis « J2 », petit et gris), avec un point dessous. Le jour d'arrivée et celui de départ ont leur pastille violette sous le point.
2. Chaque jour a sa carte blanche, avec ses moments séparés par un trait fin, ou « Rien de prévu ». Sous chaque carte, il y a deux pastilles : « Resto » et « Spot ». C'est pareil en road trip, sans pastille d'hébergement.
3. Toucher « Spot » sous le mardi : le formulaire « Nouveau spot » s'ouvre directement, avec le mardi déjà choisi. Même chose pour « Resto ».
4. Le ＋ du haut de « Le trajet » est inchangé : il ajoute toujours une destination, un transport, un hébergement, etc.
5. Avec TalkBack : la date se lit « lundi 12 avril, jour 2 », et une pastille se lit « Ajouter un spot, le lundi 12 avril ».
6. En suiveur (sans participer au voyage) : les dates et les cartes sont là, mais aucune pastille.
7. Sur la page d'une destination (« Au programme »), la présentation est la même et « Ajouter un hébergement » reste en haut.

## Voyages : pastilles Resto et Spot plus serrées (comme la maquette)

1. Déplier une destination d'un voyage : sous chaque jour, les pastilles « Resto » et « Spot » sont plus étroites. Le texte est gras, en 12, sans espacement entre les lettres, et le picto est remplacé par un emoji : 🍽️ pour Resto, 📍 pour Spot. TalkBack ne lit pas l'emoji.
2. Le fond bleu très pâle et le contour gris-bleu fin ne changent pas.
3. Toucher une pastille, même sur son bord : le formulaire s'ouvre toujours (la zone de toucher reste de 56 dp).

## Voyages : ＋ plus discrets et pastilles dans la carte du jour

1. Ouvrir un voyage avec plusieurs étapes : les ＋ du fil sont plus petits (un rond crème de 26 dp, avec un anneau sombre), et deux étapes ne sont plus séparées que d'environ 34 dp.
2. Toucher un ＋, y compris un peu au-dessus ou au-dessous du rond : le menu s'ouvre (destination, transport, hébergement, spot, restaurant, IA). La zone de toucher reste de 56 dp.
3. Toucher le haut ou le bas des cartes voisines, loin du ＋ : elles réagissent comme avant.
4. Déplier une destination : les pastilles 🍽️ Resto et 📍 Spot sont DANS le bas de la carte de chaque jour, et non plus sur une rangée à part. Pour un jour vide, on voit « Rien de prévu » puis les pastilles dans la même carte.
5. En suiveur, la carte d'un jour n'a pas de pastilles.

## Voyages : excursions d'une croisière (récit 138)

1. Ouvrir un voyage de type croisière et déplier une escale : sous chaque jour, il y a trois pastilles, « 🍽️ Resto », « 📍 Spot » et « 🧭 Excursion ».
2. Toucher « 🧭 Excursion » sous le mardi. La page « Nouvelle excursion » s'ouvre directement sur le formulaire, sans recherche sur la carte, avec le mardi déjà choisi. Saisir le nom, le départ, une durée (« 3 h »), choisir « ⚓ Du bateau » ou « 🏠 À notre façon », puis remplir un prix, un point de rencontre, une présentation de deux ou trois lignes, un numéro de réservation et des notes. Valider avec « Ajouter l'excursion ».
3. Dans la carte du mardi : un rond violet 🧭, le nom, « Excursion · 3 h · 79 € », l'étiquette violette « ⚓ Du bateau » (ou sable « 🏠 À notre façon ») et l'heure de départ à droite.
4. Toucher l'excursion : sa fiche montre le jour, le départ, la durée, qui l'organise, le point de rencontre, le numéro de réservation, la présentation (sur trois lignes, avec « Lire la suite » si elle est plus longue) et les notes. « Modifier » permet de tout changer, et la suppression se fait depuis le menu.
5. Le ＋ du fil propose aussi « Ajouter une excursion », dans le groupe de la destination.
6. Ouvrir un voyage classique ou un road trip : il n'y a ni pastille « Excursion » ni entrée dans le ＋.
7. Passer une croisière en voyage classique : les excursions déjà ajoutées restent visibles.
8. En suiveur (sans participer) : on voit les excursions, mais ni pastilles ni ＋.
9. Saisir une durée impossible (« longtemps », « 25 h ») : un message rouge s'affiche sous le champ et l'enregistrement est refusé.

## Voyages : remplir une excursion avec une IA, à partir de son lien (récit 138)

1. Sur une croisière, toucher « 🧭 Excursion » sous un jour. En haut de « Nouvelle excursion », un bandeau violet « 🔗 Gain de temps · Lien de l'excursion » contient un champ et le bouton « ✨ Remplir avec une IA ». Ce bouton reste gris tant que le champ ne contient pas un lien qui commence par https://. Si on tape autre chose, un message rouge le dit.
2. Coller le lien de la page d'une excursion, puis toucher « ✨ Remplir avec une IA ». L'écran « Remplir avec une IA » s'ouvre. Le prompt affiché contient le lien. Toucher « Copier le prompt » : « Prompt copié » s'affiche en vert.
3. Coller le prompt dans une IA capable d'ouvrir les liens (ChatGPT, Claude, Gemini…), copier sa réponse JSON, la coller dans « Réponse de l'IA », puis toucher « Remplir le formulaire ».
4. Le formulaire est rempli : le nom, le départ, la durée, le prix, le point de rencontre et la présentation portent « ✨ IA ». Le jour, « ⚓ Du bateau » ou « 🏠 À notre façon », le numéro de réservation et les notes ne changent pas.
5. Modifier un champ marqué « ✨ IA » : sa marque disparaît. Les autres marques restent.
6. Revenir en arrière sans valider : l'appli demande de confirmer. Rien n'est enregistré tant qu'on n'a pas touché « Ajouter l'excursion ». Le lien n'est enregistré nulle part.
7. Coller une phrase sans JSON (« Je ne peux pas ouvrir ce lien ») : un message rouge sur fond rose s'affiche, avec le même texte que pour « Enrichir avec une IA », et le formulaire ne change pas.
8. En modifiant une excursion déjà enregistrée, le bandeau du lien n'apparaît pas.
9. Remplir une excursion, passer l'appli en arrière-plan puis revenir : les valeurs, les marques « ✨ IA » et aussi la durée, le point de rencontre, la présentation et le numéro de réservation sont toujours là.

## Voyages : les photos des étapes réessaient quand Wikimedia freine

1. Ouvrir un voyage avec beaucoup d'étapes (par exemple une croisière de six escales) sur un téléphone qui vient de démarrer l'appli. Si certaines vignettes restent dessinées au premier affichage, attendre environ une minute sans quitter la page : celles qui ont une vraie photo sur Wikipédia la prennent d'elles-mêmes.
2. Fermer puis rouvrir le voyage : les photos trouvées s'affichent tout de suite.
3. Une étape sans photo sur Wikipédia ni autour, comme une journée « En mer », garde son dessin, sans clignoter.
4. Dans Réglages, Plantages : aucune ligne n'est ajoutée quand Wikimedia freine (429). Les autres refus s'y inscrivent comme avant.
5. Avec « Enrichir avec une IA », ajouter une destination nommée avec son pays entre parenthèses, par exemple « Bergen (Norvège) ». Elle apparaît sur la carte du voyage, ce qui montre qu'elle a reçu un point, et sa vignette prend la photo de Bergen.
6. Une journée « En mer (vers Bergen) » garde son dessin.

## Voyages : un seul volet pour un nouveau lieu, l'excursion ouverte en grand

1. Sur une croisière, toucher la pastille « 🧭 Excursion » d'un jour. La page « Nouvelle excursion » s'ouvre directement en plein écran, avec une seule feuille : il n'y a plus de volet dans un volet, ni de deuxième poignée, ni de deuxième carte.
2. Tirer la feuille vers le bas : la carte du voyage apparaît une seule fois, au-dessus.
3. Toucher « 🍽️ Resto » sous un jour, puis choisir un restaurant dans la recherche. Le formulaire s'ouvre dans la feuille du milieu, comme avant, avec une seule carte et une seule poignée.
4. Ajouter un hébergement ou un spot depuis le ＋ du fil : même chose, une seule feuille.
5. Ouvrir un lieu déjà enregistré : sa fiche ne change pas.

## Voyages : le mot de l'étape dans la carte du jour d'arrivée

1. Ouvrir un voyage en cours et déplier une destination déjà commencée. Dans la carte de son premier jour, sous le premier moment (ou sous « Rien de prévu »), une ligne violette « ✎ Écrire un mot sur cette étape › » apparaît. Toucher n'importe où sur la ligne ouvre « Le mot de l'étape » en écriture.
2. Écrire le mot et l'enregistrer, puis revenir : la ligne devient rose, avec le rond de l'auteur et « 💬 Le mot de <prénom> sur <étape> › ». La toucher ouvre le mot en lecture.
3. Sur une destination qui n'a pas encore commencé, il n'y a pas de ligne, parce qu'on n'écrit pas un mot avant le départ.
4. En suiveur (sans participer) : la ligne rose s'affiche seulement si un mot existe, et elle ouvre la lecture. Il n'y a jamais de ligne violette.
5. Sur la page d'une destination (« Au programme »), la même ligne apparaît dans la carte du premier jour.

## Voyages : choisir la photo d'une étape (récit 140)

Avant l'essai, il faut publier Firebase (règles et fonctions).

1. Ouvrir la page d'une destination en tant que participant. En haut, la photo de l'étape s'affiche (celle trouvée automatiquement, ou le dessin). Un rond crème en haut à droite ouvre « Photo de l'étape ».
2. « Choisir dans la galerie » : choisir une photo. Elle remplace la photo de l'étape sur la page et sur la vignette de la liste des étapes, chez tout le monde, avec « Photo de <prénom> ».
3. « Choisir parmi les photos du voyage » (seulement si l'album du voyage contient des photos) : toucher une photo de la grille. Elle devient la photo de l'étape.
4. « Remettre la photo automatique » (seulement quand une photo a été choisie) : la photo trouvée automatiquement revient.
5. En suiveur (sans participer) : on voit la photo choisie, mais pas le rond crème.
6. Supprimer une étape qui a une photo choisie, puis ajouter une étape au même endroit : elle reprend la photo automatique.
7. Hors ligne, choisir une photo dans la galerie : un message dit que la photo n'a pas pu être envoyée, et la photo de l'étape ne change pas.

## Voyages : relancer la recherche de la photo d'une étape

1. Ouvrir la page d'une destination restée dessinée, en tant que participant, puis toucher le rond crème en haut à droite. Sous « Choisir dans la galerie », la ligne « Chercher une photo automatiquement » apparaît.
2. La toucher : la feuille se ferme et « Recherche d'une photo… » s'affiche. Si une photo est trouvée, elle remplace le dessin en haut de la page et sur la vignette de la liste des étapes.
3. Si rien n'est trouvé, le message « Aucune photo trouvée pour <lieu>… » s'affiche et le dessin reste.
4. Sur une étape qui a déjà une photo trouvée automatiquement, la ligne est là aussi et relance la recherche.
5. Sur une étape qui a une photo choisie (galerie ou photos du voyage), la ligne n'apparaît pas : seule « Remettre la photo automatique » est proposée.
6. En suiveur, il n'y a pas de rond crème, donc pas de ligne.

## Voyages : l'image de partage d'un voyage

1. Sur un voyage suivi par toute la famille et qui a une photo (« Photo du voyage », envoyée par un adulte), toucher « Partager ». L'image est carrée : la photo plein cadre, la pastille « ✈️ Voyage » (ou « 🚢 Croisière ») en haut à gauche, le titre en gros sur deux lignes au plus, les dates sur une ligne (« 30 août → 12 septembre 2027 »), puis « Découvre le carnet » et « Familia 🌳 » en bas.
2. Sur un voyage sans photo : fond bleu clair, un globe avec un trajet en pointillés, le même texte en couleurs sombres, « Familia 🌳 » en brique.
3. Un titre très long est coupé après deux lignes par « … », et rien ne passe sur le bas de l'image.
4. Si la photo du voyage a été envoyée par un enfant, seul un de ses adultes responsables partage l'image avec la photo ; pour les autres, c'est le globe.
5. Hors ligne avec une photo : le partage part quand même, avec le globe.
6. Le message qui accompagne l'image ne change pas : le titre, les dates et le lien.

## Partages : l'image d'un sondage (récit 141)

1. Ouvrir un sondage et toucher « Partager ». L'image est carrée, sur un fond bleu dégradé : la pastille « 📊 Sondage », une grande urne 🗳️, la question en gros (deux lignes au plus, puis « … »), « Un sondage de la famille », le bouton crème « Réponds au sondage » et « Familia 🌳 ».
2. Aucune réponse, aucun résultat ni aucun nom n'apparaît sur l'image.
3. Avec une question très longue, rien ne passe sur le bas de l'image.
4. Le message qui accompagne l'image ne change pas.

## Voyages : la pastille « À savoir »

1. Ouvrir un voyage qui a des destinations. Sous le haut, la rangée montre « 🧳 Valise », « 📄 Documents » et « 🌍 À savoir », de la même taille. Un suiveur ne voit que « À savoir ».
2. Batterie sous 20 % (ou économie d'énergie) : « 🗺️ Carte » apparaît sur une deuxième ligne, seule.
3. Toucher « À savoir » : une feuille bleue « À savoir » s'ouvre, avec le nom du voyage et une pastille par destination. Pendant le voyage, la destination du jour est la première et elle est choisie.
4. Pour une destination à l'étranger, les cartes viennent dans cet ordre :
   - « 🚨 Urgences · {pays} » : chaque bouton montre le numéro en rouge. Un toucher l'affiche dans le téléphone, sans appeler. Mode avion : les numéros restent là.
   - « 💡 Le saviez-vous ? » : l'anecdote, puis « Tout savoir sur … », qui ouvre la page du mot de l'étape.
   - « 💬 Langue » : trois phrases avec leur haut-parleur, puis « Toutes les phrases », qui ouvre Phrases utiles.
   - « 💶 Monnaie » : « 1 € environ … » et « Convertir un montant », qui ouvre Monnaie.
5. Pour une destination en France, il n'y a ni Urgences, ni Langue, ni Monnaie : seulement « Le saviez-vous ? » et « Tout savoir sur … ».
6. Toucher une autre pastille de destination : les cartes changent.
7. Sur la page d'une destination, les tuiles « Phrases utiles » et « Monnaie » ne sont plus là. « Le saviez-vous ? » et « Tout savoir sur … » restent.

## Partages : l'image d'une bonne nouvelle (récit 141)

1. Ouvrir une bonne nouvelle sans photo → « Partager ». L'image est carrée, sur un dégradé bordeaux vers orange : « 🎉 Bonne nouvelle », 🥳, « Une bonne nouvelle de <prénom> » (« d'Inès » devant une voyelle), le début du texte (160 caractères au plus, puis « … »), le bouton « Lis la suite » et « Familia 🌳 ».
2. Une bonne nouvelle avec photo, partagée par un adulte autorisé (aucun enfant montré, ou ses adultes responsables) : la photo remplit l'image, avec un voile sombre en bas, sans l'emoji.
3. La même partagée par un adulte qui n'est pas responsable de l'enfant montré : la carte sans photo.
4. Le message texte ne change pas (« Actualité de … »).

## Partages : l'image de « Mes envies » (récit 141)

1. Ouvrir la liste d'envies d'un membre → « Partager ». L'image est carrée, sur un dégradé violet vers orange : « 🎁 Cadeaux », 🎁, « Les envies de <prénom> », « Sa liste est dans Familia », le bouton « Voir la liste » et « Familia 🌳 ».
2. Aucune envie, aucune réservation ni aucun nom de donneur n'apparaît.
3. Le message texte ne change pas.

## Partages : l'image de « Partager Familia » (récit 141)

1. En admin principal, ouvrir « Partager Familia » (menu de l'avatar ou Administration). Le partage part avec une image carrée crème : l'arbre 🌳 dans un rond doré, « La famille a son appli », « Agenda, cadeaux, voyages et souvenirs au même endroit » et le bouton brique « Installe Familia ».
2. L'image ne montre ni lien ni code. Le lien d'installation est seulement dans le message, qui ne change pas.
3. WhatsApp est toujours proposé en premier.

## Voyages : la story du jour, le socle (récit 142, 1/4)

Rien ne change à l'écran : ce lot pose les règles, le serveur et le modèle de l'appli. Les écrans arrivent avec les lots 2 à 4.

1. Après « Publier Firebase », l'appli s'ouvre comme avant ; un voyage, ses mots d'étape et ses films déjà publiés se lisent toujours.
2. Supprimer une photo de l'album d'un voyage : rien d'autre ne bouge (aucune story n'existe encore).
3. Les tests automatiques couvrent les règles : une seule story par jour, 10 éléments dont 2 vidéos au plus, chacun retire les siens, la légende au créateur, la story entière au créateur et à l'admin.

## Voyages : partager la story du jour (récit 142, 2/4)

Il faut un voyage en cours (aujourd'hui entre ses dates) avec deux participants, et un membre qui le suit sans partir.

1. Page du voyage : sous l'en-tête, les boutons vont deux par deux : « 🧳 Valise », « 📄 Documents », puis « 🌍 À savoir » (contour foncé) et « 📷 Stories » (contour orange). Batterie sous 20 % : « 🗺️ Carte » seule sur une 3e ligne. Police à 130 % : les libellés passent sur deux lignes sans être coupés.
2. Participant, pas encore de story aujourd'hui : un point orange sur « Stories ». Sous les boutons, la carte « Story du jour » montre mes photos ajoutées aujourd'hui, « 📷 Partager ma story » et « N photos ajoutées par toi aujourd'hui · pas encore de story ».
3. Toucher « Partager ma story » : « Ma story » s'ouvre en plein écran. Mes photos du jour sont cochées ; un toucher en décoche une (elle pâlit). « 8 sur 10 » en haut à droite.
4. « Du téléphone » : choisir 2 photos et 1 vidéo de moins d'1 min 30. Les photos entrent dans l'album du voyage puis apparaissent cochées ; la vidéo apparaît avec « ▶ 0:18 ». Une vidéo trop longue est refusée avec un message.
5. Le cadre « Un mot pour la famille » montre 8 lignes et grandit avec le texte ; compteur « /280 ». En bas : « Visible par ceux qui suivent le voyage · N personnes ».
6. « Publier ma story » : l'écran se ferme. Les suiveurs reçoivent une notification « <voyage> : la story du 12 juillet ». Le point orange disparaît pour moi.
7. Second participant, le même jour : le point orange est là ; la carte dit « <prénom> a commencé la story du jour » et le bouton est « ＋ Ajouter mes photos ». L'écran ne demande pas de mot. « Ajouter à la story » : aucune nouvelle notification.
8. Plus de 10 éléments au total, ou plus de 2 vidéos : le bouton se grise et le message le dit.
9. « 📷 Stories » : une carte par jour, la plus récente en haut ; les jours à venir grisés « À venir » ; aujourd'hui en carte orangée avec « Ajouter mes photos » ; « Ce que j'ai ajouté » avec un ✕ rouge sur chacun de mes éléments : il le retire de la story, la photo reste dans l'album.
10. Le créateur de la story touche ⋮ : « Modifier la légende » et « Retirer toute la story » (fenêtre de confirmation qui dit que les photos des autres partent aussi de la story).
11. Le suiveur qui ne part pas : « 📷 Stories » sans point orange, aucune carte « Story du jour », et l'écran Stories sans bouton d'ajout.
12. Le ▶ des jours passés viendra avec la visionneuse (lot 3).

## Voyages : la story du jour dans la gazette et sa visionneuse (récit 142, 3/4)

Il faut une story : elle se crée depuis l'écran Stories (lot 2). Sans lui, la carte n'apparaît pas encore.

1. Un voyageur partage la story du jour : chez ceux qui suivent le voyage, une carte « ticket » arrive dans la gazette, au groupe du jour : bandeau bleu avec le nom du voyage, pastille jaune « JOUR 3 · LIEU », 🎞️, puis une seule ligne « Publiée par … / avec … » (tous les participants), puis la photo.
2. L'anneau autour du visage du créateur est orange tant que la story n'a pas été ouverte sur ce téléphone, gris ensuite ; il redevient orange quand quelqu'un la complète.
3. La photo de la carte change toute seule toutes les 5 s ; un toucher ouvre la visionneuse noire.
4. Visionneuse : une photo dure 5 s, une vidéo se lit avec le son jusqu'au bout (🔇 coupe le son), toucher à droite = suivante, à gauche = précédente, garder appuyé = pause, glisser vers le bas ou ✕ = fermer. Le visage et le prénom de l'auteur sont sur chaque élément, la légende du jour en bas.
5. ♥ donne ou retire un J'aime ; 💬 ou « Écrire un commentaire… » ouvre les commentaires de la story (la story attend pendant ce temps). Les mêmes J'aime et commentaires se voient sous la carte.
6. Un deuxième voyageur ajoute ses photos le même jour : la même carte se met à jour, aucune seconde carte.
7. Un membre qui ne suit pas le voyage ne voit pas la carte.
8. Avec TalkBack : rien ne défile tout seul ; les actions « Suivante » et « Précédente » sont proposées sur l'élément.
9. Page du voyage → « Stories » → ▶ d'un jour passé (ou « Voir » de la story du jour) : la même visionneuse s'ouvre, avec ses J'aime et commentaires.

## Voyages : la story du jour, la fin du voyage (récit 142, 4/4)

Avant l'essai, il faut publier Firebase (règles, Storage et fonctions). Il faut un voyage terminé (rentré au moins hier) avec au moins 2 photos ou vidéos dans ses stories.

1. Ouvrir les photos du voyage terminé : en haut, « 🎬 Le film du voyage » (photo de couverture, ▶, « Voir le film », « 1 min 40 · fait avec N stories »), les visages de ceux qui ont ajouté à leurs stories, puis « 📖 Les stories ».
2. Toucher ▶ : le film se fabrique puis se lance, jour par jour (« Jour 3 » puis la date), photos et images des vidéos dans l'ordre de prise, 1 min 40 au plus.
3. « ⬇ Télécharger » : le film arrive dans la galerie du téléphone.
4. « ✨ Vrai film avec une IA » : le même écran qu'avant (8 ambiances, durée, musique, « Voix off des légendes »). L'aperçu dit « Ordre des séquences (une par journée) » avec la date, le nombre de photos et de vidéos et la légende du jour. « Exporter vers une IA » envoie 20 images au plus (l'image de chaque vidéo comptée).
5. Le créateur du voyage seul voit « Publier le film dans la gazette ». Il touche : « Le film est dans la gazette. », les autres qui suivent le voyage reçoivent « <voyage> : le film du voyage ». La carte arrive dans la gazette avec 🎬, ♡ et 💬. Le bouton laisse la place à « Publié dans la gazette par … ».
6. Un autre participant : pas de bouton « Publier ».
7. Pendant le voyage, sur une étape : plus de « ✎ Écrire un mot sur cette étape », plus de « Publier le film de la journée » ni de rappel « Le film du … n'est pas encore publié ». Les mots et les films déjà publiés se lisent toujours ; l'auteur d'un mot peut encore le modifier ou le retirer.
8. Un voyage terminé sans story garde son ancien film fait avec les photos de l'album.
9. Rappel du soir : pendant un voyage, ajouter une photo à l'album sans la partager en story. À 20 h, « <voyage> : ta story du jour ? ». Si la story du jour existe déjà : « Ajoute tes photos à la story de <voyage> ». Une seule fois par soir. Il se coupe dans les réglages Android de Familia, « Rappel du soir des stories ».

## Voyages : phrases utiles en norvégien (récit 105, suite)

1. Une étape en Norvège : la tuile « Phrases utiles » apparaît, en norvégien (« Hei », « Takk »…), avec la prononciation à la française.
2. « Toutes les phrases » : 10 phrases ; le haut-parleur les lit si la voix du téléphone est installée (sinon, le bouton est absent, comme pour les autres langues).

## Voyages : l'écran Stories après le voyage et le point « à voir » (récit 142, suite)

1. Voyage terminé, avec des stories d'au moins 2 éléments : « 📷 Stories » s'ouvre avec, tout en haut, « Le film du voyage » puis la bande « Les stories » (écran F). Toucher une story de la bande ouvre la visionneuse sur ce jour.
2. Voyage en cours ou à venir : rien en haut, l'écran commence par les jours.
3. Un autre membre ajoute des photos à une story : le point orange apparaît sur « 📷 Stories » (même pour qui suit sans partir). Ouvrir la story dans la visionneuse, revenir : le point disparaît.
4. Quelqu'un complète ensuite cette story : le point revient.
5. Une story où je suis seul à avoir ajouté quelque chose ne fait pas de point.

## Voyages : les photos des étapes gardées sur le téléphone (retour d'essai)

1. Ouvrir un voyage aux nombreuses étapes (une croisière) avec le réseau : les photos arrivent peu à peu, comme avant.
2. Fermer complètement l'appli, la rouvrir et revenir au voyage : les photos déjà trouvées s'affichent tout de suite, sans attendre.
3. Mode avion, rouvrir le voyage : les photos déjà vues s'affichent toujours (si l'image est encore dans le cache du téléphone).
4. « Chercher une photo automatiquement » sur une étape : la recherche repart de zéro pour ce lieu.

## Voyages : « À savoir » s'ouvre comme « Valise » et « Documents » (retour d'essai)

1. Page d'un voyage → « 🌍 À savoir » : l'écran monte par-dessus la carte du voyage, comme « Valise » et « Documents ». Il n'y a plus de volet ouvert dans le volet.
2. En haut : « À savoir » et le nom du voyage, puis les destinations (celle du jour en premier), puis Urgences, « Le saviez-vous ? », Langue et Monnaie.
3. « Phrases utiles », « Monnaie » et « Tout savoir » ouvrent leurs écrans ; le retour revient sur « À savoir », puis sur la page du voyage.

## Voyages : ceux qui partent sur la grande carte (07/12)

1. Liste des voyages : sur la grande carte photo du prochain voyage (et sur celles d'« Ensuite »), en bas à droite, les ronds des participants du voyage (photo de profil, sinon l'initiale sur la couleur du membre), cerclés de blanc et qui se chevauchent un peu.
2. Un voyage de 6 participants : 4 ronds puis une pastille blanche « +2 ».
3. Ce sont les participants du voyage, pas tout le foyer. Toucher les ronds ouvre le voyage, comme le reste de la carte.
4. TalkBack : la carte se lit comme avant (« … avec Inès, Hugo… »), les ronds ne sont pas lus à part.

## Voyages : tracer ma journée, l'enregistrement (récit 151, 1/3)

Sur un vrai téléphone (le service au premier plan, la batterie et le GPS ne se testent pas à l'émulateur), un voyage en cours dont on fait partie.

1. Page du voyage : sous Valise, Documents, À savoir, Stories, la carte « Aujourd'hui · mer. 13 avril · (lieu du jour) » avec en tête « 📍 Tracer ma journée · Privé · un point par minute · jusqu'à 22 h » et son interrupteur éteint, puis l'hébergement de la nuit (« ✓ Bien arrivé » si on est arrivé) et les restos et spots du jour avec leur heure. Toucher un lieu ouvre sa page. Avant ou après le voyage, ou pour un suiveur : pas de carte.
2. Avec un compte enfant qui part : la carte est là, sans la ligne « Tracer ma journée ».
3. Première fois : toucher l'interrupteur ouvre la feuille « Tracer ta journée » (3 phrases). « Pas maintenant » : l'interrupteur reste éteint, rien d'autre.
4. « Autoriser ma position » : la fenêtre d'Android (Exacte / Approximative). Choisir « Approximative » : la feuille « Il faut ta position exacte » s'ouvre une seule fois ; l'interrupteur reste éteint.
5. « Exacte » + « Lorsque vous utilisez l'appli » : sur Android 13 et plus, la fenêtre des notifications si elle manque ; puis la ligne passe au vert, le point pulse, « Trace en cours · Depuis 9 h 12 · 0,0 km · privée ».
6. La notification « Trace de ta journée en cours · (lieu) · 8,4 km depuis 9 h 12 · s'arrête à 22 h » ne se balaie pas ; elle a « Voir le tracé » (ouvre la page du voyage) et « Arrêter ».
7. Marcher 10 minutes appli fermée, écran éteint : les km montent dans la notification ; en rouvrant l'appli, la ligne verte montre les mêmes km.
8. « Arrêter » dans la notification : la notification part, l'interrupteur s'éteint. Le relancer le même jour : « Depuis » garde l'heure du premier départ et les km reprennent là où ils étaient.
9. À 22 h (ou en avançant l'heure du téléphone) : la trace s'arrête, notification « Ta journée est tracée : 14,2 km · Voir mon tracé ». Sous 15 % de batterie, débranché : « Trace arrêtée : batterie faible ». Le lendemain matin, l'interrupteur est éteint.
10. Console Firebase : un seul document `trips/{voyage}/traces/{jour}_{membre}` par jour, mis à jour toutes les 10 minutes environ, jamais un par minute ; un autre membre du voyage ne peut pas le lire.

## Voyages : tracer ma journée, « Mon tracé » et le partage (récit 151, 2/3)

Sur un vrai téléphone, après une journée tracée (ou quelques heures avec deux arrêts d'au moins 15 minutes). L'APK de test n'a pas la clé Mapbox : la carte y est un fond bleu ciel avec la ligne, les rues ne s'affichent que dans l'APK de publication.

1. Trace en cours : toucher la ligne verte « Trace en cours » ouvre « Mon tracé · jour N » (tracé du moment) ; l'interrupteur au bout de la ligne, seul, arrête la trace. Le bouton de partage est remplacé par « Tu pourras le partager une fois la trace arrêtée. ».
2. Notification « Voir le tracé » (trace en cours) et « Ta journée est tracée : … km » (22 h) : elles ouvrent « Mon tracé » du jour, par-dessus la page du voyage ; Retour revient à la page du voyage.
3. Trace arrêtée : sous l'interrupteur éteint, « 🗺 Mon tracé du jour » ouvre le même écran.
4. Écran : « Mon tracé · jour N », sous le titre « jeu. 13 avril · (lieu) · 🔒 privé » ; la carte avec la ligne bleue bordée de blanc, le départ en vert, l'arrivée en carré foncé, les étapes numérotées ; trois chiffres (km parcourus, heures de trace, nombre d'étapes).
5. Liste : « Départ · (lieu) » avec l'heure, chaque étape (arrêt de 15 min ou plus) avec « 10 h 05 → 11 h 40 · 2,3 km avant », « Arrivée · (lieu) ». Une étape près d'un lieu du voyage (moins de 150 m) porte son nom avec ✓ ; sinon le nom de la rue ou de la ville.
6. « ↗ Partager mon tracé » : la feuille « Partager ton tracé du jour N ? » avec l'aperçu, « Visible par ceux qui suivent le voyage · N personnes », les deux phrases, « Partager » et « Pas maintenant ». Après « Partager » : le sous-titre passe à « ↗ partagé » et le bas de l'écran dit « ✓ Partagé avec ceux qui suivent le voyage ».
7. Console Firebase : `trips/{voyage}/sharedTraces/{jour}_{membre}` contient la ligne et les étapes, sans l'heure de chaque point ni des étapes.
8. Menu ⋯ « Retirer le partage » : le document `sharedTraces` part, l'écran repasse à « 🔒 privé ».
9. Menu ⋯ « Supprimer mon tracé » : la fenêtre « Supprimer ton tracé ? » ; « Supprimer » ferme l'écran, les documents `traces` et `sharedTraces` du jour partent, « Mon tracé du jour » disparaît de la carte « Aujourd'hui ». Une trace en cours s'arrête d'abord.
10. Avec le compte d'un enfant qui part ou d'un suiveur : ni « Tracer ma journée » ni « Mon tracé du jour ». Un autre adulte du voyage n'a que son propre tracé.

## Voyages : tracer ma journée, la story, la carte du jour et le trajet complet (récit 151, 3/3)

Un voyage en cours avec deux adultes qui ont partagé leur tracé du jour, et une story du jour avec au moins une photo. Dans l'APK de test (sans clé Mapbox), les cartes sont un fond bleu ciel avec les lignes.

1. Story du jour (page Stories ou carte de la gazette) : après les photos et vidéos, une dernière image « 🗺 Le tracé du jour » ; la barre du haut compte une case de plus.
2. Un seul tracé partagé : la carte avec départ, arrivée et étapes numérotées, « 14,2 km · 9 h 12 → 18 h 40 », les étapes en pastilles, le visage et « Lou · 14,2 km ».
3. Deux tracés partagés : une ligne par personne à sa couleur, sans étapes, et la légende des deux prénoms avec leurs km.
4. Cette image reste 5 secondes puis la story se ferme ; toucher à gauche revient à la dernière photo. Avec TalkBack : « Tracé du jour, 4 sur 4 », actions Suivante et Précédente.
5. Aucun tracé partagé ce jour-là : la story est comme avant, sans image de plus.
6. Page du voyage, carte « Aujourd'hui » : sous « Tracer ma journée », « 🗺 2 tracés partagés aujourd'hui », la carte et la légende ; puis les lieux du jour.
7. Avec le compte d'un suiveur qui ne part pas : la carte « Aujourd'hui » n'apparaît que si quelqu'un a partagé son tracé aujourd'hui, sans l'interrupteur.
8. « Retirer le partage » : la ligne disparaît de la carte « Aujourd'hui » et de la story.
9. Le lendemain du retour (ou en avançant la date du téléphone), écran Stories : « 🗺 Le trajet complet » au-dessus du film de fin, une ligne par personne et par jour, chaque personne de la même couleur tous les jours, et ses km du voyage.
10. Un invité d'une autre famille qui suit le voyage ne voit aucun tracé (ni story, ni carte, ni trajet).

## Voyages : le globe de la liste en vue satellite (VOY-2)

Sur un vrai téléphone, avec l'APK de publication (l'APK de test n'a pas la clé Mapbox).

1. Ouvrir « Voyages ». **Attendu :** le globe montre les vraies couleurs de la Terre (terres vertes et ocre, mers bleues), comme celui d'un voyage, jamais des continents blancs. Aucun nom de pays, aucune frontière, aucune route ; il tourne, avec les étoiles et les points des voyages.
2. Les premières secondes, ou avec un réseau lent : des terres beiges et des mers bleues, que les images recouvrent en arrivant.
3. Zoomer avec deux doigts : les images restent, toujours sans écriture.

## Graisse des boutons (AUDIT-32)

Sur un vrai téléphone : certaines captures montrent les mêmes boutons tantôt gras, tantôt fins.

1. Ouvrir Réglages > « Une idée ? Un souci ? », puis un formulaire de voyage. **Attendu :** « Envoyer » et « Enregistrer » ont la même épaisseur de lettres, demi-grasse.

## Accueil : passer d'une famille à l'autre (AUDIT-39)

Avec le compte d'un membre de deux familles, puis avec celui d'un membre d'une seule.

1. Membre d'une seule famille. **Attendu :** l'Accueil et le menu du compte n'ont pas changé.
2. Membre de deux familles, première ouverture. **Attendu :** une bulle « Tu as deux familles » sous l'arbre. « J'ai compris » la ferme ; elle ne revient pas à l'ouverture suivante.
3. Toucher l'arbre. **Attendu :** l'autre famille s'ouvre, et « Famille … est ouverte · Revenir » reste environ 3 secondes au-dessus de « ＋ Publier », et ne revient pas quand on quitte l'Accueil puis qu'on y retourne. TalkBack le dit, et laisse plus de temps.
4. Toucher « Revenir ». **Attendu :** la famille d'avant revient.
5. Toucher sa photo, en haut à droite. **Attendu :** « Mes familles » sous « Ma fiche », « ✓ Ouverte » sur celle qui est ouverte ; toucher l'autre l'ouvre.
6. Texte du téléphone au plus grand. **Attendu :** « Bonjour » commence sous la photo du compte, rien n'est coupé.

## Voyages : la page d'une étape, rangée (AUDIT-39)

1. Ouvrir une étape à l'étranger qui a un mot publié. **Attendu, dans l'ordre :** la carte de l'étape avec la météo et l'heure sur place en bas, le mot, les commentaires, le film, « Pratique sur place », « Découvrir … ».
2. « Pratique sur place » : les numéros d'urgence sont visibles tout de suite ; « Phrases utiles » et « Monnaie » s'ouvrent d'un geste. Un pays sans table de phrases : la ligne n'apparaît pas.
3. « Découvrir … » : quatre lignes fermées, « Le saviez-vous ? » en dernier. Tourner le téléphone : une ligne ouverte reste ouverte. TalkBack dit « Ouvert » ou « Fermé ».
4. Une étape en France : pas de « Pratique sur place ». Une étape sans mot publié : pas de commentaires.

## Voyages : le globe ne reste plus sans images (TileError du 22/12)

Sur un vrai téléphone, avec l'APK de publication (l'APK de test n'a pas la clé Mapbox).

1. Ouvrir « Voyages ». **Attendu :** le globe montre la Terre en vue satellite, avec les mêmes images que la carte d'un voyage (Esri), et il les garde après 10 secondes. Les crédits « © Mapbox … Esri … » se lisent juste au-dessus de la feuille.
2. « Nouveau voyage » : même globe, mêmes crédits.
3. Ouvrir « Voyages », passer aussitôt sur une autre appli pendant 15 secondes, revenir. **Attendu :** le globe satellite, pas la Terre dessinée.
4. Mode avion, puis ouvrir « Voyages ». **Attendu :** une Terre dessinée ou le paysage, et aucune ligne « TileError » dans Administration > Plantages : un réseau absent n'est pas un plantage.
5. Carte d'un voyage, « Lancer le voyage » : mêmes images satellite, crédits juste au-dessus de la carte blanche ; le vol, la pause et les boutons ne changent pas.

## Albums : ouvrir un album de l'autre famille sans changer de famille (retour du 23/12)

Avec le compte d'un membre de deux familles, la première famille ouverte.

1. « Albums », toucher un album marqué de l'autre famille : essayer « Moments », un album créé à la main, un événement et un voyage. **Attendu :** l'album s'ouvre aussitôt, l'appli ne redémarre pas, le nom de l'autre famille est sous le titre et les photos s'affichent.
2. Toucher une photo. **Attendu :** plein écran, on passe d'une photo à l'autre, les vidéos se lisent. « J'aime » et les commentaires marchent et se retrouvent dans l'autre famille, jamais dans la première.
3. **Attendu :** ni « Ajouter des photos », ni menu ⋯, ni grimaces, ni rangement : pour cela, il faut ouvrir l'autre famille.
4. Retour. **Attendu :** la liste des albums, toujours dans la première famille.
5. « Voir le voyage » ou « Voir l'événement » depuis cet album. **Attendu :** l'autre famille s'ouvre, sur ce voyage ou cet événement.
6. Un album de la famille ouverte. **Attendu :** rien n'a changé.
7. Une photo de cet album de l'autre famille en plein écran, 5 touchers rapides (retour du 24/12). **Attendu :** « ✨ Lancer » apparaît, comme sur une photo de la famille ouverte. Seul un téléphone ouvert sur cette autre famille est trouvé ; un téléphone ouvert sur la première ne reçoit rien.

## Gazette : jusqu'à 20 photos par publication (retour du 23/12)

« Publier Firebase » d'abord, l'APK ensuite : sans les règles, une publication de plus de 6 photos est refusée.

1. Accueil, « ＋ Publier », « Photo », choisir 20 photos. **Attendu :** les 20 vignettes s'affichent, « Publier » reste visible en bas et le carré ＋ disparaît.
2. En retirer une. **Attendu :** le carré ＋ revient.
3. « Publier ». **Attendu :** « Envoi de la photo 1 sur 19… » avance photo par photo, la fenêtre se ferme, puis la publication arrive dans la gazette.
4. **Attendu :** la tuile montre 4 photos et « +15 » ; un toucher ouvre les 19 photos, avec le compteur et la bande de vignettes.
5. Avec 2 vidéos, 18 photos au plus. Depuis la galerie, partager plus de 20 photos vers Familia : les 20 premières sont prises.
6. Sur un téléphone pas encore à jour. **Attendu :** les 19 photos s'affichent aussi.

## Gazette : l'histoire sans fin remonte à chaque phrase (retour du 23/12)

1. Une histoire est en cours depuis un autre jour, et une publication plus récente est au-dessus d'elle. Écrire la suite. **Attendu :** la tuile passe en haut de la gazette, sous « Aujourd'hui », avec la nouvelle phrase. Elle n'apparaît qu'une fois.
2. Sur le téléphone d'un autre membre. **Attendu :** la tuile est en haut aussi, sans notification.
3. Quand on écrit la fin, puis quand on vote. **Attendu :** la tuile remonte à l'ouverture de chaque temps, pas à chaque fin écrite ni à chaque voix.

## Défi du mois : l'arbre grandit dès une personne (retour du 24/12)

Après « Publier Firebase ». L'appli n'a pas besoin d'être mise à jour, sauf pour les textes d'aide.

1. Quelqu'un a déjà participé au défi du mois. Attendre 30 minutes, puis ouvrir « Défis ». **Attendu :** l'arbre porte les fruits du mois, et la Bonne nouvelle « L'arbre grandit grâce au défi : … » est là, une seule fois.
2. Un autre membre participe. **Attendu :** le compteur « x / y ont participé » avance, sans nouvelle annonce.
3. Le 1er du mois suivant. **Attendu :** un animal de plus dans l'arbre.
4. Le 15, sans avoir participé. **Attendu :** le résumé du jour dit toujours « le défi du mois t'attend ».

## Gazette : la tuile « L'arbre grandit » (retour du 24/12)

Après « APK de publication ».

1. Accueil, l'annonce « L'arbre grandit » de décembre, déjà publiée. **Attendu :** le même style que les autres tuiles : bandeau bleu, « DÉCEMBRE » en jaune, le sapin à droite, « Le mois de Noël », « Voir l'arbre », puis « J'aime » et « Commenter ». Les cœurs déjà donnés sont là.
2. « Voir l'arbre ». **Attendu :** la page Défis.
3. Toucher « J'aime », puis appui long. **Attendu :** le cœur se pose ; l'appui long propose cinq réactions.
4. « Commenter ». **Attendu :** le champ s'ouvre dans la tuile, et le commentaire s'affiche dessous.
5. Le mois suivant. **Attendu :** « Chacun peut encore participer ! » n'est plus affiché.

## Albums : déplacer des photos vers un événement passé sans photos (retour du 26/12)

Après « APK de publication ». Il faut un événement passé, visible par toi, sans aucune photo.

1. Albums, « Moments », appui long sur une de tes photos, « Déplacer vers un autre album ». **Attendu :** sous « Nouvel album », la partie « Événements passés sans photos » montre les trois plus récents, avec leur jour et « aucune photo ». Un rendez-vous de chaque semaine n'y est qu'une fois.
2. Écris le nom d'un événement plus ancien dans « Chercher un album… ». **Attendu :** il est trouvé, même sans photo, jusqu'à un an en arrière. Un événement à venir n'y est pas.
3. Choisis-le, « Déplacer ». **Attendu :** « 1 photo déplacée vers … », avec « Annuler ». L'événement apparaît dans Albums, avec sa photo.
4. « Annuler » juste après un autre déplacement. **Attendu :** la photo revient, et l'événement redevient « aucune photo ».

## « Qui est-ce ? » dans Albums (30/12)

Après « Publier Firebase » puis l'APK, avec au moins un « Qui est-ce ? » dévoilé.

1. « Albums » : sous la recherche, toucher « Qui est-ce ? ». **Attendu :** un seul album s'ouvre, avec les photos de tous les « Qui est-ce ? » dévoilés, tous mois confondus, la plus récente en premier.
2. Revenir, toucher « Moments » et ouvrir un mois. **Attendu :** plus aucune photo de « Qui est-ce ? » dedans.
3. Publier un « Qui est-ce ? », puis le dévoiler. **Attendu :** sa photo arrive dans l'album « Qui est-ce ? », jamais avant le dévoilement.
4. Dans cet album, déplacer une de tes photos vers un autre album, puis « Annuler ». **Attendu :** elle revient. En déplaçant une photo d'un autre album, « Qui est-ce ? » n'est pas proposé.

## « Qui est-ce ? » : plusieurs visages sur une photo (30/12)

Après « Publier Firebase » puis « APK de publication ». Il faut deux téléphones, ou deux comptes : l'auteur et quelqu'un qui devine.

1. L'auteur : « Qui est-ce ? », « Publier une photo », choisis une photo de groupe et touche un visage. **Attendu :** un numéro apparaît et la feuille des noms s'ouvre. Choisis quelqu'un de la liste.
2. Agrandis la photo avec deux doigts, puis touche un visage au fond. **Attendu :** le numéro tombe sur le visage touché. Écris un nom de plus de 50 caractères : il va à la ligne, il n'est pas coupé.
3. Place un repère sur un visage inconnu, « Je ne sais pas qui c'est », puis « Publier ». **Attendu :** la page de la photo montre les numéros.
4. L'autre personne : touche le numéro 1, choisis un nom, laisse un visage vide, « Envoyer ma réponse ». **Attendu :** le visage laissé dit « Je ne connais pas ». Elle voit qui a répondu, jamais les réponses des autres.
5. L'auteur rouvre la photo. **Attendu :** « Encore n à décider ». « Lire et valider » montre chaque réponse avec le prénom de qui l'a donnée ; un nom pris dans la liste porte déjà ✓ ou ✕. « Retenir » donne son nom au visage inconnu.
6. Change un choix puis touche la flèche de retour. **Attendu :** « Partir sans valider ? ». Continue, puis « Valider les réponses ». **Attendu :** « Validé ✓ ».
7. L'autre personne change une réponse écrite librement. **Attendu :** l'auteur a de nouveau « Encore 1 à décider ».
8. « Dévoiler maintenant ». **Attendu :** chacun voit les vrais noms, « Trouvé grâce à … », et les réponses de chacun en touchant un prénom. Une réponse pas encore jugée porte « À valider ».
9. Albums, « Qui est-ce ? », ouvre la photo, « Voir les noms », touche un visage. **Attendu :** son nom s'affiche en bas. « Cacher les noms » enlève les repères. Une photo d'avant n'a pas ce bouton.
10. Avec « Dévoiler plus tôt » coché, attends que tous ceux qui ont l'appli aient répondu. **Attendu :** l'auteur seul reçoit « Tout le monde a répondu. À toi de valider les réponses. », une fois. Un appui ouvre la photo. Dès qu'il valide, tout se dévoile.
11. Ouvre un « Qui est-ce ? » publié avant la mise à jour et pas encore dévoilé. **Attendu :** rien n'a changé, même son auteur ne lit pas les réponses avant la date.
12. Sur une photo à plusieurs visages, « Cacher les numéros ». **Attendu :** les cercles, les numéros et le nom affiché disparaissent, la photo se voit en entier. « Voir les numéros » les remet. Toucher la photo à côté des visages fait pareil.
13. En publiant une photo, cache les numéros puis touche la photo. **Attendu :** les numéros reviennent, aucun nouveau repère n'est ajouté.

## La page ouverte d'une tuile de la gazette (30/12)

Avec un thème photo (Apparence), « Tout l'écran ».

1. Sur l'Accueil, touche « Commenter » sous un « Qui est-ce ? ». **Attendu :** sur la page crème, la tuile est crème, avec une ombre légère. Elle n'est plus grise.
2. Regarde le « ? » sur la photo, « J'aime » et « Commenter ». **Attendu :** ils sont écrits en gras, même juste après avoir fermé puis rouvert l'appli.
3. Reviens à l'Accueil. **Attendu :** les tuiles y laissent toujours voir la photo du thème.

## Un « Qui est-ce ? » dévoilé remonte dans la gazette (01/01)

1. Publie un « Qui est-ce ? », puis une ou deux autres publications. **Attendu :** le « Qui est-ce ? » descend, son bandeau dit « lance un Qui est-ce ? ».
2. Ouvre-le, « Dévoiler maintenant », reviens à l'Accueil. **Attendu :** la même tuile est passée en haut, « dévoile son Qui est-ce ? » avec l'heure du dévoilement. Il n'y en a pas deux, et ses « J'aime » sont toujours là.
3. Laisse un autre « Qui est-ce ? » arriver à sa date (18 h), l'Accueil ouvert. **Attendu :** sa tuile remonte toute seule.
4. Après le dévoilement, corrige l'indice ou la réponse. **Attendu :** la tuile ne remonte pas une deuxième fois.
