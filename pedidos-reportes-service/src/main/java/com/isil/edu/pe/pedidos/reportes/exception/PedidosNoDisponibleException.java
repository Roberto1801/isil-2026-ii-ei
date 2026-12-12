package com.isil.edu.pe.pedidos.reportes.exception;

public class PedidosNoDisponibleException extends RuntimeException {
  public PedidosNoDisponibleException() {
    super("No se pudieron consultar las revisiones. Intente nuevamente mas tarde.");
  }
}
