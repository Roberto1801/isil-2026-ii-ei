# Configuracion privada de la base oficial EI

Los seis proyectos conservan sus versiones oficiales. No se incluyen los ZIP ni artefactos compilados.

- `pedidos-service` y `pedidos-reportes-service` requieren `DB_USERNAME` y `DB_PASSWORD`, sin valores predeterminados. `DB_URL` permite seleccionar la base local.
- `pedidos-web-client` requiere `PEDIDOS_OPERADOR_PASSWORD` y `PEDIDOS_CONSULTA_PASSWORD`, sin valores predeterminados. Las identidades y roles de demostracion se conservan.
- Inventario mantiene el mecanismo original de WildFly: copiar `inventario-service/config/database.example.properties` a `database.properties` y completar los datos solo localmente. El archivo privado esta excluido de Git. La copia local preexistente se conserva y nunca debe publicarse.
- El script original de inventario ahora requiere la variable SQLCMD `INVENTARIO_DB_PASSWORD`. Usar modo SQLCMD con la variable suministrada por el entorno, sin escribirla en comandos guardados ni en Git. No ejecutar como SQL ordinario: la sustitucion es responsabilidad del cliente SQLCMD. Este bloque no ejecuta ese script.
- Las referencias de documentacion marcadas `<CONFIGURAR_LOCALMENTE>` no son credenciales utilizables. H2 de pruebas es efimero, aislado y no usa credenciales de servidores reales.

No se deben copiar credenciales a logs, capturas, colecciones HTTP o commits. La ejecucion requiere configurar los secretos localmente antes de arrancar los servicios.
