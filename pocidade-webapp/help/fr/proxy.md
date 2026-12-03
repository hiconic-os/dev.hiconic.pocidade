<!-- help: proxy; revision: 4 -->
# Dépôts proxy

## URL amont {#upstream}

Saisir l’URL racine Maven, pas celle d’un artefact. Les fichiers manquants sont récupérés et mis en cache à la demande. La recherche voit le cache et les dépôts locaux, pas tous les fichiers amont inconnus.

Choisissez **Accès à la source** indépendamment de la source des modifications. **Maven HTTP** utilise l’accès Maven standard. **GitHub Packages** active la consultation du catalogue par l’API GitHub ; propriétaire et dépôt doivent correspondre à l’URL Maven. **Pocidade API** exige le point d’accès API et le nom du dépôt. La source des modifications définit l’actualisation, pas les API disponibles. Les configurations existantes sont migrées ; à la création d’un proxy, une URL GitHub suggère le type d’accès correspondant.

## Identifiants en amont {#credentials}

À la création d’un proxy, vous pouvez activer les identifiants et fournir un utilisateur et un mot de passe ou jeton. Un seul enregistrement crée atomiquement le dépôt et ses identifiants. L’API ne renvoie jamais les mots de passe. Pour un proxy existant, utilisez le dialogue confidentiel séparé ; un remplacement vide conserve le secret. Lors de la conversion d’un dépôt natif existant, enregistrez d’abord sa nouvelle nature.

## Source des modifications {#freshness}

L’accès Pocidade utilise automatiquement son API de curseur. Les autres sources utilisent artifact-index ou des fenêtres de fraîcheur. Un index partiel signale des changements sans exclure les entrées absentes. Les métadonnées scellées ne sont pas rafraîchies normalement.

Un artifact-index complet détermine automatiquement les artefacts pris en charge : ceux qui en sont absents ne sont pas demandés à cette source. Les publications locales restent disponibles. Signalez un index partiel comme limité aux modifications : il ne doit pas exclure les artefacts inconnus. Des filtres explicites peuvent limiter davantage cette prise en charge.

---

### Sujets associés

[Synchronisation et reprise](operations.md) · [Filtres de contenu](filters.md) · [Accès HTTP Maven](maven.md)
