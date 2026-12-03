<!-- help: filters; revision: 2 -->
# Filtro de artefactos

## Coincidencia de coordenadas {#coordinates}

El filtro limita la responsabilidad de una fuente proxy o remota. No restringe las cargas ni concede permisos. Los repositorios nativos conocen su contenido. Vacío significa responsabilidad sin restricciones.

## Grupos de filtros {#groups}

Use el lenguaje compartido: comparaciones de coordenadas, and, or, not y referencias @regla. Las referencias se fijan al guardar. latest y requiredByViews no están permitidos aquí.

## Ejemplos {#examples}

groupId matches "com.aspose.**" selecciona subgrupos; groupId is "com.aspose" incluye la raíz. version in "[1.0,2.0)" restringe versiones. Las coordenadas desconocidas permanecen indeterminadas.

---

[←](start.md) · [↔](repositories.md)
