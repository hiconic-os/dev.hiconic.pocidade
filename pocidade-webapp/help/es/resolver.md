<!-- help: resolver; revision: 13 -->
# Resolución de dependencias

## Entradas {#inputs}

Elige repositorio, recorrido y ámbito. Las dependencias iniciales usan `groupId:artifactId#version`, con rangos. Ctrl+Espacio propone coordenadas conocidas; flechas e Intro seleccionan. Classpath resuelve para la ruta de clases; el grafo transitivo amplía el análisis.

Tab completa las coordenadas hasta el prefijo común más largo de los resultados conocidos. Si persiste la ambigüedad, las sugerencias siguen abiertas; flechas y Entrar eligen un resultado. Un resultado único se completa entero. Una lista truncada no demuestra unicidad. Abrir o cerrar una rama conserva las filas y el desplazamiento; solo se crean las nuevas filas visibles.

Durante la resolución, el panel actual queda protegido contra clics y cambios por teclado. El indicador aparece después de un segundo; las solicitudes rápidas no hacen parpadear la máscara.

La resolución se ejecuta en segundo plano. Tras una breve espera, el panel muestra la fase, el número de dependencias resueltas y la actividad actual. Cancelar resolución solicita la parada; el estado de cancelación permanece hasta finalizar la limpieza. Las demás pestañas siguen disponibles. Las pestañas ocultas pausan las consultas de estado y las reanudan al seleccionarlas. El enlace identifica la ejecución sin revelar la dirección del servidor.

El grafo se obtiene al finalizar. Tras decodificarlo en el navegador, se libera la copia del servidor. Si falla la transferencia o confirmación, las consultas autenticadas renuevan una breve retención por inactividad. Un resultado abandonado caduca automáticamente, normalmente tras 60 segundos. Reinicio, caducidad o liberación requieren una nueva resolución; el repositorio y las dependencias iniciales permanecen en el enlace. La API síncrona sigue disponible.

Cada pestaña del resolvedor tiene su propio scope de actualidad del repositorio. La primera resolución lo abre; las siguientes lo reutilizan incluso con otros terminales u opciones. **Actualizar estado del repositorio** abre un scope nuevo y resuelve de nuevo con las entradas actuales. Cambiar de repositorio descarta el scope de la pestaña. Las otras pestañas son independientes; las subpestañas de análisis usan el grafo cargado. La hora indica cuándo se adquirió el estado. Es un contexto de actualidad/cache, no una instantánea inmutable de la base.

La duración del scope se separa de la actualidad del repositorio. Mientras esta pestaña y la página del navegador estén visibles, los heartbeats renuevan su validez antes de caducar, normalmente tras cinco minutos. La renovación no actualiza metadatos, hora de adquisición ni caché compilada. Las pestañas ocultas pausan los heartbeats. Si el scope caduca o deja de ser válido, la siguiente resolución abre uno nuevo automáticamente; no se bloquea la acción. Un scope rechazado por el servidor se reintenta una vez con uno nuevo. **Actualizar estado del repositorio** sigue forzando una actualización inmediata y nueva resolución.

La edad se mide desde la última actualización real: verde antes de un minuto, amarillo desde uno, naranja desde cinco y rojo desde quince. También se muestra como texto. Los heartbeats no reinician esa edad. Los colores indican edad, no una instantánea ni una garantía de que otros clientes no hayan modificado datos.

La compleción de coordenadas ahora trabaja por etapas estructurales. Escriba `com` y pulse Tab para ampliar el prefijo común de los grupos; elija un grupo terminado en `:` para pasar a sus artifacts. Las propuestas de artifacts terminan en `#`; después se ofrecen versiones. También se admite un fragmento de nombre sin grupo. Tab completa hasta la siguiente ambigüedad sin elegir arbitrariamente. Las flechas y Enter o un clic seleccionan explícitamente. Tab cruza `:` y `#` automáticamente y continúa por todos los niveles sin ambigüedad. Se detiene solo donde los candidatos difieren, incluso dentro de un nombre o versión. Una sola coordenada completa se rellena íntegramente. Ctrl+Espacio lista grupos incluso en un campo vacío. Escape cierra las propuestas; después Tab puede mover el foco normalmente. Solo se sugieren contenidos conocidos y autorizados, no todo el catálogo upstream. El prefijo común considera todos los candidatos visibles aunque el popup muestre solo doce.

Los campos estrechos mantienen visibles artifact y versión fuera de la edición. La coordenada completa sigue siendo el valor real y el tooltip; seleccionar y copiar conserva todo el texto. Al editar, Inicio, Fin y el desplazamiento horizontal funcionan normalmente. La compleción coloca el cursor tras el texto insertado. También se admite un fragmento de nombre sin grupo, pero las ambigüedades deben limitarse o seleccionarse explícitamente.

El título y la ayuda están en el panel de controles con borde discreto. Arrastre el divisor entre controles y resultados o use Izquierda/Derecha, Inicio y Fin con el foco en él. Se recuerda el ancho. Formulario, historial y árbol conservan sus áreas de desplazamiento.

La acción de información junto al nodo abre sus detalles en un diálogo. Escape o Cerrar vuelve al árbol; seleccionar una fila no abre los detalles. El panel de progreso conserva su espacio en los controles. El separador entre el menú principal y el área de trabajo también permite ajustes con ratón o teclado y recuerda su anchura.

El icono de panel junto al título oculta los controles y el historial para dar toda la anchura al grafo. El icono de la cabecera del resultado los restaura. Entradas, anchura, progreso y ramas abiertas se conservan sin ejecutar otra resolución.

## Opciones del grafo {#graph}

Los badges activan por separado dependencias, dependientes, padres e importaciones. Los dos últimos suelen estar desactivados. Los dependientes vienen del resultado cargado, no de todo el servidor. Una pestaña de nodo cambia el inicio sin resolver de nuevo.

## Opciones de visualización {#display}

La columna de dependencia, groupId y scope están desactivados de forma predeterminada. Activa estos detalles cuando los necesites. Los grupos siguen apareciendo automáticamente para distinguir identidades o explicar una reubicación.

La columna artefacto muestra la solución; la opcional dependencia muestra versión pedida y diferencias de identidad. groupId puede ocultarse salvo para distinguir. Cambiar visualización conserva expansión; quitar tipos de enlace repliega al inicio.

## Filtro de resolución {#filter}

Cada análisis con varias entradas iniciales tiene su propio filtro local, incluidos terminales, resultados y conflictos. Una vista con una sola raíz no necesita filtro de lista. El contador muestra raíces coincidentes / total; las relaciones expandidas siguen completas. Cada pestaña conserva su consulta. La línea de metadatos muestra segundos, luego minutos, la hora después de una hora y fecha y hora después de un día. El color indica la edad desde la última actualización real; el instante exacto aparece en el tooltip.

- Texto sencillo, como `core`, busca en groupId, artifactId y versión sin distinguir mayúsculas.
- Las abreviaturas CamelCase coinciden con segmentos del nombre: `GCA` encuentra `gm-core-api`; `RMo` encuentra `resource-model`. Cada mayúscula inicia el siguiente segmento separado por guion, siguiendo la idea del quick-import de Eclipse.
- `*` representa cualquier cantidad de caracteres, `?` un carácter. Los patrones cubren todo el campo: `*core*`, `com.braintribe.*:GCA#2.*`.
- `group:artifact#version` limita los campos por separado. Los campos vacíos no restringen: `:GCA`, `#2.*`, `com.braintribe.gm:`. El texto sencillo en un campo busca una subcadena; los comodines y CamelCase siguen las reglas anteriores.
- Todos los términos separados por espacios deben coincidir: `braintribe core #2.*`.
- Las comillas simples exigen el valor exacto del campo: `'gm-core-api'`.
- Escape o el botón de borrar elimina el filtro. Se conservan las opciones del grafo y las ramas expandidas.

El panel de progreso tiene tamaño estable y desplazamiento propio. Sigue las nuevas entradas mientras el **Bloqueo de desplazamiento** esté desactivado; desbloquearlo muestra la última entrada. La duración total y las duraciones de los pasos avanzan durante la ejecución y quedan fijas al terminar. La compleción con Tab también espera una consulta de coordenadas pendiente; no hace falta pulsar de nuevo.

Los pasos terminados muestran solo nombre, estado y duración. El tooltip contiene los contadores y la última dependencia concreta; el progreso activo sigue visible. Las pestañas de análisis se crean al abrirlas por primera vez y luego se conservan, con filtros, opciones, ramas expandidas y posición de desplazamiento, sin nueva resolución.

---

### Temas relacionados

[Búsqueda de artefactos](search.md) · [Archivos y metadatos](parts.md) · [Solución de problemas](diagnostics.md)
