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

**Où gérer les accès ?** Les règles globales s’appliquent automatiquement avant celles de chaque dépôt. La bibliothèque contient seulement des blocs réutilisables : les enregistrer n’active aucun droit. Sans dépôt défini, un bloc est disponible partout ; sinon, uniquement dans ce dépôt. Les références restent liées ; les copies sont indépendantes. Les groupes nommés conservent l’ordre d’évaluation ; un groupe vide est sans effet. Le modèle « Tout autoriser » permet aussi de publier, supprimer et gérer anonymement. Il ne termine pas l’évaluation : des règles ultérieures peuvent le remplacer. Publier comprend le téléversement des parties d’artefacts.

La bibliothèque distingue **Blocs enregistrés** et **Exemples fournis** selon leur utilisation, pas leur stockage. Les règles individuelles et groupes enregistrés peuvent être référencés ou copiés ; les exemples servent de base aux copies. Le sélecteur présente d’abord un aperçu non modifiable. Nouvelle règle et Nouveau groupe ouvrent des éditeurs différents. Une règle individuelle possède son formulaire sans groupe artificiel. Modifier une règle enfant ouvre un autre niveau : Appliquer transmet les modifications au brouillon du groupe, Annuler les abandonne. Adapter la copie ne modifie pas le bloc enregistré. Une copie non enregistrée ne peut pas être référencée.

---

### Sujets associés

[Filtres de contenu](filters.md) · [Dépôts](repositories.md) · [Dépannage](diagnostics.md)
