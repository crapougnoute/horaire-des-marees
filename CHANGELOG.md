# Historique des versions

Chaque version publiée devient une [release GitHub](https://github.com/crapougnoute/horaire-des-marees/releases) avec ces notes.
La section du haut décrit la prochaine version : elle est publiée automatiquement à la fusion dans `main`
(numéro de version = numéro de build, « 1.N »). Une nouvelle section = une nouvelle release.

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
