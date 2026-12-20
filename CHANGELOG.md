# Historique des versions

Chaque version publiée devient une [release GitHub](https://github.com/crapougnoute/horaire-des-marees/releases) avec ces notes.
La section du haut décrit la prochaine version : elle est publiée automatiquement à la fusion dans `main`
(numéro de version = numéro de build, « 1.N »). Une nouvelle section = une nouvelle release.

## Interface plus claire, corrections et catalogue en Rust (20 décembre 2026)

- Personnaliser le cadran : aperçu en direct du cadran (téléphone et montre), infos à glisser pour les déplacer, ajout d'un appui.
- Plus aucun texte coupé : titres sur une ligne, pastilles du cadran sur deux lignes quand il y en a quatre, textes qui s'ajustent à leur case.
- Thèmes rangés en grille régulière, avec des noms courts.
- Lumière : légende lisible (crépuscules nautique et astronomique distincts) et pastille de couleur devant chaque horaire, comme sur la frise.
- Montre : chaque pastille du cadran ouvre l'écran qui la détaille (météo, lune, lumière, marées) au lieu d'ouvrir toujours la Lune.
- Montre : les boutons − / + des alertes ne ratent plus un appui rapide.
- Montre : le seuil de coefficient se règle avec le même sélecteur que les autres alertes ; icône ajoutée au port principal.
- Météo : le chargement ne reste plus bloqué si l'on quitte l'écran pendant la mise à jour.
- Téléphone : la fenêtre « Lieu de la météo » reste ouverte quand on tourne l'écran ; textes harmonisés.
- Rust : le catalogue des 2 200 ports du monde est lu et cherché par le cœur Rust (ouverture de la recherche environ 3 fois plus rapide, chaque recherche 5 fois plus rapide, port le plus proche 6 fois plus rapide).
- Démarrage plus rapide : planification des tâches et lecture de la météo en cache sortis du premier écran ; plus de flash dans le mauvais thème à l'ouverture.
- Publication : une fusion ne peut plus être bloquée par un message « skip ci » des captures d'écran.

## Météo Météo-France, cadran personnalisable et thèmes (20 décembre 2026)

**Météo** (sans clé, modèles AROME et ARPEGE de Météo-France via Open-Meteo)
- Nouvel écran Météo sur la montre et nouveau bloc Météo sur l'accueil du téléphone : température, ressenti, ciel,
  vent et rafales, humidité, pluie, prévisions heure par heure et sur 4 jours.
- État de la mer au port : hauteur et direction de la houle, période, température de l'eau.
- Lieu au choix : le port choisi, votre position, ou n'importe quelle ville (recherche).
- Actualisée toutes les 15 minutes tant que l'appli est ouverte ; le dernier relevé reste affiché hors ligne, avec son heure.

**Personnalisation**
- Le cadran d'accueil se personnalise (montre et téléphone) : choix et ordre des infos au centre, des pastilles du bas
  (coefficient, lune, marée suivante, soleil, température, vent, mer, lumière) et affichage ou non de l'horloge des marées.
- Montre : le menu d'accueil se réorganise comme sur le téléphone (Paramètres › Personnaliser).
- 7 thèmes de couleurs, en sombre ou en clair : Océan, Lagon, Coucher de soleil, Aurore boréale, Corail, Tempête, Noir intégral.

**Montre**
- Chaque menu s'ouvre en haut de la page (et plus au milieu).
- Alertes : délais et heures réglables à la main avec − et + (fini les valeurs qui défilent à chaque appui).

**Lumière (heure dorée, heure bleue…)**
- Frise plus lisible : heures graduées, repère « maintenant » épais avec l'heure affichée, légende des couleurs
  avec la lumière actuelle mise en avant.

## Cœur de calcul en Rust, lancement plus rapide (20 décembre 2026)

**Moteur Rust** (même principe que Discord « Phoenix » : cœur en Rust, interface native)
- Le calcul des marées, du soleil, de la lune, des heures photo et de la nuit noire est maintenant fait en Rust.
- Résultats identiques à la version précédente (vérifié automatiquement sur 312 stations et une année entière).
- Calcul des marées environ 3 fois plus rapide, heures photo et nuit noire environ 8 fois plus rapides au premier calcul.

**Lancement**
- Le premier écran ne charge plus les 2 200 stations du monde avant de s'afficher.
- Le code de l'appli est compilé à l'installation au lieu de l'être au premier lancement.

Interface, widgets, montre et réglages : inchangés.

## Stabilité et fluidité sur la montre : fin des plantages, affichage revu (18 décembre 2026)

**Plantages corrigés**
- **Montres Wear OS 3 (Android 11, ex. Galaxy Watch 4)** : planter dès qu'une alerte de marée était programmée
  (alarme exacte non disponible sur cette version d'Android). Corrigé, avec repli automatique.
- Plus aucune erreur en arrière-plan (réseau, base de données, réglages, localisation) ne peut fermer l'appli :
  elles sont interceptées et l'appli garde son dernier état affiché.
- Liste « Prochaines marées » : plus de plantage si deux marées tombent à la même seconde.
- Les complications du cadran ne plantent plus et ne ralentissent plus le cadran : elles lisent uniquement les
  données déjà calculées (elles se remplissent à la première ouverture de l'appli ou à la synchro suivante).
- Mises à jour : une installation qui échoue ne reste plus bloquée sur « Confirmez l'installation », et le fichier
  téléchargé est supprimé ensuite.

**Fluidité et batterie**
- Ouverture plus rapide : le catalogue mondial des stations n'est plus chargé sur le thread principal au lancement.
- Animation d'ouverture (houle) et flèche de tendance : seul le dessin est actualisé, plus l'écran entier.
- Recherche de port : plus de recompilation de motifs à chaque lettre tapée.
- Lever/coucher du soleil, lune et horaires photo calculés hors du thread principal.
- Synchronisation en ligne : ne re-télécharge plus les jours déjà en mémoire, nettoie les anciennes données.
- Le mode économie d'énergie de la montre est pris en compte immédiatement (animations coupées sans relancer l'appli).

**Affichage sur écran rond**
- Écrans Courbe, Lune, Photo, Prochaines marées : « Chargement… » pendant le calcul (plus d'écran vide ni de faux
  « aucune donnée »), et message dédié s'il n'y a plus de marée à venir.
- Textes qui ne se chevauchent plus et ne sont plus coupés : « Marée descendante », « Pleine mer », lignes
  d'information longues (passage à 2 lignes si besoin), notes longues remplacées par des versions courtes sur la montre.
- Boutons plus grands (48 dp) : favoris, jours de la courbe. Courbe adaptée aux petits écrans.
- Thème clair : meilleur contraste des boutons.

**Calculs**
- Lever et coucher du soleil calculés hors ligne : corrigé pour l'Asie-Pacifique et l'ouest des Amériques
  (les heures pouvaient être décalées de plusieurs jours).
- Prévisions de marée : plus de valeurs erronées rares quand deux calculs se croisent.
- Si l'horloge de la montre recule, les données ne sont plus considérées comme fraîches à tort.

**Widgets (téléphone)** : images plafonnées pour éviter qu'un grand widget reste figé, plus de plantage au rafraîchissement.

## Nouvelle interface téléphone : onglets en bas, calendrier, lune synchronisée (8 décembre 2026)

**Navigation repensée** : le menu en haut à gauche est remplacé par une **barre d'onglets en bas de l'écran**
(Accueil, Marées, Photo, Lune, Réglages), comme sur iPhone. Chaque onglet garde sa position ; toucher l'onglet
ouvert remonte en haut ; transitions glissées entre onglets et vers les sous-pages.
- **Port** : pastille en haut à droite (et carte dans Réglages). Le choix s'ouvre en panneau depuis le bas, avec
  recherche, **port le plus proche** et **favoris**.
- **Calendrier** : touchez la date au-dessus de la courbe ou des horaires photo pour choisir **n'importe quel jour,
  n'importe quelle année**. Bouton « Revenir à aujourd'hui ».
- **Alertes réglables à la minute près** : un appui sur un délai ou une heure ouvre une fenêtre de réglage
  (curseur, − / +, raccourcis). Délais jusqu'à 6 h avant la marée.
- **Organiser l'accueil** : désormais dans **Réglages**, avec **glisser-déposer** (poignée ou appui long).
- **Lever et coucher du soleil et de la lune synchronisés en ligne** (institut météorologique norvégien, sans clé) :
  téléchargés pour 10 jours, gardés sur le téléphone, utilisés hors ligne et resynchronisés dès le retour du réseau.
  Sans Internet et sans données téléchargées, le calcul sur l'appareil prend le relais.
- **2 nouveaux widgets** (11 au total) : **Compte à rebours** jusqu'à la prochaine marée, **Semaine des marées**
  (pleines mers et coefficients sur 7 jours). Les widgets Lune, Soleil et Nuit noire utilisent les heures synchronisées.
- Réglages regroupés en cartes (Port, Affichage, Alertes, À propos), en-tête avec la date et grand titre, petites
  cases « coefficient / lune / marée suivante » sous l'horloge, animations d'appui sur les éléments touchables.

## Widgets plus lisibles sur petite taille (8 décembre 2026)

- Widgets étroits (2 colonnes) : textes ajustés pour ne plus être tronqués (Lune, Soleil, Coefficients…).
- Plus jamais de ligne coupée à moitié en bas d'un widget : seules les lignes qui tiennent entièrement sont affichées.

## Widgets, accueil personnalisable et animations (8 décembre 2026)

**7 nouveaux widgets pour l'écran d'accueil** (9 au total), tous calculés sur le téléphone, sans Internet :
- **Horloge des marées** : cadran PM / BM avec l'aiguille et la hauteur d'eau.
- **Prochaines marées** : la prochaine marée et les suivantes, avec hauteurs et coefficients.
- **Coefficients** : coefficient du jour et des 6 jours suivants.
- **Heure bleue et heure dorée** : lumière du moment, prochain moment photo, frise colorée de la journée.
- **Nuit noire** : fenêtre de ciel noir sans lune, crépuscule et aube astronomiques, lever et coucher de lune.
- **Lune** : phase dessinée, illumination, lever, coucher, prochaines pleine et nouvelle lunes.
- **Soleil** : lever, coucher (avec direction), durée du jour, midi solaire, heure dorée du soir.
- Un appui sur un widget ouvre directement la bonne rubrique. Les widgets s'adaptent à leur taille
  et se redessinent après un changement d'heure, de fuseau ou une mise à jour de l'application.

**Accueil 100 % personnalisable** : dans « Organiser », retirez un bloc (✕), ajoutez-en (+), déplacez-les (flèches)
ou rétablissez l'accueil par défaut. Trois nouveaux blocs : **Coefficients de la semaine** (histogramme),
**Soleil** (course du soleil en arc) et **Nuit noire**.

**Montre** : 3 nouvelles complications pour le cadran : phase de la lune, prochain lever / coucher du soleil,
prochain moment photo.

**Interface plus fluide et plus jolie** (même style) : apparition en douceur des cartes, transitions entre
les rubriques, chiffres qui défilent quand ils changent, changement de jour animé, ombres douces et liseré
lumineux sur les cartes, menu avec en-tête dégradé. Les animations se coupent en mode économie d'énergie.

**Fiabilité et performances** : calculs du soleil et de la lune mis en cache et partagés entre l'accueil,
les pages et les widgets ; un widget en erreur n'empêche plus les autres de s'afficher.
Lien « Historique des versions » dans les paramètres.

## Outils photo, menu et accueil réorganisable (7 décembre 2026)

- Page **Photo et lumière** : heure bleue, heure dorée, crépuscules, nuit noire, ciel noir sans lune, directions du soleil et de la lune.
- Menu ☰ par rubrique sur le téléphone ; blocs de l'accueil réorganisables.

## Marées du monde entier (7 décembre 2026)

- Environ **2 200 marégraphes** dans le monde (TICON-3), recherche par ville ou pays, port le plus proche.

## Widgets et notifications personnalisables (7 décembre 2026)

- Deux widgets pour le téléphone : marée actuelle et courbe sur 24 h.
- Alertes avant pleine mer / basse mer, fort coefficient, résumé quotidien, silence la nuit.

## Mises à jour automatiques et interface téléphone (7 décembre 2026)

- Même application pour la montre et le téléphone, mise à jour automatique depuis GitHub.
- Calcul des marées 100 % hors ligne (méthode harmonique), horloge des marées, complications.
