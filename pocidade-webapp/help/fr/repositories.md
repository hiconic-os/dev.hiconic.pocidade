<!-- help: repositories; revision: 4 -->
# Dépôts

## Types de dépôts {#types}

Les dépôts natifs stockent les fichiers. Les proxys acceptent aussi les dépôts et récupèrent les fichiers manquants. Les composites délèguent dans l’ordre ; les vues limitent une base. L’imbrication est permise, sans cycles.

## Configuration {#configure}

Choisir un nom stable, le type puis enregistrer. Configuration et droits ont des onglets distincts. Le bouton d’enregistrement reste hors du défilement. Les identifiants amont sont gérés séparément et enregistrés immédiatement.

**Utiliser le cache de fichiers local** conserve les contenus sur chaque réplique, indépendamment du stockage. Le réglage appartient au dépôt physique propriétaire ; les composites et vues utilisent ce réglage. Enregistrez les modifications du dépôt. La capacité, le répertoire et les accès simultanés sont configurés dans l’application. Les contenus sont vérifiés avant leur mise en cache ; les fichiers complets peuvent survivre à un redémarrage. Sans cache, les données proviennent directement du stockage avec la même limite d’accès.

Le cache compte les succès et les absences dans des statistiques limitées en mémoire, dont le poids diminue avec le temps. Un premier accès n’est pas conservé. Les contenus réutilisés peuvent être écrits pendant le téléchargement, sans copie complète préalable. Le remplacement exige un bénéfice nettement supérieur. Les téléchargements actifs et écritures réservées comptent dans le budget. Sans place ou en cas d’erreur du cache, la livraison continue depuis le stockage. Les requêtes de plage restent partielles.

## Supprimer {#delete}

La suppression exige un dépôt vide sans références d’autres dépôts. Un refus apparaît en notification avec son motif détaillé dans le journal. Cet écran ne propose pas de nettoyage automatique planifié.

Créez un dépôt depuis l’action de l’onglet Dépôts. **Gérer** ouvre configuration, accès et synchronisation. L’état d’enregistrement concerne configuration et accès ; identifiants et règle de synchronisation sont enregistrés immédiatement et séparément. Fermer un formulaire inchangé ne demande aucune confirmation ; abandonner des modifications en demande une.

---

### Sujets associés

[Dépôts proxy](proxy.md) · [Dépôts composites](composite.md) · [Règles d’accès](security.md)

## Caches mémoire {#caches}

Les caches conservent les structures des dépôts et les documents analysés ; le stockage persistant reste la référence. Le chargement à la demande est utilisé par défaut. Les administrateurs peuvent vider un dépôt avec ses délégués ou tous les dépôts. L’option des répliques avertit les autres instances. Les documents analysés partagés concernent tous les dépôts et ne sont supprimés que sur demande. Après une purge manuelle, les contextes de résolution reconstruisent leur état local. Le préchargement peut être désactivé, structurel ou complet, avec une capacité limitée.
