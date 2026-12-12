package com.isil.pe.repository;

import com.isil.pe.controller.dto.PedidoRevisionDto;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PedidoRevisionJdbcRepository {
  private final JdbcTemplate jdbc;

  public PedidoRevisionJdbcRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

  public int marcarPendienteComoRevisado(long pedidoId) {
    return jdbc.update("UPDATE pedido SET revisado = TRUE WHERE id = ? AND revisado = FALSE", pedidoId);
  }

  public boolean existe(long pedidoId) {
    return Boolean.TRUE.equals(jdbc.queryForObject(
        "SELECT COUNT(*) > 0 FROM pedido WHERE id = ?", Boolean.class, pedidoId));
  }

  public int insertar(long pedidoId, String observacion, LocalDateTime fechaRevision) {
    return jdbc.update("""
        INSERT INTO pedido_revision (pedido_id, observacion, fecha_revision)
        VALUES (?, ?, ?)
        """, pedidoId, observacion, Timestamp.valueOf(fechaRevision));
  }

  public List<PedidoRevisionDto> listar(Boolean revisado) {
    return jdbc.query("""
        SELECT p.id, p.cliente, p.producto_codigo, p.total, p.revisado,
               CASE WHEN p.revisado THEN r.observacion ELSE NULL END AS observacion,
               CASE WHEN p.revisado THEN r.fecha_revision ELSE NULL END AS fecha_revision
        FROM pedido p LEFT JOIN pedido_revision r ON r.pedido_id = p.id
        WHERE (? IS NULL OR p.revisado = ?)
        ORDER BY p.id
        """, (rs, row) -> {
          Timestamp fecha = rs.getTimestamp("fecha_revision");
          return new PedidoRevisionDto(rs.getLong("id"), rs.getString("cliente"),
              rs.getString("producto_codigo"), rs.getBigDecimal("total"),
              rs.getBoolean("revisado"), rs.getString("observacion"),
              fecha == null ? null : fecha.toLocalDateTime());
        }, revisado, revisado);
  }
}
