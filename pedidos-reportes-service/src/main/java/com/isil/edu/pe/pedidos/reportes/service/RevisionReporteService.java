package com.isil.edu.pe.pedidos.reportes.service;

import com.isil.edu.pe.pedidos.reportes.client.PedidosRevisionClient;
import com.isil.edu.pe.pedidos.reportes.controller.dto.EstadisticasRevisionDto;
import com.isil.edu.pe.pedidos.reportes.controller.dto.PedidoRevisionDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RevisionReporteService {
  private final PedidosRevisionClient client;

  public RevisionReporteService(PedidosRevisionClient client) { this.client = client; }

  public List<PedidoRevisionDto> listar(String estado) {
    if (estado != null && !estado.equals("PENDIENTE") && !estado.equals("REVISADO")) {
      throw new IllegalArgumentException("Estado invalido: use PENDIENTE o REVISADO.");
    }
    return client.listar(estado);
  }

  public EstadisticasRevisionDto estadisticas() {
    var pedidos = client.listar(null);
    long total = pedidos.size();
    long revisados = pedidos.stream().filter(PedidoRevisionDto::revisado).count();
    BigDecimal porcentaje = total == 0 ? BigDecimal.ZERO : BigDecimal.valueOf(revisados)
        .multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    return new EstadisticasRevisionDto(total, revisados, total - revisados, porcentaje);
  }
}
