# Evaluación Integral NRC 4622

Integración de pedidos, inventario y supervisión. Rama de trabajo: `feature/ei-inca-villagomez`. Base oficial saneada: `bfafdb8fee6a051b030ee3b18c4e1142373c62c7`. No incluye PA4.

## Arquitectura

Navegador → Web JSP → Gateway → Pedidos / Reportes / Inventario. Reportes consulta revisiones por HTTP a Pedidos. Pedidos usa MySQL y reserva inventario mediante HTTP; Inventario usa SQL Server. Eureka registra servicios Spring. La revisión actualiza el pedido e inserta su revisión dentro de una transacción JDBC.

| Proyecto | Tecnología / función | Puerto y contexto |
|---|---|---|
| discovery-server | Spring Boot / Eureka | 8761 |
| inventario-service | WildFly / Jakarta EE, SQL Server | 8082 /inventario-service |
| pedidos-service | Spring Boot, JDBC/JPA, MySQL | 8085 |
| pedidos-reportes-service | Spring Boot, consultas HTTP | 8083 /pedidos-reportes-service |
| api-gateway | Spring Cloud Gateway | 18080 |
| pedidos-web-client | Spring MVC, Security, JSP | 8081 /sistema-pedidos |

## Requisitos e instalación

Windows PowerShell 5.1, Java 21, Maven 3.9, MySQL 8 (3306 o 3307), SQL Server TCP 1433 y Node/npm para Newman. Versiones de dependencias preservadas en los seis POM. Maven necesita acceso a repositorios al instalar dependencias; WildFly se provisiona al empaquetar Inventario.

Agregar `java.exe`, `mvn.cmd` y `mysql.exe` al PATH; alternativamente definir `EI_JAVA`, `EI_MAVEN` y `EI_MYSQL` con rutas locales. Java admite también `JAVA_HOME`. No hay rutas personales obligatorias ni repositorio Maven fijo.

En una instalación NUEVA, desde la raíz:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/configure-ei.ps1 -MySqlPort 3306
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/prepare-ei.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/package-ei.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-ei.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/verify-ei.ps1
npm.cmd install --prefix .local-tools --no-audit --no-fund newman@6.2.3
```

`prepare-ei.ps1` crea bases, esquema y usuario; requiere permisos administrativos SQL Server con autenticación integrada y permisos MySQL. Revisar antes de ejecutar sobre bases existentes. No cambia contraseñas preexistentes; un usuario SQL previo debe coincidir con la configuración local. El stock existente se conserva. `package-ei.ps1` empaqueta sin ejecutar pruebas. `start-ei.ps1` inicia los seis procesos; `stop-ei.ps1` los detiene tras validar su identidad. No usar estos dos scripts para una caída selectiva.

## Configuración y secretos

`configure-ei.ps1` solicita MySQL y genera claves locales, protegidas con DPAPI en `.local-tools/ei/secrets.clixml`. Son específicas de usuario/equipo: NO copiar ese archivo a otro equipo. Reconfigurar allí. Inventario usa `config/database.properties`, generado localmente y excluido de Git. Ver `CONFIGURACION-LOCAL.md`.

Variables: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `PEDIDOS_URL`, `GATEWAY_URL`, `EUREKA_URL`, `INVENTARIO_URL`, `INVENTARIO_ORIGIN`, `PEDIDOS_OPERADOR_PASSWORD`, `PEDIDOS_CONSULTA_PASSWORD`. Los scripts de arranque configuran el perfil local. Otros despliegues deben suministrarlas explícitamente.

Login: http://localhost:8081/sistema-pedidos/login. Usuarios `operador` y `consulta`; contraseñas exclusivamente locales. Supervisión: `/sistema-pedidos/supervision/pedidos`. Ambos roles consultan; solo OPERADOR revisa con CSRF. POST usa redirección 303 y mensajes flash.

## Contratos API (Gateway)

| Método y ruta | Entrada / resultado |
|---|---|
| POST /api/v1/pedidos | cliente, productoCodigo, cantidad; 201 con pedido y total |
| POST /api/v1/pedidos/{id}/revisiones | observacion de 1 a 500 caracteres; 201 con pedidoId, revisado, observacion, fechaRevision |
| GET /api/v1/reportes/revisiones | estado=PENDIENTE, REVISADO o ausente; 200 con lista |
| GET /api/v1/reportes/estadisticas/revisiones | totalPedidos, totalRevisados, totalPendientes, porcentajeRevisado |
| GET /api/v1/inventario/productos/codigo/{codigo}/stock | stock público |

Revisión duplicada: 409; observación/filtro inválido: 400; pedido inexistente: 404. Reportes convierte dependencia indisponible a 503, sin estadísticas ficticias. POST de reservas de inventario no está publicado por Gateway (404). Reportes directo usa `/pedidos-reportes-service/api/v1/pedidos/revisiones`.

## Pruebas y evidencia histórica

No se repitieron pruebas funcionales durante el cierre.

- Maven: **40/40**, **34 nuevas** según inventario de integración (Pedidos 3, Reportes 9, Gateway 4, Web 24). Sin fallos, errores u omitidas en resultados finales.
- Newman Principal: **22/22** en 11 solicitudes. D3 1/1 y D2 2/2. Resultado histórico con A revisado y B pendiente.
- Collection Runner: **10/10** en cinco consultas; evidencia E01–E12 validada por el evaluador/usuario. No hay exportación Runner estructurada para recalcular ese total en este cierre.
- Rollback real H2: CHECK rechaza INSERT (SQLState 23513), UPDATE observado dentro de transacción; conexión posterior observa rollback y cero revisiones.
- Caída controlada: Gateway devolvió 503; restauración mediante finally, Health y Eureka UP, estadísticas 50% y stock 97. **No se obtuvo confirmación de captura JSP durante la caída.**
- Estado final, tras revisión JSP del pedido 2: pedidos 1 y 2 tienen una revisión cada uno, ambos revisados, 100%, stock 97. Ver `evidencias/cierre/estado-final.txt`.
- Seguridad existente: 11 casos MockMvc y 9 de cliente HTTP simulado; permisos, CSRF, errores y PRG. No sustituyen renderizado de JSP.

`postman/EI-4622.postman_collection.json` y `EI-local.postman_environment.json` son portables y sin secretos. Los scripts JS contienen su propio aislamiento léxico. Validación offline del JSON contra respuestas guardadas: 27 aserciones; sin tráfico HTTP ni Newman. No se afirma equivalencia completa con el sandbox Postman.

Para una instalación NUEVA, ejecutar D1 y luego Principal solo una vez, usando el entorno exportado. Ejemplo de preparación sin tráfico:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/newman-ei.ps1 -Paso D1 -Entorno postman/EI-local.postman_environment.json -Preparar
```

La colección crea pedidos y consume tres unidades. NO ejecutar Principal sobre las evidencias aceptadas. Los marcadores del ejecutor evitan repetir con el mismo archivo, pero copiar/renombrar el entorno no aporta idempotencia. La colección asume B pendiente; tras revisar B en JSP, esas aserciones históricas ya no corresponden al estado actual.

## Limitaciones y publicación

Scripts orientados a Windows; SQL Server integrado y DPAPI no son portables a Linux. Sintaxis PowerShell validada; no se ensayó instalación completa en otro equipo. SQL Server/puertos y nombres de base son convenciones locales explícitas. La reserva remota de inventario no forma parte de una transacción distribuida. Evitar escrituras concurrentes al comparar consulta y estadísticas.

Reportes crudos, capturas, ZIP originales, target, node_modules, archivos DPAPI, configuración privada y metadatos Postman Cloud permanecen locales e ignorados. Los resúmenes de cierre son publicables tras revisión. La auditoría por patrones no garantiza ausencia absoluta de secretos.

Publicación **NO ejecutada**. Repositorio objetivo independiente: `isil-2026-ii-ei`. Autoría saneada con correo noreply; ocho commits conservan árboles, nombres, fechas y mensajes. Respaldo privado fuera de refs. Antes de publicar: instalar/autenticar GitHub CLI (no disponible en PATH ni ubicaciones habituales). Origin verificado: https://github.com/Roberto1801/isil-2026-ii-ei.git. Comandos futuros, solo tras autorización y saneamiento:

```powershell
gh auth login
gh auth status
gh repo create isil-2026-ii-ei --public --source=. --remote=origin
# Revisar destino y auditoria final antes de cualquier push.
git push -u origin feature/ei-inca-villagomez
```
