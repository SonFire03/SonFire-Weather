# Vérifications — 8 novembre 2026

Les résultats 0.2.0 sont présentés à la fin. Les sections 0.1.0 sont conservées comme historique.

## Compilation et installation 0.1.0 (historique)

Depuis le dossier sonfire-weather :

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug installDebug installDebugAndroidTest
```

BUILD SUCCESSFUL. APK principale et APK de tests installées sur Galaxy S23+ SM-S916B, Android 17, sans désinstallation ni effacement. Version finale après correction du contraste du texte et indication de l’heure des conditions modélisées.

**8 tests JVM réussis**, aucun échec : groupes de codes WMO, conversion de température, valeurs absentes, coordonnées invalides, identité des villes, filtrage des heures dépassées, données anciennes et limites jour/nuit dans le fuseau de la ville.

Lint : **0 erreur, 8 avertissements** (SDK cible, versions de bibliothèques et configuration d’extraction des sauvegardes). Aucune baseline ni désactivation d’erreur.

## Android sur fixtures et réseau réel

```sh
adb shell am instrument -w -e live true fr.sonfire.weather.test/fr.sonfire.weather.WeatherInstrumentation
```

**17 contrôles réussis sur la version finale**, dont :

1. Analyse de la fixture de prévisions (168 heures, 7 jours).
2. Dates Unix dans le fuseau de la ville.
3. Données absentes conservées comme absentes, jamais remplacées par zéro.
4. Réponse invalide rejetée.
5. Paramètres structurés pour recherche Unicode.
6. Écriture et relecture du cache.
7. Échec de requête conservant le cache précédent.
8. Relecture de la ville enregistrée.
9. Affichage de la prévision contrôlée dans l’activité.
10. Nom de la ville visible.
11. Navigation sept jours.
12. Navigation villes.
13. Persistance des unités et de la désactivation des animations.
14. Changement des données de scène vers un orage.
15. Erreur de limite de requêtes affichée avec le cache.
16. **Requête HTTPS réelle** de géocodage de Lyon depuis le téléphone.
17. **Requête HTTPS réelle** des prévisions de Paris depuis le téléphone.

Sans `-e live true`, seuls les quinze contrôles reproductibles sont exécutés. La fixture est synthétique et réservée à l’APK de tests. Les préférences sont isolées dans un fichier à nom aléatoire ; l’activité utilise un modèle de test injecté, puis est fermée. Aucun favori ni réglage personnel n’est changé. Aucun faux résultat n’alimente l’application de production.

La capture du scénario contrôlé a été inspectée ; un défaut de contraste a été corrigé, puis compilation, installation et les 17 contrôles ont été réexécutés avec succès. Des appels réels aux endpoints officiels ont également été effectués depuis le PC après une première tentative isolée échouant en DNS.

Ne jamais lancer connectedDebugAndroidTest ni une autre tâche UTP sur le téléphone personnel. Ne jamais désinstaller, vider les données ou modifier les sessions d’une autre application pour un test.

## Non exécuté

TalkBack, grandes polices, paysage, tablette, autonomie et fluidité sur longue durée ; coupure physique du réseau et redémarrage complet du téléphone. Les valeurs nulles et erreurs réseau sont vérifiées avec un transport contrôlé ; une panne réelle du service n’est pas provoquée. Le rendu de tous les phénomènes n’a pas été revu manuellement dans toutes les tailles d’écran. Les tests ne valident pas la précision météorologique des modèles.

## Livrable 0.1.0 (historique)

- Package : `fr.sonfire.weather`.
- Version : `0.1.0`, code `1`, min SDK 29, cible 35.
- APK : `app/build/outputs/apk/debug/app-debug.apk` (environ 22 Mo).
- Signature Android Debug v2 vérifiée avec apksigner 37.0.0.
- SHA-256 certificat : `b7af52a4d1fd464a901ef2c61640b796f2215d516adc913895764a041d5fe822`.
- SHA-256 APK : `adfd314be228a12bd08e55fb658e2eec4f59f51b383666d1c3e5e182b2849f8d`.
- Métadonnées vérifiées avec aapt 37.0.0. Aucune permission GPS ou stockage ; Internet et permission interne de receiver AndroidX uniquement.

Le hash identifie uniquement l’APK produite et ne concerne aucun média des autres applications.

## Version 0.2.0 — cinq améliorations et interface

Commandes réellement exécutées sur la version finale :

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug installDebug installDebugAndroidTest
adb shell am instrument -w -e live true fr.sonfire.weather.test/fr.sonfire.weather.WeatherInstrumentation
```

BUILD SUCCESSFUL. Installation compatible sur Galaxy S23+ Android 17. **18 tests JVM** (8 existants et 10 nouveaux) réussissent. Lint : **0 erreur, 11 avertissements**, sans baseline ; les avertissements concernent les versions/SDK, des attributs de widget ignorés avant Android 12 et l’extraction des sauvegardes désactivées.

Les tests JVM nouveaux couvrent le résumé : première précipitation, priorité des orages/neige, probabilités absentes, exclusion du lendemain et des heures dépassées, rafales restantes, éclaircies et faible risque ; ils vérifient aussi les palettes solaires, l’ordre circulaire des villes et l’heure locale d’un fuseau à décalage non entier (Katmandou).

**25 contrôles Android réussis**, dont les deux requêtes HTTPS réelles déjà décrites, avec vérification supplémentaire des nouveaux champs horaires renvoyés par l’API. Les contrôles ajoutés portent sur :

- Analyse de ressenti/vent/volume horaires.
- Réponse tardive après retrait d’un cache : le cache n’est pas recréé.
- Ouverture réelle de la fiche horaire depuis une carte.
- Deux prévisions dans les cartes Villes.
- Ouverture puis annulation d’une confirmation de retrait, sans modifier les villes.
- **Geste horizontal injecté sur l’écran du téléphone**, sélectionnant la ville suivante.
- RemoteViews du widget appliquées à un conteneur isolé : nom, température, absence de données, état d’échec, mesure à 280 × 180 dp sans débordement du dernier enfant.
- Fournisseur du widget présent dans AppWidgetManager.

Les autres contrôles de cache, données absentes, navigation, unités, animations, scènes et erreur 429 restent exécutés. Tous utilisent un repository et des préférences de fixture isolés. Aucun widget personnel n’est ajouté, retiré ou reconfiguré. Le runner vérifie que la liste des identifiants des widgets est inchangée.

Un premier essai a détecté que la position de défilement persistait entre les onglets et masquait le titre de la page suivante. La liste revient désormais en haut lors d’un changement d’onglet ou de ville ; les contrôles Android passent après correction. Les captures d’accueil et de fiche horaire ont été inspectées.

### Limites spécifiques

Le rendu RemoteViews dans un conteneur **ne prouve pas** l’installation sur le lanceur. Le placement/redimensionnement du widget, le déclenchement réel du JobScheduler après trente minutes, les restrictions batterie et la reprise après redémarrage n’ont pas été exécutés. La validation du fournisseur et du manifeste ne remplace pas ces essais. Les différentes palettes solaires sont testées comme données ; elles n’ont pas toutes fait l’objet d’une inspection visuelle sur appareil.

### Protocole court du widget sur le S23+

1. Choisir une ville, vérifier les prévisions dans l’application et toucher Réglages → Ajouter le widget Android ; confirmer avec le lanceur.
2. Comparer température, ville, date et unités, puis changer de ville dans l’application et vérifier le widget.
3. Toucher ↻, revenir après au moins quinze minutes pour une nouvelle requête, puis vérifier la date. Sans réseau, vérifier que le cache reste affiché et qu’une donnée ancienne est signalée ; le système peut attendre le retour du réseau avant de démarrer le job.
4. Laisser le téléphone au repos au moins trente minutes : noter l’exécution réelle, qui peut être différée par Android. Tester ensuite un redémarrage sans effacer de données.
5. Retirer le dernier widget de test et vérifier l’annulation des jobs 7301/7302 avec dumpsys jobscheduler. Ne pas retirer un widget personnel pour faire passer un test.

### APK 0.2.0

- Package : `fr.sonfire.weather`, version **0.2.0**, code **2**, SDK min 29 et cible 35.
- Chemin : `app/build/outputs/apk/debug/app-debug.apk`.
- Signature debug v2 vérifiée par apksigner ; certificat inchangé.
- SHA-256 de l’APK : `123e93bd8517f2f56cd7e2cbe71548dd4b3c3859e2fd320474cc3a79c37db555`.
- Permissions ajoutées : ACCESS_NETWORK_STATE et RECEIVE_BOOT_COMPLETED ; aucun GPS, stockage, microphone ou alarme exacte.

Les empreintes de livrable n’ajoutent aucune fonction d’empreinte ou de déduplication des médias.

## Retrait de la carte de résumé

À la demande utilisateur, la carte « Votre journée, en un regard » n’est plus affichée dans l’accueil. `./gradlew lintDebug assembleDebug installDebug` : BUILD SUCCESSFUL, installation compatible sur le S23+. Aucun nouveau test ni parcours instrumenté exécuté pour ce retrait visuel. Version déclarée inchangée : 0.2.0 (2). Le SHA-256 de l’APK actuelle remplace celui de la compilation précédente : `bd95e1bfdb86ca86c52d6ef7fa08386552509cebc73357cc57cdb5f2615afd9b`.

## Version 0.3.0 — cinq extensions

La version décrite dans cette section historique est 0.3.0 (code 3). Commandes exécutées sur cette version :

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug installDebug installDebugAndroidTest
adb shell am instrument -w -e live true fr.sonfire.weather.test/fr.sonfire.weather.WeatherInstrumentation
```

**BUILD SUCCESSFUL**, mise à jour compatible sur le S23+ Android 17, sans désinstallation ni effacement. **28 tests JVM réussis**, zéro échec. Lint : zéro erreur et 14 avertissements (versions, SDK, attributs de widget sur API anciennes, extraction des sauvegardes et ressources devenues inutilisées).

Les dix tests JVM ajoutés couvrent les journées locales de 23/25 heures, la sélection d’une date sans mélange avec le lendemain, l’index de graphique borné, les unités et valeurs manquantes, les tuiles Web Mercator visibles, les pôles et la ligne de changement de date, les chemins radar alphanumériques sûrs, les limites d’opacité et la résolution d’une ville fixe de widget supprimée.

**37 contrôles Android réussis sur la version finale**, comprenant les parcours antérieurs et les ajouts :

- Métadonnées RainViewer à chemins hexadécimaux et rejet d’un host non autorisé.
- Ouverture d’une journée depuis sa carte de prévision.
- Changement de métrique du graphique et sélection de 03:00 par l’action d’accessibilité du curseur, avec vérification de la valeur affichée.
- Stockage indépendant des options de deux widgets de fixture, puis suppression d’une seule configuration sans affecter l’autre.
- Thème AMOLED persistant, sélection du mode minimaliste, puis retour au mode immersif.
- Recherche de lieu et météo réellement demandées à Open-Meteo.
- Index radar réellement reçu, et PNG de carte OpenStreetMap, pluie RainViewer et couverture décodés pour la zone de test de Paris.
- **Ouverture de l’onglet Radar et lecture réelle de l’animation** : l’horodatage de l’image affichée change après lecture ; arrêt par le bouton pause.

Les préférences de modèle, villes, options et erreurs sont isolées dans les fixtures. Les réglages de widgets personnels ne sont pas modifiés. Le radar réel écrit uniquement des tuiles publiques dans le cache privé de l’application. Aucun fichier ou session d’une autre application n’est touché.

Le test renforcé du graphique a d’abord échoué en lisant une ancienne copie de l’arbre d’accessibilité, alors que la capture montrait bien 03:00. Le runner attend désormais les événements et purge son cache d’accessibilité lorsque l’API le permet. Ce constat n’est pas présenté comme un bug confirmé du rendu. Les curseurs discrets utilisent un arrondi au plus proche pour éviter une troncature due aux flottants.

Les commandes de lecture radar ont été placées avant la carte et les attributions dans un pied fixe de l’onglet. L’ancienne image conserve son horodatage pendant le chargement de la suivante. Après ces ajustements, compilation, installation et les 37 contrôles passent. Les captures de journée et de fiche horaire ont été inspectées ; la capture radar a été produite, sans inspection visuelle locale complète. Les contrôles d’image et de lecture ne constituent pas une validation de la précision météorologique ou du positionnement par géomètre.

### Non exécuté

Configuration initiale d’un widget réellement lié au lanceur, reconfiguration par son bouton, redimensionnement de plusieurs widgets réels, cycle périodique de trente minutes, veille profonde, redémarrage, et suppression d’un widget réel. Le rendu RemoteViews et les préférences ne remplacent pas ces essais. Les modes AMOLED/minimaliste sont sélectionnés et persistés sur Android ; les grandes polices, TalkBack complet et tous les formats paysage restent à revoir. Une panne réelle de chaque serveur de tuiles n’a pas été provoquée. Sans `-e live true`, les étapes réseau et lecture radar réelle sont omises.

### Essai manuel des widgets

Ajouter deux widgets de test depuis le lanceur. Via ⚙, fixer chacun sur une ville différente ; régler opacité et présentation compacte. Changer de ville dans l’application et vérifier que les villes fixes restent inchangées. Cliquer sur un widget pour ouvrir ses prévisions. Redimensionner, puis retirer uniquement un widget de test et vérifier que l’autre conserve ses réglages. Observer une actualisation après au moins trente minutes et après redémarrage ; Android peut différer les jobs. Ne pas supprimer un widget personnel pour faire passer ce test.

### APK actuelle

- Identifiant `fr.sonfire.weather`, version **0.3.0**, code **3**, minimum API 29, cible 35.
- `app/build/outputs/apk/debug/app-debug.apk`.
- Signature debug v2 vérifiée par apksigner 37.0.0, certificat inchangé.
- SHA-256 : `90d3917bd16a3430bbcb25965604fc711b09941fa99fe49e7e055d70da86bdd1`.
- Métadonnées vérifiées par aapt 37.0.0. Aucune nouvelle permission pour le radar, les thèmes ou les réglages des widgets.

Le code et l’APK ne réintroduisent pas la carte de résumé retirée de l’accueil ni les empreintes de médias des autres applications.

## Version 0.4.0 — radar repensé

Commandes de construction et d’installation exécutées :

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug installDebug installDebugAndroidTest
adb shell am instrument -w -e live true fr.sonfire.weather.test/fr.sonfire.weather.WeatherInstrumentation
```

BUILD SUCCESSFUL, installation compatible sur Galaxy S23+ Android 17. **36 tests JVM réussis** (8 tests géographiques nouveaux), zéro échec. Lint : **0 erreur, 17 avertissements** (SDK, versions de dépendances, attributs de widget ignorés sur API anciennes, extraction des sauvegardes et ressources devenues inutilisées).

Les tests géographiques vérifient aller/retour de projection, déplacement nul, sens des déplacements, boucle de longitude et borne des pôles, repère relatif à la caméra, tuiles visibles sur des viewports rectangulaires et limites du zoom public.

Une exécution a réussi **50 contrôles Android**, dont les contrôles existants des prévisions et des requêtes réelles, la lecture du radar réel à l’écran et treize contrôles supplémentaires du nouveau radar sur fixtures. Ceux-ci injectent un RadarSource de test avec des bitmaps originaux et sans réseau :

1. Chargement de la dernière image.
2. Image précédente.
3. Image suivante.
4. Zoom par bouton demandant les bonnes tuiles.
5. Glissement réel au doigt modifiant la caméra.
6. Recentrage sur la ville.
7. **Pincement à deux doigts injecté** modifiant le niveau de zoom.
8. Bascule de la commande plein écran.
9. Accès aux options de calque.
10. Pause alors que la requête suivante est volontairement bloquée.
11. Échec simulé exposant une relance, avec image précédente conservée.
12. Relance récupérant les données.
13. Capture de fixture.

Le premier essai du nouveau radar avait un test qui lançait la lecture dès l’apparition du bouton, avant que la carte soit chargée. Le runner attend maintenant l’horodatage effectif. La capture de fixture en JPEG réduit a été inspectée et a conduit à rendre explicitement blanc le nom de ville, qui héritait d’une couleur peu lisible dans ce contexte de test. Les données anciennes sont signalées dans le badge, y compris sur la disposition compacte.

Les fixtures sont injectées sans accès aux préférences radar-display ; aucun réglage, fichier musical, session ou widget personnel n’est effacé. Les sources publiques réelles restent testées séparément avec live=true. Les captures géographiques synthétiques ne sont pas présentées comme des observations réelles de pluie.

### Limites

Le comportement en paysage, les polices fortement agrandies, TalkBack complet, les performances/autonomie sur longue durée et la bascule physique de l’activité par retour Android depuis le plein écran restent à tester manuellement. Le test de plein écran contrôle la commande et l’état injecté ; il ne remplace pas une revue de tous les insets système. Les trois vitesses sont implémentées, sans mesure instrumentée de cadence. Les essais longs du widget restent non exécutés.

### Livrable 0.4.0

- Identifiant : `fr.sonfire.weather`, version **0.4.0**, code **4**, min SDK 29, cible 35.
- APK : `app/build/outputs/apk/debug/app-debug.apk`.
- SHA-256 : `9605d4cd64a2176588e09402a8b31680c70495d0f78acfed952e2d32589142a3`.
- Signature debug v2 vérifiée par apksigner, certificat inchangé.

La section ci-dessous consigne le résultat du dernier passage après les ajustements visuels finaux.

### Dernier passage 0.4.0

Après les derniers ajustements de contraste et de badge ancienneté : compilation, lint et installation réussis ; runner `-e live true` : **PASS weather checks: 50**. La capture finale de fixture a été inspectée. Les 36 tests JVM restent réussis sur cette compilation.
