package com.isil.edu.pe.spedidos.client.supervision;

import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EstadisticasRevisionView {
  private long totalPedidos;
  private long totalRevisados;
  private long totalPendientes;
  private BigDecimal porcentajeRevisado;
}
