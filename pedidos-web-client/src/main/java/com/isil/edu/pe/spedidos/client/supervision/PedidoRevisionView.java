package com.isil.edu.pe.spedidos.client.supervision;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PedidoRevisionView {
  private long pedidoId;
  private String cliente;
  private String productoCodigo;
  private BigDecimal total;
  private boolean revisado;
  private String observacion;
  private LocalDateTime fechaRevision;
}
