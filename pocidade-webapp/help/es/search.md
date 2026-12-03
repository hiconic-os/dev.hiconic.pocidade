<!-- help: search; revision: 5 -->
# Búsqueda de artefactos

## Buscar {#query}

Como en el resolvedor, los filtros están a la izquierda y los resultados a la derecha. Arrastra el separador para ajustar los paneles. Oculta los controles para ampliar los resultados; se conservan los filtros y resultados. Cada panel se desplaza de forma independiente.

Busca grupo, artefacto o versión, opcionalmente en un repositorio. Los resultados respetan permisos. Los proxy encuentran caché y subidas locales, no todo el origen desconocido.

## Selección de repositorio {#repositories}

Los campos de repositorio también permiten escribir con sugerencias. Tab o Intro completa un prefijo inequívoco; una página incompleta nunca demuestra unicidad. La selección concreta solo acepta repositorios conocidos del tipo adecuado. El selector sigue disponible para filtrar y recorrer listas largas. El filtro de búsqueda también admite patrones libres.

Deje el filtro vacío para buscar en todos los repositorios almacenados. Introduzca un nombre exacto o un patrón del nombre completo: * representa cualquier secuencia y ? un carácter. El selector adyacente permite elegir un repositorio Maven existente. El diálogo filtra por fragmento del nombre o patrón y carga páginas al desplazarse. La selección solo cambia el campo; Buscar aplica el filtro. Escape o Cancelar conserva el valor anterior. Los permisos se mantienen para cada resultado y las vistas conservan sus restricciones de versión.

## Reglas de búsqueda guardadas {#rules}

Elija una regla guardada en el formulario y aplique Buscar. El selector compartido también permite crear o editar reglas; sin regla elimina el filtro. La regla se conserva en la URL y al cambiar la vista. Usa versiones visibles ya conocidas localmente; latest se calcula antes del texto y los filtros de coordenadas. Una regla local elige su repositorio. Las reglas basadas en vistas requieren un repositorio concreto. Las reglas de búsqueda no conceden permisos sobre el contenido.

## Resultados {#results}

Elige artefactos agrupados con versiones o una fila por versión. El desplazamiento carga más páginas. Un artefacto sin versión muestra metadatos; abrir una versión lleva a archivos. Las cabeceras cambian el orden.

## Pestañas del espacio de trabajo {#tabs}

El + junto a búsqueda Maven abre otra búsqueda independiente. Enlaces de artefactos y resolución abren pestañas conservando resultados. El separador ajusta resultados y detalles sin desplazar las pestañas externas.

---

### Temas relacionados

[Archivos y metadatos](parts.md) · [Resolución de dependencias](resolver.md)
