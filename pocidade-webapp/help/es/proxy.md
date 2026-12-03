<!-- help: proxy; revision: 4 -->
# Repositorios proxy

## URL de origen {#upstream}

Indica la URL raíz Maven, no un archivo. Los archivos ausentes se obtienen y almacenan bajo demanda. La búsqueda ve caché y subidas locales, no todos los archivos desconocidos del origen.

Elija **Acceso al upstream** independientemente de la fuente de cambios. **Maven HTTP** utiliza el acceso Maven estándar. **GitHub Packages** habilita la consulta del catálogo mediante la API GitHub; propietario y repositorio deben coincidir con la URL Maven. **Pocidade API** requiere el punto de acceso API y el nombre del repositorio. La fuente de cambios determina la actualización, no las API disponibles. Las configuraciones existentes se migran; al crear un proxy, una URL GitHub sugiere el tipo de acceso correspondiente.

## Credenciales de origen {#credentials}

Al crear un proxy puedes activar las credenciales e indicar usuario y contraseña o token. Un solo guardado crea el repositorio y sus credenciales de forma atómica. La API nunca devuelve contraseñas. Para proxies existentes utiliza el diálogo confidencial separado; una sustitución vacía conserva el secreto. Al convertir un repositorio nativo existente, guarda primero su nueva naturaleza.

## Fuente de cambios {#freshness}

El acceso Pocidade usa automáticamente su API de cursor. Otras fuentes usan artifact-index o ventanas de actualización. Un índice parcial informa cambios sin excluir entradas ausentes. Los metadatos sellados no se actualizan normalmente.

Un artifact-index completo determina automáticamente la responsabilidad del repositorio: los artefactos ausentes no se solicitan a esa fuente. Las publicaciones locales siguen disponibles. Marque un índice parcial como solo de cambios: no debe excluir artefactos desconocidos. Los filtros explícitos pueden restringir aún más la responsabilidad.

---

### Temas relacionados

[Sincronización y transferencia](operations.md) · [Filtros de contenido](filters.md) · [Acceso HTTP Maven](maven.md)
