-- Migracion manual reproducible para MySQL 8; NO se ejecuta al arrancar Spring.
-- Seleccionar previamente la base correcta. Requiere pedido(id BIGINT firmado,
-- PRIMARY KEY) con ENGINE=InnoDB y el esquema original de Pedido.java.
-- Respaldar y aplicar sin escritores concurrentes. MySQL confirma DDL implicitamente.
-- Ejecutar con un cliente que se detenga ante errores; no usar --force.
-- Reejecutable sobre el esquema original o el resultado de ESTA migracion:
-- conserva datos y revisiones; no reinicia valores ni elimina tablas.
-- Si ya existen objetos creados por otra migracion, verificar su definicion antes.

SET @ei_revision_ddl = IF(
    EXISTS(SELECT 1 FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'pedido' AND column_name = 'revisado'),
    'SELECT 1',
    'ALTER TABLE pedido ADD COLUMN revisado BOOLEAN NOT NULL DEFAULT FALSE'
);
PREPARE ei_revision_stmt FROM @ei_revision_ddl;
EXECUTE ei_revision_stmt;
DEALLOCATE PREPARE ei_revision_stmt;

CREATE TABLE IF NOT EXISTS pedido_revision (
    id BIGINT NOT NULL AUTO_INCREMENT,
    pedido_id BIGINT NOT NULL,
    observacion VARCHAR(500) NOT NULL,
    fecha_revision DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_pedido_revision_pedido_id UNIQUE (pedido_id),
    CONSTRAINT fk_pedido_revision_pedido FOREIGN KEY (pedido_id)
        REFERENCES pedido(id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB;

-- Verificar sin modificar datos:
SHOW CREATE TABLE pedido;
SHOW CREATE TABLE pedido_revision;
