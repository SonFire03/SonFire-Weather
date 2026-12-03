# SonFire Weather

Application météo Android : prévisions par ville, courbes interactives et radar des précipitations observées.

**Version 0.4.1 · Android 10+ · Kotlin / Jetpack Compose · Licence MIT**

## De la prévision au radar

1. Choisir une ville, par exemple Paris. Dans **Aujourd’hui**, toucher une heure de la courbe sur 24 heures pour comparer température, pluie prévue et risque de précipitations.
2. Ouvrir **Radar** et animer l’historique. Vérifier l’heure de l’image chargée : l’app affiche **Image ancienne** si les données sont périmées.

<p>
  <img src="docs/captures/previsions-24h.png" alt="Courbe des prévisions horaires, avec température et onglets de précipitations." width="255">
  <img src="docs/captures/radar-paris.png" alt="Radar de Paris avec avertissement Image ancienne et crédits visibles." width="255">
</p>

- **7 jours** : températures, conditions et risque de précipitations.
- **Villes** : jusqu’à dix villes et consultation des dernières prévisions conservées en cas de panne réseau.
- **Widgets** : ville fixe ou suivi de la ville active, présentation compacte et opacité configurable.

## Construire

JDK 17 et Android SDK 35. Les commandes ci-dessous construisent une APK de débogage, pas une release signée.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

**Vérifié en local :** 36 tests unitaires Android réussis, aucune erreur lint et APK debug compilée. Les accès réseau en direct et le widget sur appareil ne sont pas validés par ce test.

## Données, confidentialité et crédits

- [Open-Meteo](https://open-meteo.com/en/terms) fournit les prévisions et le géocodage. Son API gratuite est réservée aux usages non commerciaux et soumise à ses conditions.
- [RainViewer](https://www.rainviewer.com/api.html) fournit l’historique radar ; la carte utilise des tuiles [OpenStreetMap](https://operations.osmfoundation.org/policies/tiles/). La météo radar présentée est observée, non prédite. Avant de distribuer une APK avec le radar actif, vérifier les conditions applicables de RainViewer.
- L’application ne demande pas le GPS. Les villes et le cache restent sur le téléphone. Les requêtes HTTPS transmettent aux fournisseurs les informations nécessaires (ville, coordonnées choisies ou zone de carte, ainsi que l’adresse IP réseau).

[Guide et historique technique](docs/guide.md) · [Architecture](docs/architecture.md) · [Tests](docs/testing.md) · [Composants tiers](THIRD_PARTY_NOTICES.md) · [Licence](LICENSE)
