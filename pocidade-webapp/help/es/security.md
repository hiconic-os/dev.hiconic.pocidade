<!-- help: security; revision: 1 -->
# Reglas de acceso

## Evaluación de reglas {#evaluation}

Las reglas van de arriba abajo: globales y luego del repositorio. Decide la última coincidencia; denegación y especificidad no tienen prioridad automática. Sin coincidencias se deniega. Reordena arrastrando o con flechas.

## Destinatarios {#audience}

Una regla puede indicar varios roles; basta uno. Todos incluye anónimos y permite navegación o descargas públicas. Los identificadores técnicos de roles no se traducen.

## Acciones {#actions}

Selecciona operaciones permitidas o denegadas junto al contenido. Lectura y publicación tienen permisos distintos. Un endpoint Maven público no abre la administración. Los rechazos devuelven motivos modelados.

---

### Temas relacionados

[Filtros de contenido](filters.md) · [Repositorios](repositories.md) · [Solución de problemas](diagnostics.md)
