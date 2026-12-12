package com.isil.pe.service;

import com.isil.pe.controller.dto.PedidoRevisionDto;
import com.isil.pe.controller.dto.RevisionCreadaDto;
import com.isil.pe.exception.PedidoRevisionException;
import static com.isil.pe.exception.PedidoRevisionException.Motivo.*;
import com.isil.pe.repository.PedidoRevisionJdbcRepository;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PedidoRevisionService {
  private final PedidoRevisionJdbcRepository repository;

  public PedidoRevisionService(PedidoRevisionJdbcRepository repository) {
    this.repository = repository;
  }

  // Solo JDBC local: no depende del cliente HTTP ni del servicio de stock.
  @Transactional(rollbackFor = Exception.class)
  public RevisionCreadaDto revisar(long pedidoId, String observacion) {
    if (pedidoId <= 0) throw new PedidoRevisionException(INVALIDO, "El ID debe ser positivo.");
    if (observacion == null || observacion.isBlank() || observacion.strip().length() > 500) {
      throw new PedidoRevisionException(INVALIDO, "La observacion es obligatoria y admite hasta 500 caracteres.");
    }
    // El UPDATE obtiene el bloqueo de escritura; un competidor espera y luego afecta cero filas.
    if (repository.marcarPendienteComoRevisado(pedidoId) != 1) {
      if (!repository.existe(pedidoId)) {
        throw new PedidoRevisionException(NO_ENCONTRADO, "El pedido no existe.");
      }
      throw duplicado();
    }
    String texto = observacion.strip();
    LocalDateTime fecha = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
    try {
      if (repository.insertar(pedidoId, texto, fecha) != 1) {
        throw new IllegalStateException("No se pudo registrar la revision.");
      }
    } catch (DuplicateKeyException e) {
      throw duplicado();
    }
    return new RevisionCreadaDto(pedidoId, true, texto, fecha);
  }

  @Transactional(readOnly = true)
  public List<PedidoRevisionDto> listar(String estado) {
    Boolean revisado = null;
    if (estado != null) {
      revisado = switch (estado) {
        case "PENDIENTE" -> false;
        case "REVISADO" -> true;
        default -> throw new PedidoRevisionException(INVALIDO, "Estado invalido: use PENDIENTE o REVISADO.");
      };
    }
    return repository.listar(revisado);
  }

  private PedidoRevisionException duplicado() {
    return new PedidoRevisionException(YA_REVISADO, "El pedido ya tiene una revision.");
  }
}
