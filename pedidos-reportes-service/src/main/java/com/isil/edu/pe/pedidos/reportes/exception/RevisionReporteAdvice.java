package com.isil.edu.pe.pedidos.reportes.exception;

import com.isil.edu.pe.pedidos.reportes.controller.RevisionReporteController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = RevisionReporteController.class)
public class RevisionReporteAdvice {
  @ExceptionHandler(IllegalArgumentException.class)
  public ProblemDetail invalido(IllegalArgumentException e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
  }
  @ExceptionHandler(PedidosNoDisponibleException.class)
  public ProblemDetail noDisponible(PedidosNoDisponibleException e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
  }
}
