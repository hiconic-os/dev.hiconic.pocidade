<!-- help: resolver; revision: 13 -->
# Résolution des dépendances

## Entrées {#inputs}

Choisir dépôt, parcours et portée. Les dépendances initiales utilisent `groupId:artifactId#version`, plages incluses. Ctrl+Espace propose les coordonnées connues ; flèches et Entrée sélectionnent. Classpath résout pour le chemin de classes ; le graphe transitif élargit l’analyse.

Tab complète les coordonnées jusqu’au plus long préfixe commun des résultats connus. Si une ambiguïté subsiste, les suggestions restent ouvertes ; flèches et Entrée choisissent un résultat. Un résultat unique est complété entièrement. Une liste tronquée ne prouve pas l’unicité. Ouvrir ou fermer une branche conserve les lignes existantes et le défilement ; seules les nouvelles lignes visibles sont créées.

Pendant la résolution, le panneau courant est protégé des clics et des modifications au clavier. L’indicateur apparaît après une seconde ; les requêtes rapides ne font pas clignoter le masque.

La résolution s’exécute en arrière-plan. Après un court délai, le panneau indique la phase, le nombre de dépendances résolues et l’activité courante. Annuler la résolution demande l’arrêt ; l’annulation reste affichée jusqu’à la fin du nettoyage. Les autres onglets restent utilisables. Un onglet masqué suspend ses demandes de statut et les reprend à sa sélection. Le lien identifie l’exécution sans révéler l’adresse du serveur.

Le graphe est récupéré après achèvement. Après son décodage dans le navigateur, la copie serveur est libérée. Si le transfert ou la confirmation échoue, les demandes authentifiées renouvellent une courte conservation après inactivité. Un résultat abandonné expire automatiquement, normalement après 60 secondes. Redémarrage, expiration ou libération nécessitent une nouvelle résolution ; le dépôt et les dépendances initiales restent dans le lien. L’API synchrone reste disponible.

Chaque onglet de résolution possède son propre scope d’actualisation du dépôt. La première résolution l’ouvre ; les suivantes le réutilisent, même avec d’autres terminaux ou options. **Actualiser l’état du dépôt** ouvre un nouveau scope et relance la résolution avec les paramètres actuels. Changer de dépôt abandonne le scope de l’onglet. Les autres onglets sont indépendants ; les sous-onglets d’analyse utilisent le graphe déjà chargé. L’heure affichée indique quand l’état a été acquis. Il s’agit d’un contexte d’actualisation/cache, pas d’un instantané immuable de la base.

La durée du scope est distincte de la fraîcheur du dépôt. Tant que cet onglet et la page du navigateur sont visibles, des heartbeats renouvellent la validité avant expiration, normalement après cinq minutes. Le renouvellement n’actualise ni métadonnées, ni heure d’acquisition, ni cache compilé. Les onglets masqués suspendent les heartbeats. Si le scope expire ou devient invalide, la prochaine résolution en ouvre automatiquement un nouveau ; l’action n’est pas bloquée. Un scope rejeté par le serveur est réessayé une fois avec un nouveau scope. **Actualiser l’état du dépôt** continue à forcer une actualisation immédiate et une nouvelle résolution.

L’âge est mesuré depuis la dernière actualisation réelle : vert avant une minute, jaune dès une minute, orange dès cinq minutes et rouge dès quinze minutes. Le texte indique aussi l’âge. Les heartbeats ne le remettent pas à zéro. Les couleurs indiquent l’âge, pas un instantané ni une garantie qu’aucun autre client n’a modifié les données.

La complétion des coordonnées procède désormais par étapes structurelles. Saisissez `com` puis Tab pour étendre le préfixe commun des groupes ; choisissez un groupe terminé par `:` pour passer aux artifacts. Les propositions d’artifacts se terminent par `#`, puis les versions sont proposées. Un fragment de nom sans groupe est aussi accepté. Tab complète jusqu’à la prochaine ambiguïté, sans choix arbitraire. Les flèches et Entrée ou un clic choisissent explicitement. Tab traverse automatiquement `:` et `#` et continue à travers tous les niveaux non ambigus. Il s’arrête uniquement là où les candidats diffèrent, même au milieu d’un nom ou d’une version. Une seule coordonnée complète est insérée intégralement. Ctrl+Espace liste les groupes même dans un champ vide. Échap ferme les propositions ; Tab peut ensuite déplacer normalement le focus. Seul le contenu connu et autorisé est proposé, pas tout le catalogue upstream. Le préfixe commun considère tous les candidats visibles même si le popup n’en montre que douze.

Les champs étroits gardent l’artifact et la version visibles hors édition. La coordonnée complète reste la valeur réelle et l’infobulle ; sélectionner et copier conserve tout le texte. Pendant l’édition, Début, Fin et le défilement horizontal fonctionnent normalement. La complétion place le curseur après le texte inséré. Un fragment de nom sans groupe est aussi accepté, mais les ambiguïtés doivent être précisées ou sélectionnées explicitement.

Le titre et l’aide se trouvent dans le panneau de contrôles au cadre discret. Déplacez le séparateur entre contrôles et résultats ou utilisez Gauche/Droite, Début et Fin lorsqu’il a le focus. La largeur est mémorisée. Formulaire, historique et arbre gardent leurs zones de défilement.

L’action d’information près du nœud ouvre ses détails dans une boîte de dialogue. Échap ou Fermer ramène à l’arbre ; sélectionner une ligne n’ouvre pas les détails. Le journal conserve sa place dans les commandes. Le séparateur entre le menu principal et l’espace de travail se règle aussi à la souris ou au clavier et mémorise sa largeur.

L’icône de panneau près du titre masque les commandes et le journal pour donner toute la largeur au graphe. L’icône dans l’en-tête du résultat les rétablit. Saisies, largeur, progression et branches ouvertes sont conservées, sans nouvelle résolution.

## Options du graphe {#graph}

Les badges activent séparément dépendances, dépendants, parents et imports. Parents et imports sont normalement désactivés. Les dépendants viennent du résultat chargé, pas de tout le serveur. Un onglet de nœud change le point de départ sans nouvelle résolution.

## Options d’affichage {#display}

La colonne de dépendance, groupId et scope sont désactivés par défaut. Activez ces détails au besoin. Les groupes apparaissent toujours automatiquement pour distinguer les identités ou expliquer une relocalisation.

La colonne artefact montre la solution ; la colonne dépendance facultative montre version demandée et différences d’identité. groupId peut être masqué sauf pour distinguer. L’affichage conserve l’expansion ; retirer des liens replie l’arbre aux nœuds initiaux.

## Filtrage de résolution {#filter}

Chaque analyse avec plusieurs entrées initiales propose son propre filtre local, notamment terminaux, résultats et conflits. Une seule racine ne nécessite pas de filtre de liste. Le compteur indique racines correspondantes / total ; les relations développées restent complètes. Chaque onglet conserve sa recherche. La ligne des métadonnées montre des secondes, puis des minutes, l’heure après une heure et la date avec l’heure après un jour. La couleur indique l’âge depuis la dernière actualisation réelle ; l’instant exact apparaît dans l’infobulle.

- Un texte simple, comme `core`, recherche dans groupId, artifactId et la version sans tenir compte de la casse.
- Les abréviations CamelCase correspondent aux segments du nom : `GCA` trouve `gm-core-api` ; `RMo` trouve `resource-model`. Chaque majuscule commence le segment suivant séparé par un tiret, selon l’idée du quick-import Eclipse.
- `*` représente un nombre quelconque de caractères, `?` un caractère. Les motifs couvrent le champ entier : `*core*`, `com.braintribe.*:GCA#2.*`.
- `group:artifact#version` limite les champs séparément. Les champs vides ne limitent rien : `:GCA`, `#2.*`, `com.braintribe.gm:`. Le texte simple dans un champ recherche une sous-chaîne ; les jokers et CamelCase suivent les règles ci-dessus.
- Tous les termes séparés par des espaces doivent correspondre : `braintribe core #2.*`.
- Les apostrophes exigent la valeur exacte du champ : `'gm-core-api'`.
- Échap ou le bouton d’effacement supprime le filtre. Les options du graphe et les branches développées sont conservées.

Le panneau de progression a une taille stable et son propre défilement. Il suit les nouvelles entrées tant que le **Verrouillage du défilement** est désactivé ; le déverrouiller affiche la dernière entrée. La durée totale et les durées des étapes évoluent pendant l’exécution et restent fixes après la fin. La complétion par Tab attend aussi une recherche de coordonnées en cours : aucune seconde frappe n’est nécessaire.

Les étapes terminées montrent seulement leur nom, état et durée. L’infobulle contient les compteurs et la dernière dépendance concrète ; la progression active reste visible. Les onglets d’analyse sont créés à leur première ouverture puis conservés, avec filtres, options, branches développées et position de défilement, sans nouvelle résolution.

---

### Sujets associés

[Recherche d’artefacts](search.md) · [Fichiers et métadonnées](parts.md) · [Dépannage](diagnostics.md)
