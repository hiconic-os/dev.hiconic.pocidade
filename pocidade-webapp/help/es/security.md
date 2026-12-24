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

**¿Dónde se gestiona el acceso?** Las reglas globales se evalúan automáticamente antes de las de cada repositorio. La biblioteca solo contiene bloques reutilizables: guardarlos no activa permisos. Sin repositorio están disponibles en todas partes; con uno, solo allí. Las referencias siguen vinculadas; las copias son independientes. Los grupos con nombre conservan el orden de evaluación; los vacíos no tienen efecto. La plantilla «Permitir todo» también permite publicar, eliminar y administrar de forma anónima. No termina la evaluación: las reglas posteriores pueden sustituirla. Publicar incluye subir partes de artefactos.

La biblioteca distingue **Bloques guardados** y **Ejemplos incluidos** por su uso, no por su almacenamiento. Las reglas individuales y grupos guardados se pueden referenciar o copiar; los ejemplos son puntos de partida. El selector muestra primero una vista previa no editable. Nueva regla y Nuevo grupo abren editores distintos. Una regla individual tiene su formulario sin un grupo artificial. Editar una regla hija abre otro nivel: Aplicar devuelve los cambios al borrador del grupo y Cancelar los descarta. Personalizar copia no modifica el bloque guardado. Una copia sin guardar no puede referenciarse.

---

### Temas relacionados

[Filtros de contenido](filters.md) · [Repositorios](repositories.md) · [Solución de problemas](diagnostics.md)
