# 🌊 Horaire des Marées

**Les horaires des marées de France et du monde entier, sur votre montre Wear OS et votre téléphone Android.**
Gratuit, sans publicité, sans compte. Les marées sont **calculées sur l'appareil, sans Internet** ; l'application se **met à jour toute seule** depuis ce dépôt.

## 📲 Installer l'application

### 👉 [Guide d'installation pas à pas (débutant)](INSTALLATION.md)

- **Téléphone Android** : téléchargez le fichier et touchez-le pour l'installer (2 minutes).
- **Montre Wear OS** : installation depuis un ordinateur, expliquée étape par étape (15 minutes).

Le fichier à télécharger : [**horaire-des-marees.apk**](https://github.com/crapougnoute/horaire-des-marees/releases/latest/download/horaire-des-marees.apk) (toujours la dernière version).

📜 **Nouveautés** : chaque version a sa [release avec ses notes](https://github.com/crapougnoute/horaire-des-marees/releases) ; l'historique complet est dans [CHANGELOG.md](CHANGELOG.md).

## Aperçu

**Montre**

| | | |
|---|---|---|
| ![Tableau de bord](docs/screenshots/1_tableau_de_bord.png) | ![Courbe](docs/screenshots/2_courbe.png) | ![Prochaines marées](docs/screenshots/3_prochaines_marees.png) |
| ![Lune et soleil](docs/screenshots/4_lune_soleil.png) | ![Ports](docs/screenshots/5_ports.png) | ![Mode ambiant](docs/screenshots/1c_mode_ambiant.png) |

**Téléphone**

| | |
|---|---|
| ![Téléphone](docs/screenshots/7_telephone.png) | ![Téléphone, thème clair](docs/screenshots/7b_telephone_clair.png) |
| ![Photo et lumière](docs/screenshots/7e_telephone_photo.png) | ![Organiser l'accueil](docs/screenshots/7f_telephone_organiser.png) |

**Widgets de l'écran d'accueil**

| Marées | Ciel |
|---|---|
| ![Widgets marées](docs/screenshots/8_widgets.png) | ![Widgets ciel](docs/screenshots/9_widgets_ciel.png) |

## Ce que fait l'application

- **Hauteur d'eau actuelle**, marée montante ou descendante, prochaine pleine mer et basse mer avec compte à rebours.
- **Horloge des marées** : pleine mer en haut, basse mer en bas, l'aiguille suit la vraie marée du jour.
- **Courbe de la journée**, **prochaines marées** sur plusieurs jours, **coefficients** (histogramme de la semaine).
- **Environ 2 200 ports dans le monde** (France détaillée), recherche par ville ou pays, port le plus proche, favoris.
- **Photo et lumière** : heure bleue, heure dorée, crépuscules, nuit noire, ciel noir sans lune, directions du soleil et de la lune.
- **Lune et soleil** : phase dessinée, lever et coucher, prochaines phases, course du soleil.
- **Téléphone** : barre d'onglets en bas (Accueil, Marées, Photo, Lune, Réglages), **calendrier** pour voir n'importe quel jour de n'importe quelle année.
- **Accueil personnalisable** (Réglages › Organiser l'accueil) : ajoutez, retirez et réordonnez les blocs par **glisser-déposer**.
- **Cadran d'accueil personnalisable**, sur la montre comme sur le téléphone : infos au centre (hauteur, prochaine marée, compte à rebours,
  météo…), pastilles du bas (coefficient, lune, vent, mer, soleil, lumière…), horloge des marées affichée ou non. Sur la montre,
  le **menu d'accueil** se réorganise aussi (Paramètres › Personnaliser).
- **Météo sans clé** (modèles AROME et ARPEGE de **Météo-France**, via Open-Meteo) : maintenant, heure par heure, 4 jours, vent et rafales,
  et **état de la mer** (houle, température de l'eau). Lieu au choix : le port, votre position ou une ville. Actualisée toutes les 15 min
  quand l'appli est ouverte ; le dernier relevé reste affiché hors ligne.
- **7 thèmes de couleurs** (Océan, Lagon, Coucher de soleil, Aurore boréale, Corail, Tempête, Noir intégral), en sombre ou en clair.
- **11 widgets** pour l'écran d'accueil du téléphone : marée maintenant, compte à rebours, courbe 24 h, horloge des marées, prochaines marées,
  semaine des marées, coefficients, heure bleue et dorée, nuit noire, lune, soleil. Un appui ouvre la bonne rubrique.
- **Alertes personnalisables** : pleine mer, basse mer (délai réglable jusqu'à 6 h avant), fort coefficient (seuil et heure au choix), résumé quotidien, silence la nuit.
  Sur la montre, chaque délai et chaque heure se règlent à la main avec − et +.
- Sur la montre : **7 complications** pour le cadran (hauteur, prochaine PM, prochaine BM, coefficient, lune, soleil, moment photo), mode ambiant économe.
- **Interface fluide** : animations douces, transitions, ombres ; coupées automatiquement en mode économie d'énergie.
- **Fonctionne hors ligne, sans clé API** : marées calculées sur l'appareil. Internet sert aux **mises à jour automatiques**
  à la **météo** et à **synchroniser les levers / couchers du soleil et de la lune** (MET Norway, gratuit) ; ces heures sont gardées
  sur le téléphone pour l'usage hors ligne, et recalculées sur l'appareil si elles n'ont jamais été téléchargées.

## Précision

Les marées sont calculées avec la méthode des annuaires, à partir de données publiques (TICON-3 et SHOM).
Vérifiées contre l'annuaire officiel de Brest : **6 minutes et 7 cm d'écart au maximum**, coefficients à ±1 point.

> ⚠️ Ce ne sont pas les annuaires officiels du SHOM et la météo (vent, pression) n'est pas prise en compte. Ne les utilisez pas seules pour la navigation.

## Pour les développeurs

Les calculs (marées, soleil, lune) tournent dans un cœur en **Rust** ; l'interface reste native Android (Jetpack Compose).
Compilation, architecture, sources de données et tests : voir la [documentation technique](DEVELOPPEMENT.md).

**Crédits** : constantes harmoniques TICON-3 © Hart-Davis, Dettmering & Seitz, CC BY 4.0 ; niveaux moyens © SHOM, Licence Ouverte 2.0 ;
levers et couchers en ligne : MET Norway (api.met.no), CC BY 4.0.
