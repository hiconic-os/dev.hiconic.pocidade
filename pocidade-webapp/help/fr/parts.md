<!-- help: parts; revision: 1 -->
# Fichiers et métadonnées

## Fichiers {#files}

Une version liste ses parties en tableau ; l’ordre naturel place le POM en premier. Classificateur et type représentent aussi les noms non conformes, distingués visuellement. Sélectionner une ligne affiche les détails. Les liens ordinaires téléchargent.

## Aperçu {#preview}

Les aperçus incluent XML coloré. ZIP et JAR listent leurs entrées, consultables si textuelles ou téléchargeables individuellement. Les entrées binaires exigent un téléchargement. Les grands aperçus et inventaires peuvent être tronqués avec indication.

## Sommes de contrôle {#checksums}

Les sommes sont dans les détails. Les fichiers MD5, SHA-1, SHA-256 et SHA-512 sont générés depuis les empreintes stockées, sans duplication. Les sommes déposées vérifient le contenu de base. Les signatures `.asc` restent indépendantes.

## Métadonnées Maven {#metadata}

Sélectionner un artefact sans version pour son premier `maven-metadata.xml`. Les métadonnées de version sont parmi ses fichiers. Pocidade maintient les métadonnées et intègre les dépôts ; les composites fusionnent les délégués. Elles sont mutables et leur cache diffère des parties immuables.

---

### Sujets associés

[Recherche d’artefacts](search.md) · [Accès HTTP Maven](maven.md) · [Résolution des dépendances](resolver.md)
