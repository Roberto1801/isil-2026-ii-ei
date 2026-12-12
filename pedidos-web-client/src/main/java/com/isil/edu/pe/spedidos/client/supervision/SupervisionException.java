package com.isil.edu.pe.spedidos.client.supervision;

public class SupervisionException extends RuntimeException {
  private final int status;
  public SupervisionException(int status) {
    super(switch (status) {
      case 400 -> "Revise los datos: use un estado valido y una observacion de 1 a 500 caracteres.";
      case 404 -> "El pedido ya no existe. Actualice la lista.";
      case 409 -> "El pedido ya fue revisado. Actualice la lista para consultar la revision.";
      default -> "No se pudo confirmar la operacion. Consulte el estado del pedido antes de volver a enviarla.";
    });
    this.status = status;
  }
  public int getStatus() { return status; }
}
