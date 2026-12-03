<!-- help: diagnostics; revision: 2 -->
# Dépannage

## Notifications et motifs {#reasons}

Les échecs créent des notifications. Le journal affiche les 100 dernières de cette visite avec les motifs techniques. L’absence d’identifiants ou de droits administratifs conduit à la connexion sans exposer l’application.

Les erreurs connues reçoivent un message clair ou un traitement adapté : des identifiants expirés conduisent à la connexion, les erreurs de syntaxe des règles restent dans l’éditeur. Une erreur inconnue affiche d’abord son premier message. Ouvrez les détails techniques pour voir les types et l’arbre complet des causes. Cela concerne requêtes, opérations et nœuds de résolution.

## Rétablissement {#recovery}

En cas de conflit de révision, recharger avant de réessayer pour préserver les autres modifications. Pour une opération échouée, corriger puis reprendre. Après changement d’amont ou de restrictions, démarrer un nouveau travail ; le cache reste réutilisable.

## Inspection {#inspection}

API Explorer expose les requêtes modélisées pour expérimentation. Explorer permet aux administrateurs autorisés d’inspecter les données. Utiliser `?action=help` sur Maven pour les contrôles HTTP et le résolveur pour analyser les dépendances.

---

### Sujets associés

[Synchronisation et reprise](operations.md) · [Règles d’accès](security.md) · [Fichiers et métadonnées](parts.md)
