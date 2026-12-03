<!-- help: selection-rules; revision: 2 -->
# Règles de sélection

## Gestion des règles {#manage}

Gérez les règles nommées dans l’onglet. Le dialogue de sélection utilise le même éditeur et permet de créer des règles. Clé, nom et description expliquent la règle. Enregistrez avant de choisir ; créez une copie pour une variante indépendante.

## Portée de la règle {#scope}

Une règle est globale ou appartient à un dépôt. Les règles locales référencent des règles globales ou du même dépôt. Les globales référencent des globales. Le dépôt d’évaluation est choisi séparément. Un autre périmètre nécessite une copie.

## Expression {#expressions}

Combinez avec and, or, not et des parenthèses. Champs : groupId, artifactId, version. Utilisez is ou matches pour le texte, in pour les versions. groupId matches "foo.bar.*" sélectionne les sous-groupes directs ; "foo.bar.**" inclut les niveaux suivants. foo.bar reste exclu. latest("#.#~") choisit la version la plus récente par intervalle mineur et artefact. latest("1.1~") et latest("[1.0,2.0)") utilisent des intervalles concrets. Les motifs de qualificateurs ne sont pas encore définis.

## Références de règles {#references}

Utilisez @name, @global/name ou @repo/name. Les noms ambigus sont refusés. Les références sont liées à des identités stables et survivent au renommage. Les cycles et la suppression des règles référencées sont interdits. L’onglet des utilisations montre les références directes enregistrées.

## Aperçu {#preview}

L’aperçu évalue les versions déjà connues. Tous les opérandes utilisent le même inventaire ; les conditions de version ne changent pas les gagnants de latest. requiredByViews confirme les candidats par repositoryview.yaml et peut récupérer les définitions. Les versions connues correspondantes et les références de définition sont sélectionnées. Ce n’est ni un inventaire complet de l’amont ni un import.

Les candidats de `requiredByViews(artifactId matches "*-view" or artifactId matches "*-release", quality: "release")` sont choisis indépendamment dans l’inventaire complet. Le descripteur confirme la nature ; la qualité accepte `any`, `release` ou `development`. Les définitions et dépendances des vues sont évaluées sans les filtres habituels de contenu. Le résultat est ensuite combiné à la règle externe, par exemple `groupId is "com.braintribe.gm" and (latest("#.#~") or requiredByViews(artifactId matches "*-release", quality: "release"))`. Cela retient la dernière version de chaque ligne mineure et les versions requises par les releases, dans le groupe choisi.

---

[Aperçu du nettoyage](cleanup.md) · [Vues de dépôt](views.md)

`requiredByViews(...)` inclut les artefacts des vues elles-mêmes, leurs définitions transitives et les descripteurs parent/BOM nécessaires à leur reconstruction, ainsi que les versions sélectionnées par leurs filtres. Il n’est pas nécessaire de créer un dépôt de vue. Une règle de suppression telle que `not requiredByViews(artifactId matches "*-release", quality: "release")` conserve ces vues de publication avec leur contenu. Les conditions booléennes externes restent applicables ; la protection des marqueurs de publication est un réglage distinct.
