<!-- help: cleanup; revision: 1 -->
# Aperçu du nettoyage

## Règles de nettoyage {#rules}

Enregistrez une règle nommée pour un dépôt Maven natif. Les champs groupe et artefact utilisent des expressions régulières sur tout le champ ; un champ vide inclut toutes les valeurs. La plage de versions limite les candidats. La protection de la version la plus récente examine chaque lignée majeure ou mineure, y compris hors de cette plage. L’ancienneté minimale utilise le téléversement connu le plus récent des parties. Les publications incomplètes et les marqueurs sélectionnés restent protégés.

## Sources de protection {#sources}

Les vues liées sont découvertes par le graphe des dépôts. Choisissez publication, développement ou toutes les qualités ; les vues sans qualité déclarée restent incluses par prudence. Les dépôts sélectionnés explicitement ajoutent une protection. Les artefacts de vues historiques peuvent être définis avec base, dépendances, qualité et correspondances sans créer un autre point d’accès. Les vues requises sont résolues à nouveau. Définitions, verrous et filtres effectifs protègent les versions physiques. Un échec rend indéterminées les versions autrement non protégées.

## Résultats {#results}

Aperçu uniquement : aucun artefact ni fichier n’est supprimé. Chaque exécution ouvre un onglet et enregistre un instantané immuable avec la règle et les motifs de protection. Filtrez par décision ou coordonnées, triez et chargez les pages suivantes. Sélectionnez une ligne pour les explications ; les liens ouvrent les onglets habituels des artefacts. La taille référencée n’est pas l’espace libérable, car les contenus peuvent être partagés. La lecture est paginée et un aperçu accepte au plus 10 000 versions sélectionnées. Affinez la règle pour les volumes supérieurs. Planification et suppression ne sont pas encore disponibles.

---

[Vues de dépôt](views.md) · [Dépôts](repositories.md)
