<!-- help: security; revision: 1 -->
# Reglas de acceso

## Evaluación de reglas {#evaluation}

Las reglas van de arriba abajo: globales y luego del repositorio. Decide la última coincidencia; denegación y especificidad no tienen prioridad automática. Sin coincidencias se deniega. Reordena arrastrando o con flechas.

## Destinatarios {#audience}

Una regla puede indicar varios roles; basta uno. Todos incluye anónimos y permite navegación o descargas públicas. Los identificadores técnicos de roles no se traducen.

## Acciones {#actions}

Selecciona operaciones permitidas o denegadas junto al contenido. Lectura y publicación tienen permisos distintos. Un endpoint Maven público no abre la administración. Los rechazos devuelven motivos modelados.

Las secuencias se evalúan por orden, incluidas secuencias anidadas y referencias. Una regla sin coincidencia no decide. Prevalece la última regla coincidente, salvo que una regla terminal detenga toda la evaluación. Las políticas con nombre pueden referenciarse o copiarse; las referencias internas se conservan. Las plantillas son puntos de partida editables, no datos sincronizados. Las condiciones usan el lenguaje de selección compartido para coordenadas y partes. `latest` y `requiredByViews` no están disponibles para acceso. Compruebe las decisiones antes de guardar.

La lectura delegada requiere consentimiento del origen para el consumidor concreto y activación en el delegate composite o base de vista. Solo permite navegación y descarga, nunca publicación, eliminación o gestión. El consentimiento no se propaga automáticamente a otros delegates.

---

### Temas relacionados

[Filtros de contenido](filters.md) · [Repositorios](repositories.md) · [Solución de problemas](diagnostics.md)
