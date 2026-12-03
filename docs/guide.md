# Guide technique et historique

[Retour au README](../README.md)

Les sections versionnées décrivent les évolutions du projet. Les informations de la version actuelle figurent dans le README principal.

## Icônes 0.4.1

Navigation et actions courantes harmonisées avec Its Hover, rendues en Compose. Couleurs, logos et contrôles spécialisés conservés. Licence et provenance : [docs/itshover.md](itshover.md).

# SonFire Weather 0.4.0

Application Android native de météo, indépendante des autres applications SonFire. Android 10 minimum (API 29), SDK cible 35. Kotlin, Jetpack Compose et Material 3.

## Utilisation

Au premier lancement, choisissez votre ville avec la recherche par nom ou code postal. Aucun accès GPS n’est demandé. Les résultats précisent région et pays ; choisissez le bon homonyme. Jusqu’à dix villes peuvent être conservées dans l’onglet Villes.

- Aujourd’hui : température, ressenti, conditions, minimum/maximum, prévisions horaires et courbe de température.
- 7 jours : conditions, températures minimum/maximum et probabilité de précipitations.
- Détails : vent, rafales, humidité, précipitations actuelles, lever/coucher et UV maximum du jour.
- Réglages : température °C/°F et ciel animé ou fixe.

Le ciel suit les codes météo WMO reçus : soleil ou lune, nuages, brouillard, pluie, neige, éclairs ponctuels. Le jour et la nuit utilisent les horaires solaires de la ville sélectionnée. L’animation s’arrête lorsque l’activité n’est plus visible. Les animations illustrent les conditions ; elles ne constituent pas une observation du ciel par caméra ou satellite.

Les heures sont celles de la ville, pas nécessairement celles du téléphone. Les valeurs manquantes sont indiquées par un tiret. Les précipitations horaires affichent une probabilité en %, pas un volume mesuré.

## Réseau et vie privée

Données : Open-Meteo, géocodage GeoNames via Open-Meteo. Aucun compte, publicité, télémétrie ou serveur SonFire. Les noms recherchés, coordonnées choisies et adresse IP sont transmis aux services météo lors des requêtes HTTPS. Permissions : Internet, état du réseau et réception du redémarrage pour les tâches du widget ; aucun accès GPS.

Les dernières prévisions de chaque ville sont conservées sur le téléphone et datées. Après un échec réseau, elles restent affichées avec un message. L’interface signale les données anciennes après une heure ; des heures dépassées ne sont pas affichées comme des prévisions futures. Une actualisation automatique est tentée au retour dans l’application si les données ont plus de quinze minutes. L’actualisation manuelle est limitée à une tentative par minute. Sans widget installé, aucun transfert périodique en arrière-plan n’est programmé.

## Nouveautés 0.2.0

La carte « Votre journée, en un regard » a été retirée de l’accueil à la demande de l’utilisateur.

- Touchez une carte horaire pour voir le ressenti, le risque et le volume de précipitations, le vent, les rafales et l’humidité. Les anciens caches peuvent ne pas avoir ces nouvelles valeurs : un tiret reste affiché jusqu’à l’actualisation.
- Les cartes Villes montrent les températures et conditions enregistrées avec leur fraîcheur. En ouvrant cet onglet, les caches sont lus puis les prévisions anciennes sont actualisées, une ville après l’autre.
- Balayez horizontalement la zone de la grande température pour changer de ville. Les boutons précédent/suivant offrent la même action sans geste.
- Le ciel passe progressivement d’une palette à l’autre, avec des couleurs d’aube et de crépuscule dans les 45 minutes autour du lever/coucher, un paysage discret et des nuages aux mouvements continus.

## Widget Android

Dans Réglages, touchez **Ajouter le widget Android**, puis confirmez dans le lanceur. Si cette action n’est pas proposée par le lanceur, faites un appui long sur l’écran d’accueil → Widgets → SonFire Weather.

Chaque widget conserve ses propres réglages : ville fixe ou suivi de la ville affichée dans l’application, opacité du fond (20–100 %) et présentation compacte. Le bouton ⚙ du widget ouvre ses réglages ; sa taille physique se règle avec les poignées du lanceur. Si sa hauteur passe sous 180 dp, la présentation compacte est appliquée pour préserver la place. Une ville retirée n’est jamais remplacée silencieusement par une autre dans un widget fixé sur elle : reconfigurez-le.

Un appui sur un widget ouvre ses prévisions. Les widgets existants sans configuration continuent de suivre la ville de l’application. Les unités restent celles de l’application.
Une tâche JobScheduler persistante tente une actualisation toutes les 30 minutes seulement lorsqu’un widget est installé. Android peut la retarder selon la batterie, le réseau et les quotas. Le bouton ↻ demande une tâche réseau pour les villes des widgets ; des données de moins de quinze minutes peuvent être réutilisées. Ce n’est pas une heure d’actualisation garantie. Un appui sur le widget ouvre l’application. Les erreurs conservent le cache et sont indiquées. En retirant le dernier widget, les tâches sont annulées ; l’arrêt forcé de l’application empêche leurs exécutions tant que le système ne l’autorise pas à nouveau.

Les permissions réseau système et réception de redémarrage permettent les tâches réseau persistantes ; aucune permission de localisation ou d’alarme exacte n’est ajoutée.

Retirer une ville efface son cache. Aucun autre fichier ni aucune donnée d’une autre application SonFire n’est modifié. Aucun média ou météo fictive n’est affiché en production : les fixtures sont réservées à l’APK de tests.

## Construire et installer

JDK 17, Android SDK 35, accès aux dépôts Gradle lors du premier téléchargement :

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

APK : `app/build/outputs/apk/debug/app-debug.apk`. Identifiant : `fr.sonfire.weather`, version 0.4.0 (4). Signature debug ; ne pas désinstaller pour une mise à jour. Pour distribuer une version release, configurer sa propre clé via des secrets externes et conserver cette clé pour les futures mises à jour. Aucune clé de production fournie.

## Données et licence

[Open-Meteo](https://open-meteo.com/) fournit ses données sous CC BY 4.0. Son endpoint gratuit est destiné à un usage non commercial, soumis à ses quotas et conditions. Une utilisation commerciale exige de réexaminer le plan d’accès. L’attribution est accessible dans l’interface. Les prévisions sont issues de modèles et peuvent évoluer ; il n’y a pas de vigilance officielle, qualité de l’air ou alertes dans cette version.

Voir [architecture](architecture.md), [tests](testing.md) et [notices](../THIRD_PARTY_NOTICES.md).

## Nouveautés 0.3.0

### Journées et courbes

Dans 7 jours, touchez une journée pour voir ses heures, les températures, les probabilités de précipitations, les horaires solaires et les graphiques. Le nombre d’heures suit le fuseau de la ville : 23 ou 25 heures restent possibles lors d’un changement d’heure. Les fiches horaires sont accessibles depuis cette page.

Les graphiques de l’accueil et de la journée proposent température, pluie en mm, probabilité en % et vent en km/h. Touchez ou glissez sur la courbe, ou utilisez le curseur accessible. Les valeurs absentes restent des tirets ; la ligne est interrompue lorsque des données manquent.

### Ambiances

Réglages → Votre ambiance : Ciel immersif, Noir AMOLED ou Minimaliste. Le choix est conservé. Les thèmes AMOLED et minimaliste suppriment le ciel décoratif ; les accents violet et cyan restent présents. Le résumé précédemment retiré reste absent de l’accueil.

### Radar

Onglet Radar : carte centrée sur la ville, zoom de 5 à 7, historique RainViewer d’environ deux heures, curseur temporel et lecture/pause. C’est un historique observé, pas un déplacement futur prédit. L’heure affichée est celle du téléphone et correspond à l’image effectivement chargée. Pendant le chargement suivant, l’image précédente et sa date restent cohérentes.

Le marqueur désigne le centre de la ville choisie, pas la position GPS. Fond cartographique : © OpenStreetMap contributors ; radar et couverture : RainViewer. Les attributions sont visibles et ouvrent les sources. Les zones sombres signalent l’absence de couverture ; l’absence de couleur ne prouve pas une absence de pluie.

Les recherches météo restent chez Open-Meteo. Ouvrir Radar transmet les indices des tuiles de la région affichée à OpenStreetMap et RainViewer, avec l’adresse IP réseau. Aucun chargement radar avant l’ouverture de cet onglet. L’animation se suspend hors écran et l’index radar est revérifié toutes les cinq minutes lorsque l’écran est actif. Pas de carte hors ligne complète ni de téléchargement de région.

Les tuiles visibles sont mises en cache, avec identification SonFireWeather et respect des en-têtes HTTP pour OpenStreetMap (sept jours par défaut). Les données radar peuvent être absentes et ces services n’ont pas de disponibilité garantie. RainViewer est destiné ici à l’usage personnel demandé ; réexaminer ses conditions avant une redistribution commerciale.

## Radar repensé — 0.4.0

L’onglet Radar est désormais un écran de carte dédié : pas de grande carte noyée dans une liste défilante. Les crédits restent visibles dans le pied de page, y compris en plein écran.

- Glisser la carte pour explorer les environs ; les tuiles sont chargées après la fin du geste, pas à chaque pixel.
- Pincer pour changer de niveau de zoom ou utiliser + / −. La limite publique du radar reste 7 ; aucun zoom supplémentaire fictif.
- Recentrer sur la ville avec le bouton cible. Le point violet indique cette ville, pas une position GPS.
- Plein écran pour masquer la navigation de l’application ; retour Android ou le bouton dédié permettent de revenir au mode normal.
- Images précédente/suivante, lecture/pause et trois vitesses. La pause reste disponible pendant le chargement de l’image suivante.
- Le panneau des options règle le fond sombre/standard et l’opacité des précipitations. Zoom, vitesse, opacité et fond sont conservés localement ; le déplacement de carte est conservé pour la ville pendant l’utilisation et les changements de configuration.
- L’heure principale correspond toujours à l’image réellement chargée. L’historique observé n’est pas une prévision future ; les données trop anciennes ou incomplètes sont signalées.

Le panneau s’adapte au paysage ; les options détaillées et les panneaux peuvent défiler si l’espace ou la taille du texte l’exige. Les images décodées sont réutilisées dans un cache mémoire limité à 20 Mo, avec décodage hors du thread d’interface. Les règles du cache disque et les sources restent inchangées. L’effet sombre transforme uniquement l’affichage du fond OpenStreetMap ; les valeurs radar ne sont pas recolorées.
