# Notices — SonFire Weather 0.4.0

Code SonFire sous licence MIT : LICENSE. Ciel, icônes et illustrations sont des dessins natifs du projet. Aucun fichier Flaticon ni image commerciale n’est distribué.

Dépendances directes distribuées sous Apache License 2.0 :

| Composant | Version |
|---|---|
| AndroidX Core KTX | 1.13.1 |
| AndroidX Activity Compose | 1.9.3 |
| AndroidX Lifecycle ViewModel/Runtime Compose | 2.8.7 |
| AndroidX Compose UI | 1.7.4 |
| AndroidX Material 3 | 1.3.0 |
| Kotlin coroutines Android | 1.9.0 |

Outils de construction : Kotlin et compilateur Compose 2.0.21, Android Gradle Plugin 8.6.1, wrapper Gradle 8.7. JUnit 4.13.2 (EPL 1.0) est utilisé uniquement dans les tests. Aucun moteur multimédia ni binaire yt-dlp n’est distribué.

Texte Apache : docs/licenses/Apache-2.0.txt. Conserver les avis de copyright, licences et NOTICE applicables en redistribution. Le graphe résolu est archivé dans docs/dependencies-debug.txt. L’audit individuel des notices de toutes les dépendances transitives n’est pas terminé.

## Services de données

Prévisions : [Open-Meteo](https://open-meteo.com/), [licence CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Recherche de lieux : [GeoNames](https://www.geonames.org/) via Open-Meteo. Attribution disponible au bas des écrans de l’application. Données arrondies, converties en °F sur demande et représentées graphiquement, sans modification des modèles météo.

[Conditions Open-Meteo](https://open-meteo.com/en/terms) : endpoint gratuit réservé aux usages non commerciaux, sous quotas. Pas de garantie de disponibilité ni de prévision exacte. Aucune copie des données réelles n’est incluse dans l’APK de production ; cache acquis uniquement après utilisation. Les fixtures synthétiques sont incluses seulement dans l’APK de tests.

La version 0.2.0 ajoute uniquement des API Android natives pour le widget (RemoteViews, JobScheduler) ; aucune nouvelle dépendance distribuée.

## Cartographie et radar — 0.3.0

Aucune nouvelle bibliothèque de carte : rendu Canvas et API Android. L’implémentation de projection Web Mercator est locale. Images acquises à la demande, aucune tuile distribuée dans l’APK.

- Radar et masque de couverture : [RainViewer](https://www.rainviewer.com/), [API et conditions](https://www.rainviewer.com/api.html). Usage personnel/éducatif ; attribution visible avec lien. Disponibilité non garantie. Historique passé uniquement ; aucune annonce de nowcast universel.
- Carte : © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), données ODbL, cartographie standard sous les conditions de la fondation OSM. Attribution visible avec lien. [Politique de tuiles](https://operations.osmfoundation.org/policies/tiles/) : User-Agent SonFireWeather, URL officielle HTTPS, cache selon en-têtes HTTP ou sept jours par défaut, requêtes conditionnelles à expiration, pas de préchargement ni d’offre de carte hors ligne. Seules les tuiles visibles de la carte sont demandées. L’audit juridique exhaustif de redistribution reste hors validation technique de cette session.

La version 0.4.0 réutilise les mêmes dépendances et services. Le fond cartographique peut être assombri à l’affichage avec une matrice de couleur ; ses données et les tuiles stockées ne sont pas modifiées. Les fixtures bitmap de test sont des dessins originaux sans données de carte tierce.

## Icônes Its Hover — 0.4.1

Copyright 2026 itshover. Apache-2.0. Tracés modifiés pour un rendu natif Compose. Révision 98237f797ee2bae270ca61d95527b14e201f69e8. Licence intégrale et provenance embarquées dans assets/third_party/itshover ; voir docs/itshover.md. Les mentions antérieures d’icônes originales décrivent les anciennes versions. Les ressources Flaticon déjà distribuées conservent leurs crédits.
