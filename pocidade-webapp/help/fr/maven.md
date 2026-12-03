<!-- help: maven; revision: 1 -->
# Accès HTTP Maven

## URL des dépôts {#urls}

La racine Maven est normalement `/maven/<repository>/`, configurable au déploiement. Le lien Parcourir donne l’URL réelle. L’API administrative est séparée à `/api/v1/pocidade` ; la webapp utilise Web-RPC.

## Navigation dans les répertoires {#browsing}

Les répertoires proposent HTML et coordonnées cliquables. Demander JSON ou YAML via Accept, ou `?accept=application/json`. `?action=help` décrit paramètres et méthodes. Les archives utilisent `action=archive` ; le clic normal télécharge.

## Téléchargements et publication {#downloads}

GET télécharge, HEAD renvoie les en-têtes, PUT publie dans les dépôts natifs ou proxy inscriptibles et OPTIONS liste les méthodes. POST et DELETE renvoient 405 ; supprimer via l’API administrative. Les téléchargements incluent sommes et cache disponibles. Les métadonnées ont une fraîcheur plus courte que les fichiers immuables.

Les téléchargements annoncent `Accept-Ranges: bytes`. GET accepte un seul intervalle : `Range: bytes=0-1023`, `bytes=1024-` ou `bytes=-1024`. Le succès renvoie 206 avec Content-Range et Content-Length ; un intervalle impossible renvoie 416, `Content-Range: bytes */size` et une Reason InvalidArgument. HEAD ignore Range. If-Range accepte un ETag fort correspondant ; sinon le fichier complet est renvoyé avec 200. Les dates ne valent que pour les fichiers immuables. Unités inconnues et intervalles multiples donnent une réponse complète. Les checksums décrivent le fichier entier. Un proxy sans cache télécharge et vérifie d’abord le fichier entier. Exemples curl : `/maven/?action=help`.

---

### Sujets associés

[Dépôts](repositories.md) · [Fichiers et métadonnées](parts.md) · [Règles d’accès](security.md)
