# Marées

*(anciennement Tidal Watch)*

Application de prévision des marées pour montres **Wear OS** (Kotlin, Jetpack Compose for Wear OS, Material 3).
**100 % autonome : aucune clé API, aucun compte, aucun accès Internet.** Les marées sont calculées sur la montre à partir de constantes harmoniques publiées sous licence libre.

> ⚠️ Ce ne sont pas les annuaires officiels du SHOM (voir [précision](#précision-mesurée)). Ne les utilisez pas seules pour la navigation.

**📲 Installer sur sa montre (débutant) : [guide pas à pas](INSTALLATION.md).**

**Télécharger l'APK** : [dernière version](https://github.com/crapougnoute/tidal-watch/releases/tag/latest) (APK release optimisé, construit automatiquement à chaque modification).

| | | |
|---|---|---|
| ![Tableau de bord](https://raw.githubusercontent.com/crapougnoute/tidal-watch/screenshots/1_tableau_de_bord.png) | ![Courbe](https://raw.githubusercontent.com/crapougnoute/tidal-watch/screenshots/2_courbe.png) | ![Prochaines marées](https://raw.githubusercontent.com/crapougnoute/tidal-watch/screenshots/3_prochaines_marees.png) |
| ![Lune et soleil](https://raw.githubusercontent.com/crapougnoute/tidal-watch/screenshots/4_lune_soleil.png) | ![Ports](https://raw.githubusercontent.com/crapougnoute/tidal-watch/screenshots/5_ports.png) | ![Paramètres](https://raw.githubusercontent.com/crapougnoute/tidal-watch/screenshots/6_parametres.png) |
| ![Thème clair](https://raw.githubusercontent.com/crapougnoute/tidal-watch/screenshots/1b_tableau_de_bord_clair.png) | ![Mode ambiant](https://raw.githubusercontent.com/crapougnoute/tidal-watch/screenshots/1c_mode_ambiant.png) | |

*Captures générées par la CI (Robolectric + Roborazzi, montre ronde 454 px) avec les vraies prédictions de Brest.*

## Sommaire
1. [Fonctionnalités](#fonctionnalités)
2. [Sources de données et précision](#sources-de-données)
3. [Compiler l'APK](#compiler)
4. [Installer sur la montre](#installer-sur-une-montre-wear-os)
5. [Architecture](#architecture)
6. [Design](#design)
7. [Tests](#tests)
8. [Limites connues](#limites-connues)

## Fonctionnalités

| Écran | Contenu |
|---|---|
| **Tableau de bord** | Port, hauteur actuelle (ex. `4,82 m`), tendance, prochaine PM/BM + compte à rebours, coefficient, phase lunaire, et **horloge des marées** sur le bord de l'écran rond. Couronne / glissement vers le haut : courbe du jour et menu. |
| **Courbe des marées** | 24 h (heure locale du port), PM/BM annotées, position actuelle, coefficient du jour, jours précédents/suivants (flèches ou couronne). |
| **Prochaines marées** | Chronologie groupée par jour : heure, type, hauteur, coefficient. |
| **Ports** | Recherche par ville, port ou zone (clavier/voix de la montre), port le plus proche (GPS facultatif), favoris, mémorisation du port. |
| **Lune et soleil** | Illustration exacte de la phase, éclairement, âge, prochaines pleine/nouvelle lune et quartiers, lever/coucher du soleil au port. |
| **Paramètres** | Port principal, thème sombre/clair, coefficients, alertes, source et station utilisées, version. |

**Horloge des marées** : comme une horloge de marée de bateau. Pleine mer (PM) en haut, basse mer (BM) en bas ; l'aiguille orange descend par la droite pendant le jusant et remonte par la gauche pendant le flot. Sa position est calculée à partir des **vraies heures** de la PM et de la BM qui encadrent l'instant présent (pas un cycle fixe de 12 h 25), donc l'aiguille est exactement en haut à l'heure de la pleine mer.

**Complications** (cadran) : hauteur + tendance (`4,82↑`, jauge circulaire, texte long), prochaine PM (`PM 16:42`), prochaine BM, coefficient du jour (`Coef. 92`, jauge 20–120). Elles publient une *timeline* de valeurs futures : le cadran reste juste sans réveiller l'application.

**Alertes** (facultatives) : 30 min ou 1 h avant la pleine mer ou la basse mer, coefficient ≥ seuil (une alerte par jour, à 8 h). Reprogrammées chaque jour et au redémarrage.

**Hors ligne par nature** : 15 jours de prédictions recalculés chaque jour en arrière-plan (WorkManager, batterie non faible) et gardés en cache Room ; si le cache manque, le calcul est refait instantanément.

**Mode ambiant** : fond noir, aucune animation, aucun aplat lumineux. Animations également coupées en mode économie d'énergie.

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
git clone https://github.com/crapougnoute/tidal-watch.git
cd tidal-watch
./gradlew :app:assembleDebug        # APK : app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease      # APK optimisé (R8), signé avec la clé debug par défaut
```

Dans Android Studio : *File → Open* sur le dossier, attendre la synchro Gradle, choisir la configuration `app` et un émulateur **Wear OS (rond)**, puis *Run*.

**Signature release** (pour diffuser) : créez `keystore.properties` à la racine (non versionné) :
```properties
storeFile=release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

**APK sans rien compiler** : [release « latest »](https://github.com/crapougnoute/tidal-watch/releases/tag/latest). Installez de préférence l'APK **release** : il est optimisé par R8 et nettement plus fluide que l'APK debug.

## Installer sur une montre Wear OS

1. Sur la montre : *Paramètres → Système → À propos → Informations logicielles*, touchez 7 fois **Numéro de build** pour activer les options développeur.
2. *Paramètres → Options pour les développeurs* : activez **Débogage ADB** et **Déboguer via Wi-Fi** (montre et ordinateur sur le même Wi-Fi).
3. Wear OS 3+ : *Débogage sans fil → Associer un nouvel appareil* puis sur l'ordinateur :
   ```bash
   adb pair IP:PORT_APPAIRAGE   # code affiché sur la montre
   adb connect IP:PORT
   adb install -r tidal-watch.apk
   ```
4. Lancez **Marées** depuis la liste des applications. Pour les complications : appui long sur le cadran → *Personnaliser* → choisissez un emplacement → *Marées*.

Alertes exactes à la minute : *Paramètres de la montre → Applications → Marées → Alarmes et rappels* (sinon l'alerte peut arriver quelques minutes plus tard en veille profonde).

## Architecture

```
core/   Kotlin pur (JVM), sans Android : testé sur la CI et en local
  model/        Port, TideEvent, TideHeight, TideDataSet, DataSource
  catalog/      PortCatalog (ports, alias, recherche sans accents, port le plus proche)
  provider/     TideDataProvider + exceptions typées
  harmonic/     HarmonicPredictor (Schureman, corrections nodales), HarmonicData (généré), coefficients
  repository/   TideRepository (cache d'abord, recalcul si nécessaire), TideCache
  tide/         TideCalculator (hauteur, tendance, prochaines PM/BM, jours civils)
  astro/        MoonCalculator, SunCalculator
  alerts/       AlertPlanner (alertes sans doublon)
  format/       TideFormat (virgule décimale, 24 h, dates françaises)
app/    Application Wear OS (MVVM)
  data/local/   Room : TideDatabase, TideDao, entités, RoomTideCache
  data/prefs/   DataStore : SettingsRepository
  di/           AppContainer (injection manuelle, démarrage rapide)
  sync/         TideSyncWorker + SyncScheduler (recalcul quotidien, batterie non faible)
  notifications/ canaux, AlarmManager, réception, redémarrage
  complication/ 4 services de complications (timeline)
  location/     NearestPortLocator (LocationManager, sans Play Services)
  ui/           MainActivity (mode ambiant), navigation, thème, composants, écrans, ViewModels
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
```
Couverts : validation contre l'annuaire officiel de Brest (heures, hauteurs, coefficients), interpolation et règle du cosinus, tendance, prochaines PM/BM, absence d'extrapolation, jours civils été/hiver et jour du passage à l'heure d'été (23 h), coefficients, phases lunaires et lever/coucher du soleil comparés à des éphémérides, recherche de ports (accents, alias), Nantes sans données inventées, cache (réutilisation, recalcul quand il expire), planification des alertes. Les tests de l'app génèrent aussi les captures d'écran (`app/screenshots/`).

## Limites connues

- Prédictions calculées ≠ annuaires officiels SHOM (écarts mesurés ci-dessus) ; pas d'effet de la météo (surcote, vent, pression).
- Liste de ports limitée aux marégraphes disposant de constantes ; étendre `PortCatalog` et relancer `tools/generate_harmonics.py` pour en ajouter.
- Recherche texte via le clavier/la dictée de la montre (pas de champ de saisie inline sur Wear OS).

**Attribution** : constantes harmoniques TICON-3 © Hart-Davis, Dettmering & Seitz, CC BY 4.0 ; niveaux moyens © SHOM, Licence Ouverte 2.0.
