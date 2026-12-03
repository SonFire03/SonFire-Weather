<h1 align="center">SonFire Weather</h1>

<p align="center">
  <img src="docs/assets/weather-banner.svg" alt="Bannière SonFire Weather : courbe météo et radar sur fond nocturne." width="960">
</p>

<p align="center">
  <strong>Consultez les prévisions heure par heure, puis passez au radar pour voir où il a plu.</strong>
  <br>
  Android 10+ · Kotlin / Jetpack Compose · <a href="LICENSE">Licence MIT</a>
</p>

<p align="center">
  <a href="https://github.com/SonFire03/SonFire-Weather/releases/tag/v0.4.0-telephone"><strong>APK 0.4.0 du téléphone</strong></a>
  · <a href="https://github.com/SonFire03/SonFire-Weather/releases/tag/v0.4.1-debug">APK de test 0.4.1</a>
  · <a href="docs/guide.md">Guide technique</a>
</p>

## Aperçu

<p align="center">
  <img src="docs/captures/previsions-24h.png" alt="Courbe sur 24 heures avec température, pluie et risque de précipitations." width="250">
  <img src="docs/captures/radar-paris.png" alt="Historique radar à Paris avec avertissement lorsque l’image n’est plus à jour." width="250">
</p>

| Vue | À quoi elle sert |
| :--- | :--- |
| **Aujourd’hui** | Touchez une heure sur la courbe pour voir la température, la pluie prévue ou le risque de précipitations. |
| **7 jours** | Comparez les conditions et les températures des prochains jours. |
| **Radar** | Animez les précipitations observées et vérifiez l’heure de la dernière image. Ce n’est pas une prévision de pluie. |
| **Villes et widgets** | Gardez jusqu’à dix villes et affichez la météo voulue sur l’écran d’accueil. Les dernières prévisions sont mises en cache. |

## Quelle APK choisir ?

- **[0.4.0 du téléphone](https://github.com/SonFire03/SonFire-Weather/releases/tag/v0.4.0-telephone)** : copie exacte de l’APK installée sur l’appareil de test, avec son empreinte SHA-256. Téléchargez l’APK jointe, pas l’archive de code générée par GitHub.
- **[0.4.1 de test](https://github.com/SonFire03/SonFire-Weather/releases/tag/v0.4.1-debug)** : APK de débogage compilée depuis le code du dépôt. Les 36 tests unitaires Android passent, sans erreur lint. Cette APK n’a pas encore été testée sur téléphone.

<details>
<summary><strong>Compiler et tester</strong></summary>

JDK 17 et Android SDK 35. La commande produit une APK de débogage.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

[Architecture](docs/architecture.md) · [Tests](docs/testing.md) · [Guide technique et historique](docs/guide.md)

</details>

## Données et confidentialité

L’application ne demande pas l’accès au GPS. La liste des villes et le cache restent sur le téléphone. Les requêtes HTTPS transmettent aux fournisseurs les données nécessaires (ville, coordonnées choisies ou zone de carte) et l’adresse IP réseau.

[Open-Meteo](https://open-meteo.com/en/terms) fournit les prévisions et le géocodage. [RainViewer](https://www.rainviewer.com/api.html) fournit l’historique radar, sur un fond [OpenStreetMap](https://operations.osmfoundation.org/policies/tiles/). Les conditions de ces services sont distinctes de la [licence MIT](LICENSE) du code. Avant toute distribution publique, vérifier les conditions applicables, notamment celles du radar. [Composants tiers](THIRD_PARTY_NOTICES.md).
