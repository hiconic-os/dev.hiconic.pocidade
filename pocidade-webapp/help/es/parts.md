<!-- help: parts; revision: 1 -->
# Archivos y metadatos

## Archivos {#files}

Una versión lista partes en tabla; el orden natural pone POM primero. Clasificador y tipo representan también nombres no conformes, diferenciados visualmente. Seleccionar muestra detalles. Los enlaces normales descargan el archivo.

## Vista previa {#preview}

Las vistas previas incluyen XML coloreado. ZIP y JAR listan entradas que pueden verse si son texto o descargarse individualmente. Las binarias requieren descarga. Vistas e inventarios grandes pueden truncarse con aviso.

## Sumas de verificación {#checksums}

Las sumas están en detalles. Archivos MD5, SHA-1, SHA-256 y SHA-512 se generan a partir de hashes guardados sin duplicación. Las sumas subidas verifican el contenido base. Las firmas `.asc` siguen independientes.

## Metadatos Maven {#metadata}

Selecciona un artefacto sin versión para su primer `maven-metadata.xml`. Los metadatos de versión están entre sus archivos. Pocidade mantiene metadatos e incorpora subidas; los compuestos fusionan delegados. Son mutables y su caché difiere de las partes inmutables.

---

### Temas relacionados

[Búsqueda de artefactos](search.md) · [Acceso HTTP Maven](maven.md) · [Resolución de dependencias](resolver.md)
