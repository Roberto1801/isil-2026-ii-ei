package com.isil.edu.pe.spedidos.client.supervision;

import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class SupervisionClient {
  private final RestClient http;
  public SupervisionClient(@Qualifier("pedidosGatewayClient") RestClient http) { this.http = http; }

  public List<PedidoRevisionView> listar(String estado) {
    if (estado != null && !estado.equals("PENDIENTE") && !estado.equals("REVISADO")) {
      throw new SupervisionException(400);
    }
    try {
      var resultado = http.get().uri(builder -> builder.path("/api/v1/reportes/revisiones")
          .queryParamIfPresent("estado", Optional.ofNullable(estado)).build())
          .retrieve().body(new ParameterizedTypeReference<List<PedidoRevisionView>>() { });
      if (resultado == null) throw new SupervisionException(503);
      return resultado;
    } catch (RestClientException e) { throw traducir(e); }
  }

  public EstadisticasRevisionView estadisticas() {
    try {
      var resultado = http.get().uri("/api/v1/reportes/estadisticas/revisiones")
          .retrieve().body(EstadisticasRevisionView.class);
      if (resultado == null) throw new SupervisionException(503);
      return resultado;
    } catch (RestClientException e) { throw traducir(e); }
  }

  public void revisar(long id, String observacion) {
    if (id <= 0 || observacion == null || observacion.isBlank() || observacion.strip().length() > 500) {
      throw new SupervisionException(400);
    }
    try {
      http.post().uri("/api/v1/pedidos/{id}/revisiones", id).contentType(MediaType.APPLICATION_JSON)
          .body(new RevisionRequest(observacion.strip())).retrieve().toBodilessEntity();
    } catch (RestClientException e) { throw traducir(e); }
  }

  private SupervisionException traducir(RestClientException e) {
    if (e instanceof RestClientResponseException response) {
      int status = response.getStatusCode().value();
      if (status == 400 || status == 404 || status == 409) return new SupervisionException(status);
    }
    return new SupervisionException(503);
  }

  private record RevisionRequest(String observacion) { }
}
