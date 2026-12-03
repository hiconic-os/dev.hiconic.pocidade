<!-- help: diagnostics; revision: 2 -->
# Solución de problemas

## Notificaciones y motivos {#reasons}

Los fallos generan notificaciones. El registro muestra las últimas 100 de esta visita con motivos técnicos. La falta de credenciales o permisos administrativos lleva al inicio de sesión sin exponer la aplicación.

Los errores conocidos reciben un mensaje claro o un tratamiento específico: las credenciales caducadas llevan al inicio de sesión y los errores de sintaxis de reglas permanecen en el editor. Los errores desconocidos muestran primero solo el primer mensaje. Abra los detalles técnicos para ver los tipos y el árbol completo de causas. Se aplica a solicitudes, operaciones y nodos de resolución.

## Recuperación {#recovery}

Ante conflicto de revisión, recarga antes de reintentar para no sobrescribir cambios ajenos. En una operación fallida, corrige y reanuda. Tras cambiar origen o restricciones, inicia otra operación; la caché sigue siendo reutilizable.

## Inspección {#inspection}

API Explorer ofrece solicitudes modeladas para experimentar. Explorer permite a administradores autorizados inspeccionar datos más allá de las pantallas. Usa `?action=help` en Maven para controles HTTP y el resolvedor para analizar dependencias.

---

### Temas relacionados

[Sincronización y transferencia](operations.md) · [Reglas de acceso](security.md) · [Archivos y metadatos](parts.md)
