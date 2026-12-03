<!-- help: selection-rules; revision: 2 -->
# Reglas de selección

## Gestión de reglas {#manage}

Gestione reglas con nombre en la pestaña. El diálogo de selección usa el mismo editor y permite crear reglas. Clave, nombre y descripción explican la regla. Guarde antes de elegir; cree una copia para una variante independiente.

## Ámbito de la regla {#scope}

Una regla es global o pertenece a un repositorio. Las locales referencian globales o reglas del mismo repositorio. Las globales referencian globales. El repositorio de evaluación se elige aparte. Para otro ámbito cree una copia.

## Expresión {#expressions}

Combine con and, or, not y paréntesis. Los campos son groupId, artifactId y version. Use is o matches para texto e in para versiones. groupId matches "foo.bar.*" selecciona subgrupos directos; "foo.bar.**" incluye niveles más profundos. Ambos excluyen foo.bar. latest("#.#~") elige la versión más reciente por intervalo menor y artefacto. latest("1.1~") y latest("[1.0,2.0)") usan intervalos concretos. Los patrones de calificadores aún no están definidos.

## Referencias de reglas {#references}

Use @name, @global/name o @repo/name. Se rechazan nombres ambiguos. Las referencias se vinculan a identidades estables y sobreviven a cambios de nombre. Se impiden ciclos y eliminación de reglas referenciadas. La pestaña de usos muestra referencias directas guardadas.

## Vista previa {#preview}

La vista previa evalúa versiones conocidas. Todos los operandos usan el mismo inventario; las condiciones de versión no cambian los ganadores de latest. requiredByViews confirma candidatos mediante repositoryview.yaml y puede descargar definiciones. Selecciona versiones conocidas coincidentes y referencias de definición. No es un inventario completo del origen ni una importación.

Los candidatos de `requiredByViews(artifactId matches "*-view" or artifactId matches "*-release", quality: "release")` se eligen independientemente del inventario completo. El descriptor confirma su naturaleza; la calidad admite `any`, `release` o `development`. Las definiciones y dependencias se evalúan sin los filtros normales de contenido. Después se combina el resultado con la regla externa, por ejemplo `groupId is "com.braintribe.gm" and (latest("#.#~") or requiredByViews(artifactId matches "*-release", quality: "release"))`. Se incluyen las últimas versiones de cada línea minor y las requeridas por los releases en el grupo elegido.

---

[Vista previa de limpieza](cleanup.md) · [Vistas de repositorio](views.md)

`requiredByViews(...)` incluye los propios artefactos de las vistas, sus definiciones transitivas y los descriptores parent/BOM necesarios para reconstruirlas, además de las versiones seleccionadas por sus filtros. No hace falta crear un repositorio de vista. Una regla de eliminación como `not requiredByViews(artifactId matches "*-release", quality: "release")` conserva esas vistas de publicación junto con su contenido. Las condiciones booleanas externas siguen aplicándose; la protección de marcas de publicación es una opción independiente.
