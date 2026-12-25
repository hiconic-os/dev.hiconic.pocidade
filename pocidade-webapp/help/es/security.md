<!-- help: security; revision: 1 -->
# Reglas de acceso

## Evaluación de reglas {#evaluation}

Solo se evalúan las reglas configuradas explícitamente en el repositorio, de arriba abajo. Decide la última coincidencia; denegación y especificidad no tienen prioridad automática. Sin coincidencias se deniega el acceso.

Los usuarios con un rol administrativo configurado siempre pueden reparar estos ajustes. El acceso al contenido y las operaciones siguen requiriendo reglas apropiadas.

## Destinatarios {#audience}

Una regla puede indicar varios roles; basta uno. Todos incluye anónimos y permite navegación o descargas públicas. Los identificadores técnicos de roles no se traducen.

## Acciones {#actions}

Selecciona operaciones permitidas o denegadas junto al contenido. Lectura y publicación tienen permisos distintos. Un endpoint Maven público no abre la administración. Los rechazos devuelven motivos modelados.

Los grupos se evalúan en orden, incluidos grupos anidados y referencias. Una regla que no coincide se abstiene. Una regla terminal coincidente detiene toda la evaluación. Las condiciones usan el lenguaje común con comparaciones directas de coordenadas y partes; `latest` y `requiredByViews` no están disponibles. La prueba de acceso explica las decisiones antes de guardar.

La lectura delegada requiere consentimiento del origen para el consumidor concreto y activación en el delegate composite o base de vista. Solo permite navegación y descarga, nunca publicación, eliminación o gestión. El consentimiento no se propaga automáticamente a otros delegates.

**Biblioteca y composición:** Sin una regla coincidente, se deniega el acceso. Los grupos compartidos solo se aplican mediante referencias explícitas. Un ámbito vacío indica disponibilidad en todas partes, no aplicación automática. Añadir abre un único diálogo con una pila de páginas y una ruta de navegación. La selección ofrece nuevas reglas, grupos, ejemplos y bloques guardados juntos. Los bloques guardados insertan referencias y los ejemplos copias independientes. Las nuevas reglas y grupos empiezan como borradores locales. Un grupo puede reabrir la selección en el mismo diálogo. Volver descarta solo los borradores abandonados tras confirmar y conserva la página anterior. Guardar copia en la biblioteca crea un bloque reutilizable dejando independiente la regla local. Permitir todo admite publicación, eliminación y administración anónimas sin detener la evaluación.

El grupo abierto ya es el contexto de la página y no aparece como una raíz adicional. También se aplica a las reglas del repositorio. La lista empieza por sus miembros. Añadir regla siempre se dirige al grupo abierto, independientemente de la selección. Para añadir en un subgrupo, ábralo primero para editarlo.

---

### Temas relacionados

[Filtros de contenido](filters.md) · [Repositorios](repositories.md) · [Solución de problemas](diagnostics.md)

Seleccione roles en el catálogo activo de la plataforma, con búsqueda y paginación. El servidor vuelve a verificar los vínculos al guardar. La entrada manual exige aceptar la advertencia: el nombre no está verificado y puede conceder acceso cuando se introduzca el rol. No se crea ningún rol. Las etiquetas manuales permanecen marcadas; seleccionar un rol conocido verifica el vínculo. Los roles eliminados aparecen como desconocidos. Las asignaciones libres anteriores se migran una vez como manuales. Es una validación por nombre entre almacenes independientes, no una clave foránea ni un cambio de nombre automático.
