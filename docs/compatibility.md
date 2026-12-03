# Compatibilité SonFire Weather 0.4.0

| Fonction | Implémentée | Vérification de cette session |
|---|---|---|
| Android 10+ | Oui | Galaxy S23+ Android 17 uniquement |
| Recherche de villes / code postal | Oui | Unicode contrôlé, recherche réelle Lyon ; code postal non testé |
| Prévisions actuelles / 24 heures / 7 jours | Oui | Fixture, navigation Android et requête réelle Paris |
| Cache et message d’erreur | Oui | Relecture et erreur 429 contrôlée avec cache |
| Jour/nuit selon la ville | Oui | Tests JVM sur limites solaires et fuseau |
| Soleil, lune, nuages, pluie, neige, brouillard, orage | Oui | Canvas compilé ; pluie inspectée, changement vers orage testé |
| Réglage d’animation fixe / °F | Oui | Persistance contrôlée sur Android |
| Villes enregistrées et retrait | Oui | Relecture et navigation testées ; confirmation de retrait non parcourue |
| Lecture hors ligne après redémarrage | Prévue via cache | Relecture du cache testée, redémarrage complet non exécuté |
| Paysage, TalkBack, grandes polices | Structure native prévue | Non testé |
| Fiche horaire détaillée | Oui | Analyse des champs et ouverture par toucher sur S23+ |
| Carte de résumé de la journée | Retirée de l’accueil à la demande utilisateur | Le calcul interne n’est plus affiché |
| Aperçus météo des villes | Oui | Deux villes chargées et navigation vérifiée |
| Balayage entre les villes | Oui | Geste réel injecté sur le S23+ |
| Couleurs aube/crépuscule, transitions et paysage | Oui | Compilation et tests de phase ; toutes les palettes non revues visuellement |
| Widget natif, cache et demande d’actualisation | Oui | Fournisseur enregistré, RemoteViews contrôlées et mesurées ; non placé sur le lanceur |
| Actualisation périodique du widget / après redémarrage | Oui, JobScheduler | Cycle réel non exécuté |
| GPS, radar, alertes officielles | Non | Sans objet |

Résultats 0.2.0 : 18 tests JVM et 25 contrôles Android réussis. Les résultats contrôlés sont distingués des deux requêtes réellement faites à Open-Meteo. Les autres applications SonFire ne sont pas des preuves de fonctionnement de Weather. La météo doit être actualisée en ligne ; un cache est toujours daté et n’est pas présenté comme une mesure en temps réel.

## Ajouts 0.3.0

| Fonction | État | Validation |
|---|---|---|
| Journées détaillées et heures locales | Implémenté | Ouverture sur S23+ ; journées DST de 23/25 h sur JVM |
| Graphiques température/pluie/probabilité/vent | Implémenté | Métrique changée et curseur accessible sur S23+ ; valeurs absentes sur JVM |
| Thèmes immersif, AMOLED, minimaliste | Implémenté | Persistance et sélection Android ; toutes les combinaisons de polices non revues |
| Ville et apparence par widget | Implémenté | Préférences indépendantes et retrait isolé testés ; configuration sur lanceur à tester |
| Redimensionnement natif / compact automatique | Implémenté | RemoteViews mesurées ; gestes de lanceur non exécutés |
| Radar passé RainViewer et carte OSM | Implémenté | Métadonnées et PNG réels obtenus sur S23+ |
| Lecture animée du radar à l’écran | Implémenté | Lecture/pause sur le S23+ et changement de l’horodatage affiché vérifiés |
| Panne de tuiles, couverture absente | Géré explicitement | Validation de métadonnées host/chemins ; panne réelle non provoquée |
| Prévision radar future / carte hors ligne complète | Non pris en charge | Historique seulement, cache des tuiles visibles |

Les résultats 0.2.0 plus haut restent historiques ; ils ne valident pas le nouveau cycle de configuration du widget.

Résultats finaux 0.3.0 : 28 tests JVM et 37 contrôles Android réussis. Les essais longs et le placement réel de plusieurs widgets restent non exécutés.

## Radar 0.4.0 — état actuel

| Fonction | Implémentation | Vérification |
|---|---|---|
| Écran cartographique dédié et panneaux flottants | Oui | Capture de fixture sur S23+ inspectée |
| Déplacement au doigt et recentrage | Oui | Geste injecté et nouvelle caméra vérifiée sur fixture |
| Pincement à deux doigts | Oui | Geste multipoint injecté et zoom modifié sur fixture |
| Géométrie de carte rectangulaire et ligne de changement de date | Oui | 8 nouveaux tests JVM |
| Contrôles précédente/suivante | Oui | Images demandées vérifiées sur fixture |
| Pause pendant chargement | Oui | Chargement bloqué contrôlé et pause vérifiée |
| Réessayer après échec | Oui | Échec contrôlé puis récupération |
| Plein écran | Oui | Bascule des commandes contrôlée sur fixture ; retour physique complet non parcouru |
| Fond sombre/standard et opacité | Oui | Panneau accessible testé ; toutes les valeurs non revues visuellement |
| 3 vitesses de lecture | Oui | Code compilé ; cadence mesurée non testée |
| Rendu paysage et grandes polices | Adaptation implémentée | Non exécuté sur appareil |
| Carte et radar réels | Oui | Requêtes réelles et lecture à l’écran dans le runner avec live=true |

L’amélioration du radar n’ajoute pas de météo future, de GPS ou de carte hors ligne complète. Le résumé retiré reste absent.
