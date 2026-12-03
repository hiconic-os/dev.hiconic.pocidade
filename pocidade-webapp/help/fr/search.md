<!-- help: search; revision: 5 -->
# Recherche d’artefacts

## Rechercher {#query}

Comme dans le résolveur, les filtres se trouvent à gauche et les résultats à droite. Faites glisser le séparateur pour redimensionner les panneaux. Masquez les commandes pour agrandir les résultats ; filtres et résultats sont conservés. Chaque panneau défile indépendamment.

Rechercher groupe, artefact ou version, éventuellement dans un dépôt. Les résultats respectent vos droits. Les proxys trouvent le cache et les dépôts locaux, pas tout l’amont inconnu.

## Sélection du dépôt {#repositories}

Les champs de dépôt proposent aussi la saisie avec des suggestions de noms. Tab ou Entrée complète un préfixe sans ambiguïté ; une page incomplète ne prouve jamais son unicité. Une sélection précise accepte uniquement les dépôts connus du type approprié. Le sélecteur permet toujours de filtrer et parcourir les longues listes. Le filtre de recherche accepte aussi des motifs libres.

Laissez le filtre vide pour rechercher dans tous les dépôts stockés. Saisissez un nom exact ou un motif du nom complet : * représente une séquence quelconque et ? un caractère. Le sélecteur voisin permet de choisir un dépôt Maven existant. Le dialogue filtre par fragment de nom ou motif et charge les pages au défilement. La sélection modifie le champ ; Rechercher applique le filtre. Échap ou Annuler conserve la valeur précédente. Les droits restent appliqués à chaque résultat et les vues conservent leurs restrictions de version.

## Règles de recherche enregistrées {#rules}

Choisissez une règle enregistrée dans le formulaire puis appliquez Rechercher. Le sélecteur commun permet aussi de créer ou modifier les règles ; sans règle retire ce filtre. La règle reste dans l’URL et lors du changement de vue. Elle porte sur les versions visibles déjà connues localement ; latest est calculé avant le texte et les filtres de coordonnées. Une règle locale choisit son propre dépôt. Les règles basées sur les vues exigent un dépôt précis. Les règles de recherche ne donnent aucun droit sur le contenu.

## Résultats {#results}

Choisir les artefacts groupés avec versions ou une ligne par version. Le défilement charge les pages suivantes. Un artefact sans version montre ses métadonnées ; une version ouvre ses fichiers. Les en-têtes changent le tri.

## Onglets de l’espace de travail {#tabs}

Le + près de la recherche Maven ouvre une recherche indépendante. Les liens d’artefacts et de résolution ouvrent d’autres onglets en conservant les résultats. Le séparateur ajuste résultats et détails sans faire défiler les onglets.

---

### Sujets associés

[Fichiers et métadonnées](parts.md) · [Résolution des dépendances](resolver.md)
