# 🌊 Horaire des Marées

**Les horaires des marées des côtes françaises, sur votre montre Wear OS et votre téléphone Android.**
Gratuit, sans publicité, sans compte. Les marées sont **calculées sur l'appareil, sans Internet** ; l'application se **met à jour toute seule** depuis ce dépôt.

## 📲 Installer l'application

### 👉 [Guide d'installation pas à pas (débutant)](INSTALLATION.md)

- **Téléphone Android** : téléchargez le fichier et touchez-le pour l'installer (2 minutes).
- **Montre Wear OS** : installation depuis un ordinateur, expliquée étape par étape (15 minutes).

Le fichier à télécharger : [**horaire-des-marees.apk**](https://github.com/crapougnoute/horaire-des-marees/releases/latest/download/horaire-des-marees.apk) (toujours la dernière version).

## Aperçu

**Montre**

| | | |
|---|---|---|
| ![Tableau de bord](https://raw.githubusercontent.com/crapougnoute/horaire-des-marees/screenshots/1_tableau_de_bord.png) | ![Courbe](https://raw.githubusercontent.com/crapougnoute/horaire-des-marees/screenshots/2_courbe.png) | ![Prochaines marées](https://raw.githubusercontent.com/crapougnoute/horaire-des-marees/screenshots/3_prochaines_marees.png) |
| ![Lune et soleil](https://raw.githubusercontent.com/crapougnoute/horaire-des-marees/screenshots/4_lune_soleil.png) | ![Ports](https://raw.githubusercontent.com/crapougnoute/horaire-des-marees/screenshots/5_ports.png) | ![Mode ambiant](https://raw.githubusercontent.com/crapougnoute/horaire-des-marees/screenshots/1c_mode_ambiant.png) |

**Téléphone**

| | |
|---|---|
| ![Téléphone](https://raw.githubusercontent.com/crapougnoute/horaire-des-marees/screenshots/7_telephone.png) | ![Téléphone, thème clair](https://raw.githubusercontent.com/crapougnoute/horaire-des-marees/screenshots/7b_telephone_clair.png) |

**Widgets de l'écran d'accueil**

![Widgets](https://raw.githubusercontent.com/crapougnoute/horaire-des-marees/screenshots/8_widgets.png)

## Ce que fait l'application

- **Hauteur d'eau actuelle**, marée montante ou descendante, prochaine pleine mer et basse mer avec compte à rebours.
- **Horloge des marées** : pleine mer en haut, basse mer en bas, l'aiguille suit la vraie marée du jour.
- **Courbe de la journée**, **prochaines marées** sur plusieurs jours, **coefficients**.
- **Lune et soleil** : phase, prochaines pleine et nouvelle lune, lever et coucher du soleil.
- **13 ports** de Dunkerque à Bayonne, recherche et favoris.
- **Mises à jour automatiques** : l'application vérifie ce dépôt et propose la nouvelle version en un appui.
- Sur le téléphone : **widgets** pour l'écran d'accueil (marée actuelle, courbe sur 24 h).
- **Alertes personnalisables** : pleine mer, basse mer (à l'heure ou jusqu'à 2 h avant), fort coefficient (seuil et heure au choix), résumé quotidien, silence la nuit.
- Sur la montre : **complications** pour le cadran, mode ambiant économe.

## Précision

Les marées sont calculées avec la méthode des annuaires, à partir de données publiques (TICON-3 et SHOM).
Vérifiées contre l'annuaire officiel de Brest : **6 minutes et 7 cm d'écart au maximum**, coefficients à ±1 point.

> ⚠️ Ce ne sont pas les annuaires officiels du SHOM et la météo (vent, pression) n'est pas prise en compte. Ne les utilisez pas seules pour la navigation.

## Pour les développeurs

Compilation, architecture, sources de données et tests : voir la [documentation technique](DEVELOPPEMENT.md).

**Crédits** : constantes harmoniques TICON-3 © Hart-Davis, Dettmering & Seitz, CC BY 4.0 ; niveaux moyens © SHOM, Licence Ouverte 2.0.
