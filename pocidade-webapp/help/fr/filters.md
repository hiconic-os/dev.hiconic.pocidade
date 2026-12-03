<!-- help: filters; revision: 2 -->
# Filtre d’artifacts

## Correspondance des coordonnées {#coordinates}

Le filtre limite la compétence d’une source proxy ou distante. Il ne limite pas les dépôts de fichiers et n’accorde aucun droit. Les dépôts natifs connaissent leur contenu. Vide signifie une compétence sans restriction.

## Groupes de filtres {#groups}

Utilisez le langage commun : comparaisons de coordonnées, and, or, not et références @règle. Les références sont figées à l’enregistrement. latest et requiredByViews ne sont pas autorisés ici.

## Exemples {#examples}

groupId matches "com.aspose.**" sélectionne les sous-groupes ; groupId is "com.aspose" inclut la racine. version in "[1.0,2.0)" limite les versions. Les coordonnées inconnues restent indéterminées.

---

[←](start.md) · [↔](repositories.md)
