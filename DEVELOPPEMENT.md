# Horaire des Marées — documentation technique

Pour installer l'application, voir le [guide d'installation](INSTALLATION.md).

L'application est écrite en Kotlin avec Jetpack Compose. **Mises à jour** : à chaque fusion dans `main`, la CI publie une **nouvelle release** `v1.N` (N = numéro de build) contenant `horaire-des-marees.apk` et `version.txt`, avec pour notes la première section de [CHANGELOG.md](CHANGELOG.md) (pas de nouvelle section = pas de nouvelle release) ; elle est marquée « latest » et l'application lit `/releases/latest/download/` ; `update/AppUpdater` compare avec `BuildConfig.VERSION_CODE`, télécharge et installe via `PackageInstaller` (confirmation Android). L'APK est signé avec la clé du secret `SIGNING_KEYSTORE` : sans lui, les versions successives ne peuvent pas s'installer l'une sur l'autre. Internet ne sert qu'à cela.

**Un seul APK** contient l'interface montre (Compose for Wear OS, Material 3 Wear) et l'interface téléphone (Material 3) ; la bonne est choisie au lancement (`MainActivity`, `PackageManager.FEATURE_WATCH`).

## Sources de données

| Donnée | Source | Licence |
|---|---|---|
| Constantes harmoniques (40 ondes par port) | **TICON-3**, Hart-Davis, Dettmering & Seitz (2022), PANGAEA, [doi:10.1594/PANGAEA.951610](https://doi.org/10.1594/PANGAEA.951610) — analyse des enregistrements de marégraphes (GESLA-3) | CC BY 4.0 |
| Niveau moyen au-dessus du zéro hydrographique | **SHOM**, *Références altimétriques maritimes* (RAM), [data.gouv.fr](https://www.data.gouv.fr/) | Licence Ouverte 2.0 |
| Lune | Formules basse précision de Meeus | — |
| Soleil | Algorithme du NOAA | — |

Le calcul (`core/harmonic/`) est la méthode standard des annuaires : somme des ondes avec arguments astronomiques de Schureman et corrections nodales (f, u), puis recherche des PM/BM à la minute. Les constantes sont générées par `tools/generate_harmonics.py` et embarquées dans l'APK (quelques kilo-octets).

**Coefficients** : définis à partir de la marée à Brest. L'app calcule le demi-marnage semi-diurne prédit à Brest divisé par l'unité de hauteur (3,05 m), borné 20–120 ; chaque PM d'un port reçoit le coefficient de la PM de Brest la plus proche.

### Précision mesurée

Comparaison automatique (test `HarmonicValidationTest`) avec l'annuaire officiel de Brest du 7 au 13 décembre 2026, 27 pleines et basses mers :

| | Écart maximal |
|---|---|
| Heures des PM/BM | **6 min** |
| Hauteurs des PM/BM | **7 cm** |
| Coefficients | **±1 point** |

Les autres ports utilisent les constantes de leur propre marégraphe (même méthode) ; la précision attendue est du même ordre, un peu moindre dans les estuaires.

**Stations** : le nom du marégraphe utilisé est affiché dans *Paramètres → Station*.
- **Nantes** : la marée y dépend fortement du débit de la Loire ; aucune prédiction fiable possible. L'app ne fournit **aucune** donnée pour Nantes et propose Saint-Nazaire.
- **Biarritz** : pas de marégraphe ; la recherche « Biarritz » renvoie Boucau-Bayonne (≈ 6 km).

## Compiler

Prérequis : Android Studio (Ladybug ou plus récent) avec le SDK Android 36, ou JDK 17 + SDK en ligne de commande.

```bash
git clone https://github.com/crapougnoute/horaire-des-marees.git
cd horaire-des-marees
./gradlew :app:assembleDebug        # APK : app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease      # APK optimisé (R8), signé avec la clé debug par défaut
```

**Cœur Rust** (facultatif en local) : avec [Rust](https://rustup.rs) et le NDK Android, `cargo install cargo-ndk`, puis dans `rust/` :
`cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -P 30 -o target/jniLibs build --release`. Sans cette étape, l'APK utilise
le calcul Kotlin équivalent (mêmes résultats, plus lent). La CI compile toujours le cœur Rust et vérifie sa présence dans l'APK.

Dans Android Studio : *File → Open* sur le dossier, attendre la synchro Gradle, choisir la configuration `app` et un émulateur **Wear OS (rond)** ou un téléphone, puis *Run*.

**Signature release** (pour diffuser) : créez `keystore.properties` à la racine (non versionné) :
```properties
storeFile=release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

**APK sans rien compiler** : [dernière release](https://github.com/crapougnoute/horaire-des-marees/releases/latest). Installez de préférence l'APK **release** : il est optimisé par R8 et nettement plus fluide que l'APK debug.

## Architecture

```
rust/   Cœur de calcul en Rust (libmarees.so, appelé par JNI) : prédiction harmonique, soleil, lune, ciel nocturne
  src/predictor.rs  marées (Schureman, corrections nodales), balayage par rotation de phase
  src/astro.rs      soleil, lune, heures photo, nuit noire (Meeus, NOAA)
  src/lib.rs        fonctions JNI ; tests/brest.rs : validation contre l'annuaire de Brest
core/   Kotlin pur (JVM), sans Android : testé sur la CI et en local
  rust/         RustCore (pont JNI ; calcul Kotlin équivalent si la bibliothèque est absente)
  model/        Port, TideEvent, TideHeight, TideDataSet, DataSource
  catalog/      PortCatalog (ports, alias, recherche sans accents, port le plus proche)
  provider/     TideDataProvider + exceptions typées
  harmonic/     HarmonicPredictor (Schureman, corrections nodales), HarmonicData (généré), coefficients
  repository/   TideRepository (cache d'abord, recalcul si nécessaire), TideCache
  tide/         TideCalculator (hauteur, tendance, prochaines PM/BM, jours civils)
  astro/        MoonCalculator, SunCalculator, SkyCalculator (lumière, crépuscules, lune)
  alerts/       AlertPlanner (alertes sans doublon)
  format/       TideFormat (virgule décimale, 24 h, dates françaises)
app/    Application Wear OS (MVVM)
  data/local/   Room : TideDatabase, TideDao, entités, RoomTideCache
  data/prefs/   DataStore : SettingsRepository
  di/           AppContainer (injection manuelle, démarrage rapide)
  sync/         TideSyncWorker + SyncScheduler (recalcul quotidien, batterie non faible)
  notifications/ canaux, AlarmManager, réception, redémarrage
  complication/ 7 services de complications (timeline) : marée, coefficient, lune, soleil, photo
  widget/       9 widgets téléphone (RemoteViews) : TideWidgets (rendu commun, WidgetData calculé une fois), WidgetArt (dessins)
  location/     NearestPortLocator (LocationManager, sans Play Services)
  ui/           MainActivity (montre ou téléphone, mode ambiant), navigation, thème, composants, écrans, ViewModels
  ui/phone/     Interface téléphone (Material 3 mobile) réutilisant ViewModels et composants
```

Flux : `Écran ← ViewModel (StateFlow) ← AppContainer.loadTides() ← TideRepository ← TideCache (Room) / TideDataProvider`.

**Heures et fuseaux** : tout est stocké en instants UTC (`epochSeconds`). L'affichage se fait dans le fuseau du port (`Europe/Paris`), ce qui gère automatiquement les jours de 23 h et 25 h des changements d'heure. Les données sont demandées à partir de minuit (heure locale) de la veille.

**Dépendances principales** : Kotlin 2.2, AGP 8.13, Wear Compose Material 3 1.5, Room 2.7 (KSP), DataStore 1.1, WorkManager 2.10, Watch Face Complications 1.2. Aucune bibliothèque réseau. Versions dans `gradle/libs.versions.toml`.

## Design

- **Palette** : bleu nuit `#071827`, bleu océan `#0B2940`, turquoise `#19C7D5`, cyan `#43E4E8`, blanc cassé `#F4F8FA`, gris bleuté `#8FA8B8`, orange doux `#FFB45C` (aiguille de l'horloge, alertes). Thème clair facultatif.
- **Écran rond** : horloge des marées sur le pourtour (PM en haut, BM en bas) ; contenu centré avec marges généreuses ; listes `ScalingLazyColumn` qui suivent la courbure.
- **Typographie** : grande valeur en chiffres tabulaires (40 sp), libellés en capitales espacées, aucun texte sous 10 sp.
- **Animations** : courtes et ponctuelles (houle à l'ouverture, flèche de tendance, aiguille, tracé de la courbe) puis arrêt complet : aucune animation en boucle, l'écran ne se redessine qu'une fois par minute. Toutes coupées en ambiant et en économie d'énergie.
- **Accessibilité** : descriptions vocales sur les cartes, la pastille de synchro et les complications ; cibles tactiles ≥ 36 dp ; couronne rotative sur toutes les listes et sur la courbe.

## Tests

```bash
./gradlew -PcoreOnly :core:test   # sans SDK Android
./gradlew test                    # tout
(cd rust && cargo test --release)  # cœur Rust
```
Si `rust/target/release/libmarees.so` existe (`cargo build --release` dans `rust/`), les tests de `:core` passent par Rust,
et `RustEquivalenceTest` vérifie que Rust et Kotlin donnent les mêmes résultats (marées de 312 stations sur 30 jours,
soleil, lune, heures photo et nuit noire sur une année, de Brest à Tromsø et Sydney).
Couverts : validation contre l'annuaire officiel de Brest (heures, hauteurs, coefficients), interpolation et règle du cosinus, tendance, prochaines PM/BM, absence d'extrapolation, jours civils été/hiver et jour du passage à l'heure d'été (23 h), coefficients, phases lunaires et lever/coucher du soleil comparés à des éphémérides, recherche de ports (accents, alias), Nantes sans données inventées, cache (réutilisation, recalcul quand il expire), planification des alertes. Les tests de l'app génèrent aussi les captures d'écran (`app/screenshots/`, copiées dans `docs/screenshots/` pour le README).

## Limites connues

- Prédictions calculées ≠ annuaires officiels SHOM (écarts mesurés ci-dessus) ; pas d'effet de la météo (surcote, vent, pression).
- Monde entier : environ 2 200 marégraphes TICON-3 dans `core/src/main/resources/tides/world.tsv.gz`, générés par `tools/generate_world.py` (données brutes dans `raw/`). Nom = lieu GeoNames le plus proche (CC BY 4.0), fuseau horaire = celui de ce lieu. En France, les sites de la RAM du Shom gardent leur nom officiel et le zéro hydrographique ; ailleurs, les hauteurs sont au-dessus de la plus basse mer astronomique estimée (minimum prédit sur un an). Coefficient seulement sur la façade Atlantique / Manche / mer du Nord française. Aucune station n'est inventée : un lieu sans marégraphe n'apparaît pas.
- Recherche texte via le clavier/la dictée de la montre (pas de champ de saisie inline sur Wear OS).

**Attribution** : constantes harmoniques TICON-3 © Hart-Davis, Dettmering & Seitz, CC BY 4.0 ; niveaux moyens © SHOM, Licence Ouverte 2.0.
