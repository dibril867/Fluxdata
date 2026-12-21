# FluxData — Suivi de consommation de données (100 % hors ligne)

Application Android complète en **Kotlin**, **Jetpack Compose**, **Material 3** et **MVVM**, sans aucune permission `INTERNET`.

## Stack technique
- **Langage & UI** : Kotlin 2.0, Jetpack Compose, Material 3 (thème clair/sombre)
- **Architecture** : MVVM (`MainViewModel` + `StateFlow` + `UsageRepository`)
- **Stockage local** : Room (relevés incrémentaux, cache d'apps, journal des alertes) + DataStore Preferences
- **Collecte en arrière-plan** : WorkManager (toutes les 15 minutes) + `BootReceiver` (démarrage auto & gestion du redémarrage)
- **Mesure réseau** : `NetworkStatsManager` (par UID, Wi-Fi/Mobile, Upload/Download, premier/arrière-plan, double SIM) + `TrafficStats` (notification discrète de vitesse en temps réel)
- **Graphiques** : MPAndroidChart (courbes, barres empilées, camembert/donut) + Canvas Compose (carte de chaleur heure × jour)
- **Compatibilité** : Android 8.0 (API 26) minimum, cible API 35

## Générer le fichier `.apk`

### Option 1 — Android Studio (recommandé)
1. Décompressez l'archive et ouvrez le dossier `FluxData` dans **Android Studio** (Ladybug ou plus récent).
2. Laissez Gradle synchroniser les dépendances (JDK 17 requis).
3. Menu **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. L'APK est généré dans : `app/build/outputs/apk/debug/app-debug.apk`.

### Option 2 — GitHub Actions (sans installer Android Studio)
1. Poussez ce dossier dans un dépôt GitHub.
2. Le workflow `.github/workflows/build-apk.yml` compile automatiquement l'APK.
3. Téléchargez `FluxData-debug-apk` depuis l'onglet **Actions**.

## Confidentialité
`AndroidManifest.xml` ne déclare **aucune permission `INTERNET`**. Toutes les données restent dans le téléphone (export CSV local via `FileProvider`).
