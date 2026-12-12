package com.isil.pe.controller.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PedidoRevisionDto(long pedidoId, String cliente, String productoCodigo,
                                BigDecimal total, boolean revisado, String observacion,
                                LocalDateTime fechaRevision) { }
