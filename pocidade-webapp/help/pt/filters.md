<!-- help: filters; revision: 2 -->
# Filtro de artefatos

## Correspondência de coordenadas {#coordinates}

O filtro restringe a responsabilidade de uma fonte proxy ou remota. Não restringe uploads nem concede permissões. Repositórios nativos conhecem seu conteúdo. Vazio significa responsabilidade irrestrita.

## Grupos de filtros {#groups}

Use a linguagem compartilhada: comparações de coordenadas, and, or, not e referências @regra. Referências são congeladas ao salvar. latest e requiredByViews não são permitidos aqui.

## Exemplos {#examples}

groupId matches "com.aspose.**" seleciona subgrupos; groupId is "com.aspose" inclui a raiz. version in "[1.0,2.0)" restringe versões. Coordenadas desconhecidas permanecem indeterminadas.

---

[←](start.md) · [↔](repositories.md)
