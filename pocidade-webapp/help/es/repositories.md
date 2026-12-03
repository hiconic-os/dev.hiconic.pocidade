<!-- help: repositories; revision: 4 -->
# Repositorios

## Tipos de repositorio {#types}

Los repositorios nativos almacenan archivos. Los proxy aceptan subidas y buscan archivos ausentes. Los compuestos delegan por orden; las vistas restringen una base. Se permite anidar delegaciones, sin ciclos.

## Configuración {#configure}

Asigna un nombre estable, elige el tipo y guarda. Configuración y permisos tienen pestañas separadas. Guardar queda fuera del editor desplazable. Las credenciales de origen se gestionan y guardan aparte inmediatamente.

**Usar caché local de archivos** almacena contenido en cada réplica, independientemente del almacenamiento. Se aplica la configuración del repositorio físico propietario; los compuestos y las vistas usan esa configuración. Guarde los cambios del repositorio. La capacidad, el directorio y los accesos simultáneos se configuran en la aplicación. El contenido se verifica antes de publicarlo en caché; los archivos completos pueden sobrevivir a un reinicio. Sin caché, los datos se transmiten directamente desde el almacenamiento con el mismo límite de acceso.

La caché cuenta aciertos y ausencias en estadísticas limitadas en memoria que pierden peso con el tiempo. El primer acceso no se almacena. El contenido reutilizado puede escribirse durante la descarga, sin copia completa previa. La sustitución exige un beneficio claramente mayor. Las descargas activas y escrituras reservadas cuentan en el límite. Sin espacio o ante un fallo de caché, la entrega continúa desde el almacenamiento. Las solicitudes de rango siguen siendo parciales.

## Eliminar {#delete}

Eliminar requiere un repositorio vacío sin referencias de otros repositorios. Los rechazos aparecen en notificaciones con motivo detallado en el registro. Esta pantalla aún no ofrece limpieza automática programada.

Cree repositorios desde la acción de la pestaña Repositorios. **Gestionar** abre configuración, acceso y sincronización. El estado de guardado cubre configuración y acceso; credenciales y regla de sincronización se guardan inmediatamente e independientemente. Cerrar un formulario sin cambios no pide confirmación; descartar cambios pendientes sí.

---

### Temas relacionados

[Repositorios proxy](proxy.md) · [Repositorios compuestos](composite.md) · [Reglas de acceso](security.md)

## Cachés de memoria {#caches}

Las cachés conservan estructuras de repositorios y documentos analizados; el almacenamiento persistente sigue siendo la referencia. La carga bajo demanda es la opción predeterminada. Los administradores pueden vaciar un repositorio con sus delegados o todos. La opción de réplicas avisa a otras instancias. Los documentos analizados compartidos afectan a todos los repositorios y solo se eliminan al seleccionarlos. Después de un vaciado manual, los ámbitos de resolución reconstruyen su estado local. La configuración permite desactivar la precarga o cargar estructuras y documentos con capacidad limitada.
