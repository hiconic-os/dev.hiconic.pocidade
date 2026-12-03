<!-- help: maven; revision: 1 -->
# Acceso HTTP Maven

## URLs de repositorios {#urls}

La raíz Maven suele ser `/maven/<repository>/`, configurable al desplegar. El enlace Explorar muestra la URL real. La API administrativa está aparte en `/api/v1/pocidade`; la webapp usa Web-RPC.

## Navegación por directorios {#browsing}

Los directorios ofrecen HTML con coordenadas enlazadas. Pide JSON o YAML por Accept, o `?accept=application/json`. `?action=help` describe parámetros y métodos. Los archivos comprimidos usan `action=archive`; el clic normal descarga.

## Descargas y publicación {#downloads}

GET descarga, HEAD devuelve cabeceras, PUT publica en repositorios nativos o proxy escribibles y OPTIONS lista métodos. POST y DELETE devuelven 405; elimina por la API administrativa. Las descargas incluyen hashes y caché disponibles. Los metadatos tienen vigencia menor que archivos inmutables.

Las descargas anuncian `Accept-Ranges: bytes`. GET acepta un rango: `Range: bytes=0-1023`, `bytes=1024-` o `bytes=-1024`. El éxito devuelve 206 con Content-Range y Content-Length; un rango imposible devuelve 416, `Content-Range: bytes */size` y una Reason InvalidArgument. HEAD ignora Range. If-Range acepta un ETag fuerte coincidente; si no coincide devuelve el archivo completo con 200. Las fechas solo valen para archivos inmutables. Unidades desconocidas y rangos múltiples devuelven la respuesta completa. Los checksums describen el archivo entero. Un proxy sin caché descarga y verifica primero todo el archivo. Ejemplos curl: `/maven/?action=help`.

---

### Temas relacionados

[Repositorios](repositories.md) · [Archivos y metadatos](parts.md) · [Reglas de acceso](security.md)
