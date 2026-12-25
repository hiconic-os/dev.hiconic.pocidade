<!-- help: security; revision: 1 -->
# Règles d’accès

## Évaluation des règles {#evaluation}

Seules les règles explicitement configurées sur le dépôt sont évaluées, de haut en bas. La dernière correspondante décide ; refus et spécificité ne priment pas automatiquement. Sans correspondance, l’accès est refusé.

Les utilisateurs ayant un rôle administratif configuré peuvent toujours réparer ces paramètres. L’accès au contenu et les opérations nécessitent toujours des règles correspondantes.

## Public {#audience}

Une règle peut citer plusieurs rôles ; un seul suffit. Tout le monde inclut les anonymes et permet navigation ou téléchargements publics. Les identifiants techniques des rôles ne sont pas traduits.

## Actions {#actions}

Sélectionner les opérations autorisées ou refusées et le contenu. Lecture et publication ont des droits distincts. Un endpoint Maven public n’ouvre pas l’administration. Les refus fournissent des motifs modélisés.

Les groupes sont évalués dans l’ordre, y compris les groupes imbriqués et références. Une règle non correspondante s’abstient. Une règle terminale correspondante arrête toute l’évaluation. Les conditions utilisent le langage commun avec comparaisons directes de coordonnées et parties ; `latest` et `requiredByViews` sont indisponibles. Le test d’accès explique les décisions avant l’enregistrement.

La lecture déléguée exige l’accord de la source pour le consommateur précis et son activation sur le delegate composite ou la base de vue. Elle concerne uniquement navigation et téléchargement, jamais publication, suppression ou administration. L’accord ne se propage pas automatiquement aux autres delegates.

**Bibliothèque et composition :** Sans règle correspondante, l’accès est refusé. Les groupes partagés s’appliquent uniquement sur référence explicite. Une portée vide signifie disponibilité partout, sans application automatique. Ajouter ouvre un seul dialogue avec une pile de pages et un fil de navigation. La sélection propose directement nouvelles règles, groupes, exemples et blocs enregistrés ensemble. Les blocs enregistrés insèrent des références ; les exemples, des copies indépendantes. Les nouvelles règles et groupes restent d’abord des brouillons locaux. Un groupe peut rouvrir la sélection dans le même dialogue. Le retour abandonne seulement les brouillons quittés après confirmation et préserve la page parente. Enregistrer une copie dans la bibliothèque crée un bloc réutilisable en laissant la règle locale indépendante. Tout autoriser permet aussi publication, suppression et gestion anonymes sans arrêter l’évaluation.

Le groupe ouvert est déjà le contexte de la page et n’apparaît pas comme racine supplémentaire. Cela vaut aussi pour les règles du dépôt. La liste commence par ses membres. Ajouter une règle vise toujours le groupe ouvert, indépendamment de la sélection. Pour ajouter dans un sous-groupe, ouvrez-le d’abord en modification.

---

### Sujets associés

[Filtres de contenu](filters.md) · [Dépôts](repositories.md) · [Dépannage](diagnostics.md)

Choisissez les rôles dans le catalogue actif de la plateforme avec recherche et pagination. Le serveur revérifie les associations à l’enregistrement. La saisie manuelle exige de confirmer l’avertissement : le nom n’est pas vérifié et peut accorder un accès lorsque le rôle sera introduit. Aucun rôle n’est créé. Les badges manuels restent signalés ; choisir un rôle connu vérifie l’association. Les rôles supprimés apparaissent inconnus. Les anciennes associations libres sont migrées une fois comme manuelles. Il s’agit d’une validation par nom entre stockages distincts, pas d’une clé étrangère ni d’un renommage automatique.
