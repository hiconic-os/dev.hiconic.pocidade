<!-- help: operations; revision: 12 -->
# Operaciones del repositorio

## Sincronización {#sync}

La sincronización requiere reflexión de artefactos y partes del upstream. Verifica datos mediante hashes del inventario o HTTP, recurriendo a un archivo checksum. Los checksums son virtuales; las firmas siguen siendo partes reales. Se transfieren como máximo cinco partes simultáneas. El inventario GitHub usa páginas GraphQL guardadas con contadores.

## Transferencia {#takeover}

Dirige las publicaciones a Pocidade y detén las del upstream antes de la incorporación. Se necesitan reflexión completa y verificación final. El repositorio pasa a nativo conservando nombre, URL, permisos y contenido. Una programación incompatible se desactiva.

## Control de operaciones {#control}

Abre una operación desde el repositorio o el monitor global. Su pestaña muestra entradas inmutables, actividad, selección y diagnóstico. El diario conserva fases, contadores, progreso y causas modeladas. Pausar conserva puntos de control; cancelar detiene tareas nuevas y completa la limpieza necesaria. Los leases en base de datos permiten reanudar entre reinicios y réplicas. Una nueva ejecución con las mismas entradas es editable. Eliminar el historial no elimina contenido del repositorio.

Una operación interrumpida continúa la misma etapa desde el punto guardado. Se conservan selección, listas de partes y transferencias verificadas; las páginas GitHub guardadas se restauran localmente sin repetir el escaneo remoto. Antes de reanudar muestra tramos anteriores de la misma operación. Una pausa manual permanece. Ejecutar de nuevo abre una nueva ejecución editable con los mismos parámetros. En ventanas estrechas alterne entre parámetros y progreso.

## Eliminación por reglas {#delete}

La eliminación actúa sobre almacenamiento local nativo o proxy, sin eliminar implícitamente delegates composite o bases view. Primero calcula una selección paginada y espera confirmación manual. Comprueba permisos por versión y parte. Un contenido modificado detiene la ejecución. Los registros se eliminan en lotes y luego se liberan datos sin referencias; los compartidos permanecen. Un proxy puede descargarlos de nuevo. La eliminación programada activada expresamente no espera confirmación interactiva.

La selección guardada aparece en una tabla compacta con filtro y paginación infinita. Los enlaces abren los detalles normales del artifact. La interrogación abre los motivos y la regla guardada en un diálogo separado, sin expandir todas las filas. Consultar, filtrar y paginar no recalcula la selección para eliminar.


La limpieza del origen tiene su propia pestaña en el repositorio proxy. Elimina versiones remotas y conserva la caché local. Configure credenciales administrativas separadas: las de lectura nunca se usan para eliminar. También se requiere el permiso `deleteUpstream` para cada versión seleccionada. La regla selecciona qué ELIMINAR; exprese la protección mediante exclusiones, por ejemplo `groupId is "com.example" and not latest("#.#~")`. La familia del propio artifact-index siempre queda excluida.

Una ejecución manual congela la selección y espera confirmación. Reanudar conserva esa selección. GitHub usa el catálogo GraphQL completo e identificadores REST estables. Pocidade delega selecciones exactas limitadas en operaciones remotas idempotentes. Maven genérico requiere un artifact-index declarado completo y HTTP DELETE en el directorio de una versión; cambiar metadatos requiere ETag fuertes y escrituras condicionales. Las capacidades no admitidas producen un error, sin intentar eliminaciones alternativas.

El mantenimiento de metadatos se agrupa por artefacto. GitHub y Pocidade mantienen sus propios metadatos Maven; en Maven genérico se corrigen listas de versiones y archivos de checksum. Un artifact-index configurado recibe entradas de eliminación. Las reparaciones pendientes se persisten e impiden eliminar el historial o iniciar otra operación en el repositorio hasta reanudar con éxito. Cancelar detiene nuevas eliminaciones y completa las correcciones necesarias; pausa o apagado preserva la continuación. La eliminación local y la limpieza del origen tienen programaciones separadas. Las ejecuciones automáticas no requieren confirmación interactiva.

## Organización del espacio de trabajo {#workspace}

Administrar abre una pestaña principal independiente por repositorio, con configuración, permisos, sincronización y eliminación. Las secciones contienen regla, programación y lista de operaciones. Ejecutar abre la página concreta e inicia; la eliminación manual aún necesita confirmar la selección. Una ejecución puntual empieza con la entrada sin cambiar ajustes. Una regla vacía selecciona todo el contenido coincidente. Operaciones es el monitor global. Maven y NPM tienen secciones diferentes, sin Overview adicional.

## Programación e historial {#schedule}

La regla elige contenido, la programación el momento y la operación una ejecución concreta. El diálogo admite intervalos, horas diarias y días semanales con zona IANA. Desactivar conserva ajustes. Las fechas omitidas generan como máximo una recuperación; el trabajo pendiente pospone el inicio. Los cambios horarios no duplican ejecuciones. La creación y el avance son atómicos entre réplicas. Se delegan los roles del autor, comprobando los permisos actuales.

Las operaciones manuales permanecen hasta eliminación explícita. Las automáticas copian sus plazos al crearse: 30 días para éxito, 90 para error y 30 para cancelación. El plazo empieza al finalizar; los cambios no son retroactivos. Conservar historial impide vencer. Las operaciones activas, pausadas o con limpieza pendiente nunca se eliminan automáticamente. La limpieza en lotes afecta solo al historial y los puntos de control.

[Rules](selection-rules.md) · [Parts](parts.md)


Para la eliminación local en un repositorio Maven nativo, la configuración de programación permite elegir una política de limpieza guardada para ese repositorio. La regla selecciona los candidatos; la política protege las versiones más recientes, las marcas de publicación y las vistas configuradas. La ejecución inmediata usa ambas configuraciones; la eliminación puntual comienza de forma independiente. Cada ejecución programada guarda una instantánea de la política actual y vuelve a evaluar sus fuentes de protección sin confirmación interactiva. Una política ausente o una vista obligatoria sin resolver detiene la limpieza. Las políticas referenciadas no pueden eliminarse ni cambiar de repositorio hasta retirarlas de la programación. Las operaciones existentes conservan sus instantáneas. Una programación con errores puede desactivarse.

## Importación de dependencias {#dependency-import}

Elige origen (también composite), destino con almacenamiento y coordenadas terminales. Remote accede al upstream sin almacenamiento local; los nuevos Remote están restringidos a administradores. El import usa un recorrido de descarga fijo como Jinni, sin reducción de conflictos de classpath. Por defecto runtime incluye compile y runtime, sin dependencias opcionales. compile añade provided; test incluye compile y test. Los ámbitos elegidos se combinan. Parents, BOM importados y relocalizaciones siguen incluidos, evitando recorridos ilimitados por integraciones de prueba y opcionales. El inventario incluye nombres convencionales y libres; listas de partes vacías descubren todas las partes disponibles.

El proceso resuelve una vez y guarda análisis modelado comprimido, versiones concretas, hashes POM y manifiesto de partes. Las pestañas son Terminals, Solutions, Licencias e Identificaciones de partes. Clashes, Unresolved e Incomplete solo aparecen con entradas. Los usuarios de una licencia o parte se abren en una pestaña de artefactos. Los enlaces abren el origen antes de finalizar y después el destino. Distintivos y filtros limitan la visualización; Actividad conserva el registro independiente.

Antes de confirmar, las casillas de artefactos y Excluir subárbol reducen el import. El subárbol sigue dependencias, parents e imports y puede excluir dependencias compartidas; un aviso señala la posible falta de integridad. Un tipo como :jar.sigstore.json puede excluirse para todos los artefactos. Los POM permanecen para los seleccionados. Restablecer selección recupera todo. Los cambios se guardan inmediatamente con revisión, sin volver a resolver rangos. Confirmar bloquea la selección. Los distintivos muestran archivos presentes frente a previstos al preparar; la transferencia comprueba nuevamente su presencia.

Las categorías distinguen permisiva, copyleft, restringida, propietaria, desconocida y ausente. La declaración POM heredada más cercana conserva el origen; varias licencias no implican AND u OR. Las expectativas requieren revisión, código abierto o licencia permisiva; las dudas requieren confirmación, no prohibición definitiva. No constituye aprobación jurídica. Las ausencias conservan resultados accesibles y Reasons. Archivos existentes se omiten; hashes incompatibles y corrupción siguen siendo errores. Hasta cinco partes se transfieren en paralelo con verificación. Reanudar conserva archivos, versiones y selección. Eliminar el historial borra los recursos propios de análisis y manifiestos, nunca los artefactos importados.


El diagnóstico de transferencia está en la pestaña Diagnóstico: tiempos agregados, estados HTTP y fuentes de sumas de verificación. Los tiempos paralelos y anidados se solapan. Las versiones vacías quedan como advertencias en la selección; la precarga continúa, pero la adopción queda bloqueada hasta resolverlas.
