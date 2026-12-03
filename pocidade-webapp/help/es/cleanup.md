<!-- help: cleanup; revision: 1 -->
# Vista previa de limpieza

## Reglas de limpieza {#rules}

Guarde una regla con nombre para un repositorio Maven nativo. Los campos de grupo y artefacto usan expresiones regulares sobre todo el campo; los campos vacíos incluyen todo. El intervalo limita los candidatos. La protección de la versión más reciente considera cada línea mayor o menor, incluso fuera del intervalo. La antigüedad mínima usa la carga conocida más reciente de las partes. Las publicaciones incompletas y los marcadores seleccionados siguen protegidos.

## Fuentes de protección {#sources}

Las vistas relacionadas se descubren mediante el grafo de repositorios. Elija publicación, desarrollo o todas las calidades; las vistas sin calidad declarada se incluyen por precaución. Los repositorios seleccionados explícitamente añaden protección. Los artefactos de vistas históricas pueden indicarse con base, dependencias, calidad y correspondencias sin crear otro endpoint. Las vistas necesarias se resuelven nuevamente. Las definiciones, los locks y los filtros efectivos protegen las versiones físicas. Los fallos dejan indeterminadas las versiones sin otra protección.

## Resultados {#results}

Solo vista previa: no se elimina ningún artefacto ni archivo. Cada ejecución abre una pestaña y guarda una instantánea inmutable con regla y motivos de protección. Filtre por decisión o coordenadas, ordene y cargue más páginas. Seleccione una fila para ver las explicaciones; los enlaces abren pestañas normales de artefactos. El tamaño referenciado no equivale al espacio liberado porque el contenido puede compartirse. La lectura es paginada y cada vista previa admite hasta 10.000 versiones seleccionadas. Restrinja la regla para volúmenes mayores. La programación y la eliminación aún no están disponibles.

---

[Vistas de repositorio](views.md) · [Repositorios](repositories.md)
