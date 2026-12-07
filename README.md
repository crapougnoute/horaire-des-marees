# Tidal Watch

Application de prévision des marées pour montres **Wear OS** (Kotlin, Jetpack Compose for Wear OS, Material 3).
Autonome : elle fonctionne sans smartphone et reste utile hors ligne grâce au cache local.

> ⚠️ Les prédictions affichées ne sont pas les prédictions officielles du SHOM. Ne les utilisez pas seules pour la navigation.

## Sommaire
1. [Fonctionnalités](#fonctionnalités)
2. [Sources de données : ce qui est réel, ce qui ne l'est pas](#sources-de-données)
3. [Obtenir et configurer la clé API](#clé-api-worldtides)
4. [Compiler l'APK](#compiler)
5. [Installer sur la montre](#installer-sur-une-montre-wear-os)
6. [Architecture](#architecture)
7. [Design](#design)
8. [Tests](#tests)
9. [Limites connues](#limites-connues)

## Fonctionnalités

| Écran | Contenu |
|---|---|
| **Tableau de bord** | Port, indicateur de synchro, hauteur actuelle (ex. `4,82 m`), tendance animée, prochaine PM/BM + compte à rebours, coefficient, phase lunaire, anneau de marée sur le bord de l'écran rond. Couronne / glissement vers le haut : courbe du jour et menu. |
| **Courbe des marées** | 24 h (heure locale du port), PM/BM annotées, position actuelle, coefficient du jour, jours précédents/suivants (flèches ou couronne). |
| **Prochaines marées** | Chronologie groupée par jour : heure, type, hauteur, coefficient. |
| **Ports** | Recherche par ville, port ou zone (clavier/voix de la montre), port le plus proche (GPS facultatif), favoris, mémorisation du port. |
| **Lune et soleil** | Illustration exacte de la phase, éclairement, âge, prochaines pleine/nouvelle lune et quartiers, lever/coucher du soleil au port. |
| **Paramètres** | Port principal, thème sombre/clair, coefficients, alertes, fréquence de synchro, mode démo, source des données, version. |

**Complications** (cadran) : hauteur + tendance (`4,82↑`, jauge circulaire, texte long), prochaine PM (`PM 16:42`), prochaine BM, coefficient du jour (`Coef. 92`, jauge 20–120). Formats : texte court, texte long, jauge circulaire (RANGED_VALUE), icône + valeur.
Elles lisent uniquement le cache et publient une *timeline* de valeurs futures : le cadran reste juste sans réveiller l'application.

**Alertes** (facultatives) : 30 min ou 1 h avant la pleine mer, 30 min ou 1 h avant la basse mer, coefficient ≥ seuil (une alerte par jour, à 8 h). Reprogrammées après chaque synchro et au redémarrage.

**Hors ligne** : prédictions sur 7 jours (veille incluse), port, favoris et réglages mémorisés. Données en mémoire signalées par une pastille orange et la date de mise à jour ; des données périmées ne sont jamais affichées comme actuelles.

**Mode ambiant** : affichage noir, sans animation ni aplat lumineux. Animations également coupées en mode économie d'énergie.

## Sources de données

| Source | Accès | Utilisé ? |
|---|---|---|
| **SHOM** (API « Marées à la carte » / SUP Marée) | Clé obtenue par **abonnement payant** sur la boutique SHOM ; la diffusion dans une application mobile est une **réutilisation commerciale** soumise à licence et à une mention d'autorisation. | Non intégré : impossible sans contrat. L'architecture permet de l'ajouter (voir ci-dessous). |
| **WorldTides v3** | Clé API, crédits payants (formule individuelle ≈ 4 $/an pour 1 000 crédits, crédits offerts à l'inscription). Prédictions issues de stations marégraphiques et de modèles globaux. | **Oui**, fournisseur réel par défaut. |
| **Mode démo** | Aucun accès réseau. | Données **fictives**, signalées par un badge « DÉMO » partout (écrans, complications, notifications). |

Ce qui est calculé sur la montre (sans réseau) :
- **Coefficients** : le coefficient français est défini à partir de la marée à Brest. Faute d'accès libre aux coefficients officiels, l'app le calcule à partir du marnage de Brest (`C ≈ marnage / 6,10 m × 100`, borné 20–120) et l'affiche comme « calculé ». Écart possible de quelques points avec l'annuaire officiel.
- **Lune** : longitudes écliptiques basse précision (Meeus) ; heures des phases à ≈ 1 h près.
- **Soleil** : algorithme du NOAA ; lever/coucher à ≈ 2 min près.

**Stations** : chaque port pointe vers un marégraphe ; WorldTides renvoie le nom de la station réellement utilisée, affiché dans *Paramètres → Station*.
- **Nantes** : la marée y dépend fortement du débit de la Loire ; aucune station de prédiction adaptée. L'app ne fournit **aucune** donnée pour Nantes et propose Saint-Nazaire.
- **Biarritz** : pas de marégraphe ; la recherche « Biarritz » renvoie Boucau-Bayonne (≈ 6 km), sans correction.

### Ajouter un fournisseur (ex. SHOM sous licence)
Implémenter `TideDataProvider` (`core/src/main/kotlin/com/tidalwatch/core/provider/TideDataProvider.kt`), ajouter une valeur à `DataSource`, puis l'enregistrer dans `AppContainer.provider()`. Rien d'autre ne change : cache, écrans, complications et alertes consomment des `TideDataSet`.

## Clé API WorldTides

1. Créez un compte sur <https://www.worldtides.info/register> (crédits gratuits offerts pour tester).
2. Récupérez votre clé dans *Settings* sur worldtides.info.
3. À la racine du projet, dans `local.properties` (fichier **jamais versionné**), ajoutez :
   ```properties
   WORLDTIDES_API_KEY=votre_cle
   ```
   (ou définissez la variable d'environnement `WORLDTIDES_API_KEY` avant la compilation).
4. Recompilez. Sans clé, l'application démarre en mode démo et l'indique.

**Consommation** : une actualisation d'un port = 3 crédits (hauteurs 7 j + extrema 7 j + extrema de Brest pour les coefficients). Synchro par défaut toutes les 24 h pour le port principal et 2 favoris maximum ; le cache évite tout appel tant que les données sont fraîches. Avec 1 port et une synchro quotidienne : ≈ 1 100 crédits/an.

> Les APK produits par la CI GitHub **ne contiennent pas de clé** (dépôt public) : ils tournent en mode démo. Pour des données réelles, compilez vous-même avec votre clé.

## Compiler

Prérequis : Android Studio (Ladybug ou plus récent) avec le SDK Android 36, ou JDK 17 + SDK en ligne de commande.

```bash
git clone https://github.com/crapougnoute/tidal-watch.git
cd tidal-watch
echo "WORLDTIDES_API_KEY=votre_cle" >> local.properties   # facultatif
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

**APK sans rien installer** : onglet *Actions* du dépôt GitHub → dernier build → artefact `tidal-watch-apk` (mode démo).

## Installer sur une montre Wear OS

1. Sur la montre : *Paramètres → Système → À propos → Informations logicielles*, touchez 7 fois **Numéro de build** pour activer les options développeur.
2. *Paramètres → Options pour les développeurs* : activez **Débogage ADB** et **Déboguer via Wi-Fi** (montre et ordinateur sur le même Wi-Fi).
3. Wear OS 3+ : *Débogage sans fil → Associer un nouvel appareil* puis sur l'ordinateur :
   ```bash
   adb pair IP:PORT_APPAIRAGE   # code affiché sur la montre
   adb connect IP:PORT
   adb install -r app-debug.apk
   ```
4. Lancez **Tidal Watch** depuis la liste des applications. Pour les complications : appui long sur le cadran → *Personnaliser* → choisissez un emplacement → *Tidal Watch*.

Alertes exactes à la minute : *Paramètres de la montre → Applications → Tidal Watch → Alarmes et rappels* (sinon l'alerte peut arriver quelques minutes plus tard en veille profonde).

## Architecture

```
core/   Kotlin pur (JVM), sans Android : testé sur la CI et en local
  model/        Port, TideEvent, TideHeight, TideDataSet, DataSource
  catalog/      PortCatalog (ports, alias, recherche sans accents, port le plus proche)
  provider/     TideDataProvider + exceptions typées
    worldtides/ Retrofit + kotlinx.serialization
    demo/       Données fictives clairement identifiées
  repository/   TideRepository (cache d'abord, réseau si nécessaire), TideCache
  tide/         TideCalculator (hauteur, tendance, prochaines PM/BM, jours civils), CoefficientCalculator
  astro/        MoonCalculator, SunCalculator
  alerts/       AlertPlanner (alertes sans doublon)
  format/       TideFormat (virgule décimale, 24 h, dates françaises)
app/    Application Wear OS (MVVM)
  data/local/   Room : TideDatabase, TideDao, entités, RoomTideCache
  data/prefs/   DataStore : SettingsRepository
  di/           AppContainer (injection manuelle, démarrage rapide)
  sync/         TideSyncWorker + SyncScheduler (WorkManager, réseau + batterie non faible)
  notifications/ canaux, AlarmManager, réception, redémarrage
  complication/ 4 services de complications (timeline)
  location/     NearestPortLocator (LocationManager, sans Play Services)
  ui/           MainActivity (mode ambiant), navigation, thème, composants, écrans, ViewModels
```

Flux : `Écran ← ViewModel (StateFlow) ← AppContainer.loadTides() ← TideRepository ← TideCache (Room) / TideDataProvider`.

**Heures et fuseaux** : tout est stocké en instants UTC (`epochSeconds`). L'affichage se fait dans le fuseau du port (`Europe/Paris`), ce qui gère automatiquement les jours de 23 h et 25 h des changements d'heure. Les données sont demandées à partir de minuit (heure locale) de la veille.

**Dépendances principales** : Kotlin 2.2, AGP 8.13, Wear Compose Material 3 1.5, Room 2.7 (KSP), DataStore 1.1, WorkManager 2.10, Watch Face Complications 1.2, Retrofit 3, kotlinx.serialization. Versions dans `gradle/libs.versions.toml`.

## Design

- **Palette** : bleu nuit `#071827`, bleu océan `#0B2940`, turquoise `#19C7D5`, cyan `#43E4E8`, blanc cassé `#F4F8FA`, gris bleuté `#8FA8B8`, orange doux `#FFB45C` (alertes, hors ligne, démo). Thème clair facultatif.
- **Écran rond** : anneau de marée sur le pourtour, ouvert en haut pour l'heure système ; contenu centré avec marges généreuses ; listes `ScalingLazyColumn` qui suivent la courbure.
- **Typographie** : grande valeur en chiffres tabulaires (40 sp), libellés en capitales espacées, aucun texte sous 10 sp.
- **Animations** : houle lente en fond, flèche de tendance qui respire, tracé de la courbe, remplissage de l'anneau, fondu au changement de port. Toutes coupées en ambiant et en économie d'énergie.
- **Accessibilité** : descriptions vocales sur les cartes, la pastille de synchro et les complications ; cibles tactiles ≥ 36 dp ; couronne rotative sur toutes les listes et sur la courbe.

## Tests

```bash
./gradlew -PcoreOnly :core:test   # sans SDK Android
./gradlew test                    # tout
```
Couverts : interpolation et règle du cosinus, tendance, prochaines PM/BM, absence d'extrapolation, jours civils été/hiver et jour du passage à l'heure d'été (23 h), coefficients, phases lunaires et lever/coucher du soleil comparés à des éphémérides, recherche de ports (accents, alias), Nantes sans données inventées, client WorldTides (analyse JSON, clé absente/refusée, crédits épuisés, coupure réseau, réponse invalide) via MockWebServer, cache (hors ligne, données périmées jamais présentées comme actuelles, séparation démo/réel), planification des alertes.

## Limites connues

- Prédictions WorldTides ≠ prédictions officielles SHOM ; coefficients approchés.
- Liste de ports volontairement limitée aux stations vérifiables ; étendre `PortCatalog` pour en ajouter.
- Recherche texte via le clavier/la dictée de la montre (pas de champ de saisie inline sur Wear OS).
- Les APK de la CI n'ont pas de clé API (mode démo).
