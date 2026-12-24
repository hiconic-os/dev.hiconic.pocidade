<!-- help: security; revision: 1 -->
# Règles d’accès

## Évaluation des règles {#evaluation}

Les règles s’évaluent de haut en bas : globales, puis propres au dépôt. La dernière correspondante décide ; ni refus ni spécificité ne prime automatiquement. Sans correspondance, accès refusé. Réordonner par glissement ou flèches.

## Public {#audience}

Une règle peut citer plusieurs rôles ; un seul suffit. Tout le monde inclut les anonymes et permet navigation ou téléchargements publics. Les identifiants techniques des rôles ne sont pas traduits.

## Actions {#actions}

Sélectionner les opérations autorisées ou refusées et le contenu. Lecture et publication ont des droits distincts. Un endpoint Maven public n’ouvre pas l’administration. Les refus fournissent des motifs modélisés.

Les séquences sont évaluées dans l’ordre, y compris les séquences imbriquées et références. Une règle sans correspondance ne décide pas. La dernière règle correspondante prévaut, sauf si une règle terminale arrête toute l’évaluation. Les politiques nommées peuvent être référencées ou copiées ; les références internes sont conservées. Les modèles sont des points de départ modifiables, pas des données synchronisées. Les conditions utilisent le langage de sélection commun pour coordonnées et parties. `latest` et `requiredByViews` sont indisponibles pour les droits. Testez les décisions avant l’enregistrement.

La lecture déléguée exige l’accord de la source pour le consommateur précis et son activation sur le delegate composite ou la base de vue. Elle concerne uniquement navigation et téléchargement, jamais publication, suppression ou administration. L’accord ne se propage pas automatiquement aux autres delegates.

---

### Sujets associés

[Filtres de contenu](filters.md) · [Dépôts](repositories.md) · [Dépannage](diagnostics.md)
