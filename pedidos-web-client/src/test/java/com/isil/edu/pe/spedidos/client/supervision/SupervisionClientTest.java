package com.isil.edu.pe.spedidos.client.supervision;

import java.beans.Introspector;
import java.io.IOException;
import java.util.Arrays;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class SupervisionClientTest {
  private static final String GATEWAY = "http://localhost:18080";
  MockRestServiceServer server;
  SupervisionClient client;

  @BeforeEach void preparar() {
    var builder = RestClient.builder().baseUrl(GATEWAY);
    server = MockRestServiceServer.bindTo(builder).build();
    client = new SupervisionClient(builder.build());
  }
  @AfterEach void verificar() { server.verify(); }

  @Test void consultasYRevisionUsanRutasGatewayYJavaBeans() throws Exception {
    server.expect(requestTo(GATEWAY + "/api/v1/reportes/revisiones?estado=PENDIENTE"))
        .andExpect(method(HttpMethod.GET)).andRespond(withSuccess("""
            [{"pedidoId":1,"cliente":"Ana","productoCodigo":"P1","total":20,
              "revisado":false,"observacion":null,"fechaRevision":null}]
            """, MediaType.APPLICATION_JSON));
    server.expect(requestTo(GATEWAY + "/api/v1/reportes/estadisticas/revisiones"))
        .andExpect(method(HttpMethod.GET)).andRespond(withSuccess("""
            {"totalPedidos":1,"totalRevisados":0,"totalPendientes":1,"porcentajeRevisado":0}
            """, MediaType.APPLICATION_JSON));
    server.expect(requestTo(GATEWAY + "/api/v1/pedidos/1/revisiones"))
        .andExpect(method(HttpMethod.POST)).andExpect(content().json("{\"observacion\":\"Conforme\"}"))
        .andRespond(withStatus(HttpStatusCode.valueOf(201)));
    var pedido = client.listar("PENDIENTE").getFirst();
    assertEquals(1, pedido.getPedidoId());
    assertEquals("Ana", pedido.getCliente());
    assertFalse(pedido.isRevisado());
    assertNull(pedido.getObservacion());
    assertNull(pedido.getFechaRevision());
    assertEquals(1, client.estadisticas().getTotalPendientes());
    client.revisar(1, "  Conforme  ");
    var propiedades = Arrays.stream(Introspector.getBeanInfo(PedidoRevisionView.class).getPropertyDescriptors())
        .filter(p -> p.getReadMethod() != null).map(p -> p.getName()).toList();
    assertTrue(propiedades.containsAll(Arrays.asList("pedidoId", "cliente", "productoCodigo", "total",
        "revisado", "observacion", "fechaRevision")));
  }

  @Test void ausenciaDeFiltroNoEnviaEstado() {
    server.expect(requestTo(GATEWAY + "/api/v1/reportes/revisiones"))
        .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
    assertTrue(client.listar(null).isEmpty());
  }

  @ParameterizedTest @ValueSource(ints = {400, 404, 409, 503, 500})
  void traduceErroresSinExponerRespuestaNiReintentarPost(int status) {
    server.expect(requestTo(GATEWAY + "/api/v1/pedidos/1/revisiones"))
        .andRespond(withStatus(HttpStatusCode.valueOf(status)).body("detalle SQL interno que no debe mostrarse"));
    var error = assertThrows(SupervisionException.class, () -> client.revisar(1, "Conforme"));
    assertEquals(status == 500 ? 503 : status, error.getStatus());
    assertFalse(error.getMessage().contains("SQL"));
  }

  @Test void timeoutNoReintentaPostYAdvierteResultadoIncierto() {
    server.expect(requestTo(GATEWAY + "/api/v1/pedidos/1/revisiones"))
        .andRespond(withException(new IOException("timeout de prueba")));
    var error = assertThrows(SupervisionException.class, () -> client.revisar(1, "Conforme"));
    assertEquals(503, error.getStatus());
    assertTrue(error.getMessage().contains("antes de volver"));
  }

  @Test void invalidaDatosSinRealizarHttp() {
    assertEquals(400, assertThrows(SupervisionException.class, () -> client.listar("OTRO")).getStatus());
    assertThrows(SupervisionException.class, () -> client.revisar(0, "Conforme"));
    assertThrows(SupervisionException.class, () -> client.revisar(1, "  "));
    assertThrows(SupervisionException.class, () -> client.revisar(1, null));
  }
}
