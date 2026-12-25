<!-- help: operations; revision: 12 -->
# Opérations des dépôts

## Synchronisation {#sync}

La synchronisation exige la réflexion des artefacts et fichiers amont. Les données sont vérifiées avec les hachages d’inventaire ou HTTP, sinon un fichier checksum. Les checksums sont virtuels ; les signatures restent de vrais fichiers. Au plus cinq fichiers sont transférés simultanément. L’inventaire GitHub utilise des pages GraphQL persistées avec compteurs.

## Reprise {#takeover}

Dirigez les publications vers Pocidade et arrêtez celles en amont avant la reprise. Inventaire complet et vérification finale sont nécessaires. Le dépôt devient natif en conservant nom, URL, droits et contenu. Une programmation incompatible est désactivée.

## Contrôle des opérations {#control}

Ouvrez une opération depuis le dépôt ou le moniteur global. Son onglet affiche les paramètres immuables, l’activité, la sélection et le diagnostic. Le journal conserve étapes, compteurs, progression et causes modélisées. Pause préserve les points de reprise ; annuler arrête le travail nouveau et termine le nettoyage nécessaire. Des leases en base permettent la reprise entre redémarrages et répliques. Une nouvelle exécution avec les mêmes paramètres est modifiable. Supprimer l’historique ne supprime pas le contenu.

Une opération interrompue reprend la même étape au point de contrôle. Sélection, listes de parties et transferts vérifiés sont conservés ; les pages GitHub enregistrées sont restaurées localement sans nouvelle analyse distante. Avant la reprise montre les segments précédents de cette même opération. Une pause manuelle reste active. Exécuter à nouveau ouvre une nouvelle exécution modifiable avec les mêmes paramètres. Dans une fenêtre étroite, alternez paramètres et progression.

## Suppression par règles {#delete}

La suppression agit sur le stockage local natif ou proxy, sans supprimer implicitement des delegates composite ou bases view. Elle calcule une sélection paginée puis attend la confirmation manuelle. Les droits sont vérifiés pour chaque version et fichier. Un contenu modifié arrête l’exécution. Les enregistrements sont supprimés par lots puis les données non référencées libérées ; les données partagées restent. Un proxy peut télécharger à nouveau. Une suppression programmée explicitement activée n’attend pas de confirmation interactive.

La sélection enregistrée apparaît dans un tableau compact avec filtre et défilement infini. Les liens ouvrent les détails normaux de l’artifact. Le point d’interrogation ouvre les motifs et la règle dans un dialogue séparé, sans développer toutes les lignes. Consulter, filtrer et paginer ne recalcule pas la sélection de suppression.


Le nettoyage amont possède son propre onglet sur le dépôt proxy. Il supprime des versions distantes et conserve le cache local. Configurez des identifiants administratifs distincts : ceux de lecture ne servent jamais aux suppressions. Le droit `deleteUpstream` est aussi requis pour chaque version sélectionnée. La règle sélectionne ce qu’il faut SUPPRIMER ; exprimez la protection par exclusion, par exemple `groupId is "com.example" and not latest("#.#~")`. La famille du propre artifact-index est toujours exclue.

Une exécution manuelle fige la sélection et attend une confirmation. La reprise conserve cette sélection. GitHub utilise le catalogue GraphQL complet et des identifiants REST stables. Pocidade délègue des sélections exactes limitées à des opérations distantes idempotentes. Maven générique exige un artifact-index déclaré complet et HTTP DELETE sur le répertoire d’une version ; les modifications des métadonnées exigent des ETag forts et des écritures conditionnelles. Une capacité absente produit une erreur, sans tenter une autre suppression.

La maintenance des métadonnées est groupée par artefact. GitHub et Pocidade gèrent leurs métadonnées Maven ; Maven générique nécessite la correction des listes de versions et fichiers de sommes de contrôle. Un artifact-index configuré reçoit des entrées de suppression. Les réparations en attente sont persistées et empêchent de supprimer l’historique ou de lancer une autre opération sur le dépôt avant une reprise réussie. L’annulation arrête les nouvelles suppressions et termine les corrections nécessaires ; pause et arrêt préservent la continuation. Suppression locale et nettoyage amont ont des planifications distinctes. Les exécutions automatiques ne nécessitent aucune confirmation interactive.

## Organisation de l’espace de travail {#workspace}

Gérer ouvre un onglet principal indépendant par dépôt, avec configuration, droits, synchronisation et suppression. Les sections contiennent règle, programmation et liste d’exécutions. Exécuter ouvre la page concrète et démarre ; la suppression manuelle attend encore confirmation après sélection. Une exécution ponctuelle commence par la saisie sans changer les réglages. Une règle vide sélectionne tout le contenu correspondant. Opérations est le moniteur global. Maven et NPM ont des sections distinctes, sans Overview supplémentaire.

## Programmation et historique {#schedule}

La règle choisit le contenu, la programmation le moment, l’opération une exécution. Le dialogue propose intervalles, heures quotidiennes et jours hebdomadaires avec fuseau IANA. Désactiver conserve les réglages. Les échéances manquées donnent au plus un rattrapage ; un travail inachevé reporte le départ. Le changement d’heure ne double pas les exécutions. Création et avancement sont atomiques entre répliques. Les rôles du demandeur sont délégués ; les droits actuels sont contrôlés.

Les opérations manuelles restent jusqu’à suppression explicite. Les automatiques copient leurs délais à la création : 30 jours pour réussite, 90 pour échec, 30 pour annulation. Le délai débute à la fin ; les modifications ne sont pas rétroactives. Conserver l’historique empêche l’expiration. Les travaux actifs, en pause ou avec nettoyage en attente ne sont jamais supprimés automatiquement. La purge par lots concerne uniquement historique et points de reprise.

[Rules](selection-rules.md) · [Parts](parts.md)


Pour la suppression locale dans un dépôt Maven natif, les paramètres de planification permettent aussi de choisir une politique de nettoyage enregistrée pour ce dépôt. La règle sélectionne les candidats ; la politique protège les dernières versions, les marqueurs de publication et les vues configurées. L’exécution immédiate utilise les deux réglages ; une suppression ponctuelle commence indépendamment. Chaque exécution planifiée fige la politique actuelle et réévalue ses sources de protection sans confirmation interactive. Une politique absente ou une vue requise non résolue arrête le nettoyage. Une politique référencée ne peut être supprimée ni changer de dépôt cible avant son retrait de la planification. Les opérations existantes conservent leurs instantanés. Une planification défectueuse peut toujours être désactivée.

## Import de dépendances {#dependency-import}

Choisissez la source (y compris composite), une cible avec stockage et les coordonnées terminales. Remote accède à l’amont sans stockage local ; les nouveaux Remote sont réservés aux administrateurs. L’import utilise un parcours de téléchargement fixe comme Jinni, sans réduction des conflits classpath. Par défaut runtime inclut compile et runtime, sans dépendances facultatives. compile ajoute provided ; test inclut compile et test. Les scopes sélectionnés se combinent. Parents, BOM importés et relocalisations restent inclus, évitant les parcours illimités dans les intégrations de test ou facultatives. L’inventaire inclut les noms standards et libres ; des listes de parties vides découvrent toutes les parties disponibles.

Le processus résout une fois et sauvegarde une analyse modélisée compressée, les versions concrètes, les hash POM et le manifeste des parties. Les onglets sont Terminals, Solutions, Licences et Identifications des parties. Clashes, Unresolved et Incomplete n’apparaissent qu’avec des entrées. Les utilisateurs d’une licence ou partie s’ouvrent dans un onglet d’artefacts. Les liens ouvrent la source avant achèvement, puis la cible. Badges et filtres limitent l’affichage ; Activité conserve le journal séparé.

Avant confirmation, les cases d’artefacts et Exclure le sous-arbre réduisent l’import. Le sous-arbre suit dépendances, parents et imports ; des dépendances partagées peuvent donc être exclues. Un avertissement signale cette possible incomplétude. Un type tel que :jar.sigstore.json peut être exclu pour tous les artefacts. Les POM restent pour les artefacts sélectionnés. Réinitialiser la sélection rétablit tout. Les modifications sont immédiatement enregistrées avec contrôle de révision, sans résoudre à nouveau les plages. La confirmation verrouille la sélection. Les badges montrent les fichiers déjà présents par rapport aux fichiers prévus à la préparation ; le transfert vérifie de nouveau leur présence.

Les catégories distinguent permissive, copyleft, restreinte, propriétaire, inconnue et absente. La déclaration POM héritée la plus proche garde sa provenance ; plusieurs licences n’impliquent pas AND ou OR. Les attentes demandent vérification, open source ou licence permissive ; les doutes nécessitent un accord, pas une interdiction définitive. Ce n’est pas une approbation juridique. Les absences conservent résultats accessibles et Reasons. Les fichiers existants sont ignorés ; conflits de hash et corruption restent des erreurs. Jusqu’à cinq parties sont transférées en parallèle avec vérification. La reprise conserve fichiers, versions et sélection. Supprimer l’historique retire les ressources d’analyse et manifestes propres, jamais les artefacts importés.


Le diagnostic des transferts se trouve dans l’onglet Diagnostic : temps agrégés, statuts HTTP et sources des sommes de contrôle. Les temps parallèles et imbriqués se chevauchent. Les versions vides restent signalées dans la sélection ; le préchargement continue, mais la reprise reste bloquée jusqu’à résolution.
