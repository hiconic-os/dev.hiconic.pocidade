<!-- help: security; revision: 1 -->
# Règles d’accès

## Évaluation des règles {#evaluation}

Les règles s’évaluent de haut en bas : globales, puis propres au dépôt. La dernière correspondante décide ; ni refus ni spécificité ne prime automatiquement. Sans correspondance, accès refusé. Réordonner par glissement ou flèches.

## Public {#audience}

Une règle peut citer plusieurs rôles ; un seul suffit. Tout le monde inclut les anonymes et permet navigation ou téléchargements publics. Les identifiants techniques des rôles ne sont pas traduits.

## Actions {#actions}

Sélectionner les opérations autorisées ou refusées et le contenu. Lecture et publication ont des droits distincts. Un endpoint Maven public n’ouvre pas l’administration. Les refus fournissent des motifs modélisés.

---

### Sujets associés

[Filtres de contenu](filters.md) · [Dépôts](repositories.md) · [Dépannage](diagnostics.md)
