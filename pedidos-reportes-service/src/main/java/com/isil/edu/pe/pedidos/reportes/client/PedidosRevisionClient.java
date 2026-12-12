package com.isil.edu.pe.pedidos.reportes.client;

import com.isil.edu.pe.pedidos.reportes.controller.dto.PedidoRevisionDto;
import com.isil.edu.pe.pedidos.reportes.exception.PedidosNoDisponibleException;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class PedidosRevisionClient {
  private final RestClient http;

  public PedidosRevisionClient(@Qualifier("pedidosRevisionHttpClient") RestClient http) {
    this.http = http;
  }

  public List<PedidoRevisionDto> listar(String estado) {
    try {
      var resultado = http.get().uri(builder -> builder.path("/api/v1/pedidos/revisiones")
          .queryParamIfPresent("estado", Optional.ofNullable(estado)).build())
          .retrieve().body(new ParameterizedTypeReference<List<PedidoRevisionDto>>() { });
      if (resultado == null) throw new PedidosNoDisponibleException();
      return resultado;
    } catch (RestClientException e) {
      throw new PedidosNoDisponibleException();
    }
  }
}
