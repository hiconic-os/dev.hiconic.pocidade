<!-- help: security; revision: 1 -->
# Règles d’accès

## Évaluation des règles {#evaluation}

Les règles s’évaluent de haut en bas : globales, puis propres au dépôt. La dernière correspondante décide ; ni refus ni spécificité ne prime automatiquement. Sans correspondance, accès refusé. Réordonner par glissement ou flèches.

## Public {#audience}

Une règle peut citer plusieurs rôles ; un seul suffit. Tout le monde inclut les anonymes et permet navigation ou téléchargements publics. Les identifiants techniques des rôles ne sont pas traduits.

## Actions {#actions}

Sélectionner les opérations autorisées ou refusées et le contenu. Lecture et publication ont des droits distincts. Un endpoint Maven public n’ouvre pas l’administration. Les refus fournissent des motifs modélisés.

Les groupes sont évalués dans l’ordre, y compris les groupes imbriqués et références. Une règle non correspondante s’abstient. Une règle terminale correspondante arrête toute l’évaluation, y compris les règles globales et locales suivantes. Les conditions utilisent le langage commun avec comparaisons directes de coordonnées et parties ; `latest` et `requiredByViews` sont indisponibles. Le test d’accès explique les décisions avant l’enregistrement.

La lecture déléguée exige l’accord de la source pour le consommateur précis et son activation sur le delegate composite ou la base de vue. Elle concerne uniquement navigation et téléchargement, jamais publication, suppression ou administration. L’accord ne se propage pas automatiquement aux autres delegates.

**Bibliothèque et composition :** Les règles globales précèdent automatiquement celles du dépôt ; la bibliothèque ne contient que des définitions. Une portée vide signifie disponibilité partout, sans application automatique. Ajouter ouvre un seul dialogue avec une pile de pages et un fil de navigation. La sélection propose directement nouvelles règles, groupes, exemples et blocs enregistrés ensemble. Les blocs enregistrés insèrent des références ; les exemples, des copies indépendantes. Les nouvelles règles et groupes restent d’abord des brouillons locaux. Un groupe peut rouvrir la sélection dans le même dialogue. Le retour abandonne seulement les brouillons quittés après confirmation et préserve la page parente. Enregistrer une copie dans la bibliothèque crée un bloc réutilisable en laissant la règle locale indépendante. Tout autoriser permet aussi publication, suppression et gestion anonymes sans arrêter l’évaluation.

Le groupe ouvert est déjà le contexte de la page et n’apparaît pas comme racine supplémentaire. Cela vaut aussi pour les règles du dépôt. La liste commence par ses membres. Ajouter une règle vise toujours le groupe ouvert, indépendamment de la sélection. Pour ajouter dans un sous-groupe, ouvrez-le d’abord en modification.

---

### Sujets associés

[Filtres de contenu](filters.md) · [Dépôts](repositories.md) · [Dépannage](diagnostics.md)

Les rôles sont affichés sous forme de badges supprimables. Ajoutez un nom à la fois ; Entrée confirme et Échap annule. Les doublons sont fusionnés. Aucun catalogue officiel n’est vérifié : le nom doit correspondre à un rôle de l’utilisateur.
