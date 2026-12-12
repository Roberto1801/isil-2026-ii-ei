-- Exclusivo de pedidos_ei_4622. Sin borrados ni datos pertenecientes a PA4.
CREATE TABLE IF NOT EXISTS pedido (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 cliente VARCHAR(120) NOT NULL,
 producto_codigo VARCHAR(30) NOT NULL,
 producto_nombre VARCHAR(120) NOT NULL,
 precio_unitario DECIMAL(12,2) NOT NULL,
 cantidad INT NOT NULL,
 total DECIMAL(12,2) NOT NULL,
 fecha DATETIME(6) NOT NULL
) ENGINE=InnoDB;
-- Los pedidos de demostracion se crean por Postman, con reserva real de stock.
