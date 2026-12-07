# Installer Horaire des Marées — guide pas à pas

Ce guide est fait pour quelqu'un qui n'a jamais fait ça.
L'application ne demande ni compte, ni clé, ni connexion Internet pour fonctionner.

- 📱 [Sur un téléphone Android](#-sur-un-téléphone-android-2-minutes) : 2 minutes, rien d'autre à installer.
- ⌚ [Sur une montre Wear OS](#-sur-une-montre-wear-os-15-minutes) : 15 minutes, avec un ordinateur.

---

## 📱 Sur un téléphone Android (2 minutes)

1. Sur le téléphone, ouvrez ce lien : 👉 **[horaire-des-marees.apk](https://github.com/crapougnoute/horaire-des-marees/releases/latest/download/horaire-des-marees.apk)**
   Le téléchargement commence. Si le téléphone avertit que « ce type de fichier peut être dangereux », touchez **Télécharger quand même**.
2. Quand le téléchargement est terminé, touchez la notification (ou ouvrez l'application **Fichiers** → **Téléchargements**) puis touchez **horaire-des-marees.apk**.
3. La première fois, le téléphone indique que l'installation d'applications inconnues est bloquée :
   touchez **Paramètres**, activez **Autoriser cette source**, puis revenez en arrière.
4. Touchez **Installer**. Si Google Play Protect affiche un message (application inconnue), touchez **Installer quand même**.
5. Touchez **Ouvrir**. ✅ C'est terminé ! L'application est aussi dans la liste de vos applications.

Pour choisir votre port, touchez le nom du port en haut à droite.
**Mises à jour** : l'application vérifie toute seule s'il existe une nouvelle version. Quand c'est le cas, un bandeau « Mise à jour disponible » apparaît : touchez **Installer la mise à jour**, puis **Mettre à jour** (la première fois, Android demande d'autoriser l'installation : touchez **Autoriser**, activez l'option, puis revenez). Vos réglages sont conservés.

### Ajouter un widget sur l'écran d'accueil

1. Sur l'écran d'accueil, **appuyez longuement** sur un espace vide, puis touchez **Widgets**.
2. Cherchez **Horaire des Marées** et choisissez :
   - **Marée maintenant** (petit carré) : hauteur d'eau, montante ou descendante, prochaines pleine et basse mer ;
   - **Courbe des marées** (rectangle) : la courbe sur 24 h avec un trait orange à l'heure actuelle.
3. Faites-le glisser où vous voulez. Pour l'agrandir, appuyez longuement dessus et tirez les bords.

Le widget suit le port choisi dans l'application. Il se met à jour tout seul quand vous regardez votre téléphone, sans vider la batterie. Touchez-le pour ouvrir l'application.

### Régler les notifications

En bas de l'application, rubrique **Alertes**, activez ce que vous voulez recevoir :
- **Avant la pleine mer** / **Avant la basse mer** : touchez **Délai de l'alerte** pour choisir à l'heure de la marée, 15 min, 30 min, 1 h ou 2 h avant ;
- **Fort coefficient** : réglez le seuil avec **−** et **+**, et l'heure de l'alerte ;
- **Résumé des marées du jour** : chaque jour à l'heure choisie, la liste des marées des 24 h suivantes ;
- **Silence la nuit** : aucune alerte de pleine ou basse mer entre 22 h et 7 h.

La première fois, Android demande l'autorisation d'afficher des notifications : touchez **Autoriser**.

> Pourquoi ces avertissements ? L'application ne vient pas du Play Store. Le téléphone prévient par précaution pour tout fichier installé directement ; c'est normal.

---

# ⌚ Sur une montre Wear OS (15 minutes)

Vous n'avez rien à programmer : vous allez seulement copier-coller 3 commandes.

**Il vous faut :**
- une montre **Wear OS** (Samsung Galaxy Watch 4 ou plus récente, Google Pixel Watch, TicWatch, Oppo, Xiaomi Watch 2…) ;
- un **ordinateur Windows** (ou Mac, voir à la fin) ;
- le **même réseau Wi-Fi** pour la montre et l'ordinateur (celui de la maison, par exemple).

---

## Étape 1 — Télécharger les deux fichiers sur l'ordinateur

1. Créez un dossier sur votre Bureau et appelez-le **`montre`**.
2. Téléchargez **l'outil d'installation de Google** (gratuit, officiel) :
   👉 https://dl.google.com/android/repository/platform-tools-latest-windows.zip
3. Ouvrez le fichier téléchargé (`platform-tools-latest-windows.zip`), puis faites glisser le dossier **`platform-tools`** qu'il contient dans votre dossier **`montre`**.
4. Téléchargez **l'application Horaire des Marées** :
   👉 [horaire-des-marees.apk](https://github.com/crapougnoute/horaire-des-marees/releases/latest/download/horaire-des-marees.apk)
5. Déplacez **`horaire-des-marees.apk`** à l'intérieur du dossier **`montre\platform-tools`**.

✅ Le dossier `montre\platform-tools` contient maintenant, entre autres, `adb.exe` **et** `horaire-des-marees.apk`.

---

## Étape 2 — Préparer la montre (à faire une seule fois)

Les noms des menus peuvent varier légèrement selon la marque.

1. Sur la montre, ouvrez **Paramètres** ⚙️.
2. Allez dans **Système → À propos** (ou **À propos de la montre**) **→ Informations logicielles**.
3. Touchez **7 fois de suite** la ligne **« Numéro de build »** (ou « Version du logiciel »).
   Un message indique « Vous êtes maintenant développeur ».
4. Revenez au menu principal des Paramètres : un nouveau menu **« Options pour les développeurs »** est apparu (tout en bas). Ouvrez-le.
5. Activez **« Débogage ADB »** et acceptez.
6. Activez **« Débogage sans fil »** (ou « Déboguer via Wi-Fi ») et acceptez.
7. Touchez le texte **« Débogage sans fil »** pour l'ouvrir, puis **« Associer un nouvel appareil »**.

✅ La montre affiche un **code à 6 chiffres** et une adresse du type **`192.168.1.93:42657`**.
Laissez cet écran ouvert.

---

## Étape 3 — Ouvrir la fenêtre de commandes

1. Sur l'ordinateur, ouvrez le dossier **`montre\platform-tools`**.
2. **Faites un clic droit dans un espace vide** du dossier, puis choisissez **« Ouvrir dans le Terminal »**.
   (Sous Windows 10 : maintenez la touche **Maj ⇧** enfoncée pendant le clic droit, puis « Ouvrir la fenêtre PowerShell ici ».)

✅ Une fenêtre noire ou bleue s'ouvre, avec une ligne qui se termine par `platform-tools>`.

---

## Étape 4 — Relier l'ordinateur à la montre

Tapez la commande suivante **en remplaçant l'adresse** par celle affichée sur la montre, puis appuyez sur **Entrée** :

```
.\adb.exe pair 192.168.1.93:42657
```

L'ordinateur demande `Enter pairing code:` → tapez le **code à 6 chiffres** de la montre, puis **Entrée**.

✅ Le message **`Successfully paired`** s'affiche.

> La première fois, Windows peut demander d'autoriser `adb` sur le réseau : cliquez sur **Autoriser**.

---

## Étape 5 — Installer l'application

Attendez 5 secondes, puis tapez :

```
.\adb.exe devices
```

✅ Une ligne se terminant par **`device`** apparaît (par exemple `adb-e0cd8ff9-tk8tIr._adb-tls-connect._tcp   device`).

Tapez ensuite :

```
.\adb.exe install -r horaire-des-marees.apk
```

✅ Après quelques secondes, le mot **`Success`** s'affiche. **C'est installé !**

---

## Étape 6 — Utiliser Horaire des Marées

- Appuyez sur le bouton de la montre pour voir la liste des applications et ouvrez **Horaire des Marées**.
- Choisissez votre port : touchez le nom du port en haut de l'écran.
- **Mettre la marée sur le cadran** : appui long sur le cadran → **Personnaliser** → touchez un emplacement → **Horaire des Marées** → choisissez « hauteur », « prochaine pleine mer », « prochaine basse mer » ou « coefficient ».
- **Alertes exactes à la minute** (facultatif) : Paramètres de la montre → Applications → Horaire des Marées → autorisez « Alarmes et rappels ».

**Conseil batterie :** une fois l'installation terminée, vous pouvez désactiver « Débogage ADB » dans les Options pour les développeurs. L'application reste installée.

---

## En cas de problème

| Ce qui s'affiche | Que faire |
|---|---|
| `more than one device/emulator` | Tapez `.\adb.exe devices`. Si une ligne affiche `offline`, tapez `.\adb.exe disconnect` puis recommencez l'étape 5. Sinon, copiez le nom de la ligne qui finit par `device` et tapez : `.\adb.exe -s NOM_COPIÉ install -r horaire-des-marees.apk` |
| `offline` dans la liste | Même solution que ci-dessus. Ne tapez **pas** `adb connect` avec l'adresse d'association : elle sert uniquement à l'étape 4. |
| `failed to pair` ou code refusé | Le code change à chaque fois : sur la montre, retouchez « Associer un nouvel appareil » et recommencez l'étape 4 avec la **nouvelle** adresse et le **nouveau** code. |
| `adb.exe n'est pas reconnu…` | La fenêtre n'est pas ouverte dans le bon dossier : refaites l'étape 3 depuis le dossier `platform-tools`. |
| `No such file` / `horaire-des-marees.apk` introuvable | Le fichier `horaire-des-marees.apk` n'est pas dans le dossier `platform-tools` : déplacez-le (étape 1.5). |
| Rien n'apparaît dans `adb devices` | Vérifiez que la montre et l'ordinateur sont sur le **même Wi-Fi**, que le « Débogage sans fil » est toujours activé, puis recommencez l'étape 4. |
| Ça ne marche toujours pas | Redémarrez la montre, puis recommencez à partir de l'étape 2 (point 7). |

---

## Mettre à jour l'application plus tard

L'application vérifie toute seule les nouvelles versions et affiche une notification.
Sur la montre : **Paramètres** de l'application → **Installer la mise à jour**, puis confirmez.
Si la montre refuse l'installation directe, refaites simplement les étapes 3 à 5 avec le nouveau fichier (étape 1.4). Vos réglages sont conservés.

---

## Sur Mac

- À l'étape 1, téléchargez plutôt : https://dl.google.com/android/repository/platform-tools-latest-darwin.zip
- À l'étape 3 : clic droit sur le dossier `platform-tools` → **Services → Nouveau terminal au dossier**.
- Dans toutes les commandes, remplacez **`.\adb.exe`** par **`./adb`**.
  Si le Mac bloque `adb` (« développeur non identifié ») : Réglages Système → Confidentialité et sécurité → **Autoriser quand même**.
