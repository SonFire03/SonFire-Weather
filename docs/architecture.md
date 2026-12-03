# Architecture

`WeatherModel` expose un StateFlow unidirectionnel : ville active, prévisions, chargement, erreurs, recherches, favoris et réglages. Une sélection annule la coroutine de la ville précédente ; les résultats annulés ne sont pas publiés. Une requête HTTP bloquée reste bornée par ses timeouts de dix secondes de connexion et de lecture. La navigation et les animations sont locales à Compose.

`WeatherRepository` effectue des requêtes HTTPS vers deux hôtes fixes : api.open-meteo.com/v1/forecast et geocoding-api.open-meteo.com/v1/search. Les paramètres sont construits avec Uri.Builder. Pas de clé ni de requête shell. Les redirections automatiques sont désactivées ; la réponse est limitée à 2 Mo. Les erreurs 429, HTTP, réseau et JSON sont distinguées pour l’utilisateur. Le client utilise le réseau système, dont un éventuel VPN, sans promettre de l’administrer.

Le cache et les villes sont conservés dans des préférences privées. Aucune base distante ni migration des autres applications. Le cache n’est remplacé qu’après analyse d’une réponse valide. L’échec d’une requête conserve les données précédentes. Les données manquantes restent nulles.

Les réponses utilisent timeformat=unixtime et le fuseau IANA retourné : les heures ne sont pas interprétées dans le fuseau du téléphone. Les dates quotidiennes sont calculées à partir de leurs instants et du fuseau choisi. Les heures à venir sont filtrées sur le temps actuel. Le jour et la nuit utilisent les limites lever/coucher du jour local ; à défaut, le drapeau is_day retourné est utilisé.

`AnimatedSky` dessine les phénomènes dans un Canvas, sans dépendance d’animation ni image distante. Les éclairs sont un petit tracé ponctuel, sans flash plein écran, au plus un par boucle de douze secondes. Le ciel peut être figé et le cycle s’arrête avec l’activité. L’écran de prévisions demeure lisible indépendamment de l’animation.

L’injection optionnelle du transport et du repository permet des tests déterministes sans toucher aux préférences personnelles. Les tests peuvent remplacer le contenu de l’activité par une instance du modèle utilisant uniquement un stockage de fixture isolé.

Sources officielles consultées le 8 novembre 2026 :
- https://open-meteo.com/en/docs
- https://open-meteo.com/en/docs/geocoding-api
- https://open-meteo.com/en/terms

Les endpoints gratuits sans clé ont été retenus pour l’usage personnel demandé ; attribution visible et restrictions de redistribution documentées. Aucun géolocalisateur, outil analytique ou backend SonFire n’est intégré.

## Extension 0.2.0

Les mesures horaires optionnelles ont été ajoutées sans modifier le format de stockage existant : les anciens JSON restent lisibles. Le résumé est une fonction pure sur les heures restantes du jour local et n’utilise pas d’IA distante. Il sépare absence de donnée et faible probabilité. Le choix des villes conserve leur ordre et boucle aux extrémités. Les aperçus des villes chargent d’abord les caches, puis rafraîchissent séquentiellement les données de plus de quinze minutes.

Les suppressions de cache et les écritures sont synchronisées par un verrou et un epoch en mémoire. Une suppression invalide l’écriture des requêtes commencées avant elle, afin qu’une réponse tardive ne recrée pas le cache retiré. Cet epoch global peut aussi différer la sauvegarde d’une autre requête simultanée ; sa prévision reste utilisable à l’écran et sera remise en cache lors d’un prochain rafraîchissement.

Le widget utilise RemoteViews et AppWidgetProvider, sans bibliothèque ajoutée. Deux identifiants JobScheduler distincts servent à la tâche périodique persistante de trente minutes et à la demande d’actualisation. Un réseau est requis ; le service est protégé par BIND_JOB_SERVICE, le receiver n’est pas exporté. RECEIVE_BOOT_COMPLETED permet la persistance du job et ACCESS_NETWORK_STATE permet sa contrainte réseau. Le dernier widget retiré annule les deux jobs. Les préférences restent la source de vérité pour la ville et les unités. Les mises à jour de l’application publient le cache aux widgets existants.

Le widget n’affiche pas d’heure garantie de prochaine exécution : Android peut différer un job. Aucun réveil exact ni service au premier plan n’est utilisé. La tâche réseau n’est programmée que si un widget existe. Le fournisseur météo, les limites et la source d’attribution restent inchangés.

Références Android vérifiées : https://developer.android.com/develop/ui/views/appwidgets/advanced et https://developer.android.com/reference/android/app/job/JobInfo.Builder . Le rendu a été vérifié avec RemoteViews dans un conteneur de test ; la présence réelle sur le lanceur et le cycle périodique complet nécessitent un essai distinct.

## Extension 0.3.0

`Explore.kt` contient le filtrage des heures par date locale, les métriques des graphiques, la projection Web Mercator, la validation des chemins radar et les options de widget. Le filtrage par instants garde correctement les journées de 23/25 heures. Le graphique ne relie pas les valeurs nulles et propose tap, glissement et sélection accessible par Slider. Les curseurs discrets arrondissent à l’index le plus proche, afin qu’une approximation flottante ne choisisse pas l’heure précédente.

`WeatherTheme` est une préférence additive ; les données météo et les villes ne changent pas. La carte de résumé supprimée reste absente. Les nouveaux écrans réutilisent les données déjà chargées, sans requête supplémentaire pour une journée ou un thème.

`WidgetSettings` stocke les options par appWidgetId : clé de ville facultative, opacité, mode compact. Sans option, les anciens widgets continuent de suivre la ville sélectionnée. Une clé fixe supprimée n’est pas remplacée. La tâche réseau déduplique les villes résolues des widgets, puis tente chaque prévision indépendamment : un échec ne marque pas les autres villes en échec. Les PendingIntents ont des identifiants propres au widget, sont explicites et immuables. Le clic sur la météo ouvre la ville concernée ; le bouton de configuration est distinct.

L’activité WidgetConfiguration vérifie que l’appWidgetId appartient bien au fournisseur SonFire avant d’écrire. Son résultat est annulé par défaut ; il devient OK après enregistrement. La configuration initiale est facultative sur les versions Android qui le permettent, et le bouton du widget permet une reconfiguration. Les préférences de widget sont supprimées uniquement pour les identifiants retirés. La taille physique est gérée par le lanceur ; la présentation passe automatiquement en compact sous 180 dp de hauteur.

`RadarRepository` télécharge un index RainViewer et les tuiles visibles pour une carte fixe de deux tuiles de côté autour de la ville (zoom 5 à 7). Les x sont normalisés à la ligne de changement de date et les y sont bornés à Web Mercator. La métadonnée host doit être exactement le CDN RainViewer autorisé, et les chemins n’acceptent que le préfixe radar et un segment alphanumérique sûr. Les chemins réels vérifiés sont hexadécimaux, contrairement à l’ancien exemple numérique de la documentation.

Requêtes HTTPS, redirections désactivées, User-Agent SonFireWeather, trois transferts simultanés maximum, timeout de connexion/lecture huit secondes, réponse de 1 Mo maximum et PNG borné à 512 pixels. Les caches disque ont des clés internes issues des coordonnées de tuiles et du chemin radar validé, sans entrée arbitraire. L’index est relu au maximum toutes les cinq minutes tant que l’écran est actif. Il n’y a ni carte hors ligne ni préchargement de région.

Les tuiles OpenStreetMap suivent Cache-Control/Expires et utilisent ETag ou If-Modified-Since après expiration ; à défaut d’information de fraîcheur, sept jours sont appliqués. Les tuiles fraîches OSM ne sont pas retirées par le nettoyage normal. Les anciens radars sont nettoyés après un jour et un ménage est déclenché au-delà de 80 Mo sans évincer les cartes OSM encore fraîches ; ce seuil est donc souple, pas une limite garantie.

Le rendu radar associe séparément la date de l’image réellement affichée et la position demandée au curseur. L’ancienne image reste datée correctement pendant le chargement de la suivante ; le changement de zoom vide le rendu précédent. Le masque de couverture et les erreurs de tuiles restent visibles pour éviter de présenter une absence de données comme une absence de pluie.

Sources complémentaires vérifiées :
- https://www.rainviewer.com/api.html
- https://www.rainviewer.com/api/weather-maps-api.html
- https://operations.osmfoundation.org/policies/tiles/
- https://developer.android.com/develop/ui/views/appwidgets/configuration

Aucun SDK cartographique, JavaScript distant ou nouvelle bibliothèque n’est distribué.

## Radar 0.4.0

Le radar sort de la LazyColumn de l’accueil et occupe la surface disponible dans le Scaffold. Les contrôles restent superposés à la carte. Le plein écran retire seulement la navigation interne ; les attributions restent visibles. Le panneau de contrôle est plus compact en paysage et peut défiler si nécessaire.

`RadarGeometry` assure la projection inverse, le déplacement, le placement du repère, les limites du monde et les niveaux de zoom. Les tuiles restent carrées quelle que soit la forme du viewport. La largeur couvre deux tuiles et la hauteur est dérivée du rapport largeur/hauteur, sans étirer les images. La longitude boucle à la ligne de changement de date et la latitude est bornée à Web Mercator.

Les gestes affichent un déplacement/zoom transitoire local, puis chargent la nouvelle caméra au relâchement. Aucun téléchargement de région ni préchargement d’images futures n’est introduit. Le point représente toujours la ville d’origine, même lorsque la caméra est déplacée.

`RadarSource` est une interface légère pour injecter un jeu de bitmaps contrôlés dans les tests Android. La production utilise exclusivement RadarRepository. Un LruCache de bitmaps décodés (20 Mo, sans recyclage agressif d’images encore dessinées) évite de décoder en boucle le fond et la couverture ; leur fraîcheur HTTP reste vérifiée. Le décodage PNG et la lecture de métadonnées se font sur Dispatchers.IO.

Le chargement est associé à un jeton de requête : l’annulation d’une ancienne caméra ne doit pas retirer l’indication de chargement de la nouvelle. Le panneau conserve la date effective de l’image précédente pendant le chargement de la suivante et permet d’arrêter la lecture. Erreur d’index, de tuiles ou absence de couverture ne deviennent jamais une annonce d’absence de pluie. La relance explicite recharge l’index et l’image choisie.

Les réglages d’affichage sont dans les préférences privées radar-display. Les fixtures injectées n’y accèdent pas et ne modifient ni villes, ni sessions, ni widgets personnels. Aucun nouveau composant ou permission n’est ajouté.
