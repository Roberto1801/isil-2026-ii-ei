package com.isil.edu.pe.pedidos.reportes.controller;

import com.isil.edu.pe.pedidos.reportes.client.PedidosRevisionClient;
import com.isil.edu.pe.pedidos.reportes.exception.RevisionReporteAdvice;
import com.isil.edu.pe.pedidos.reportes.service.RevisionReporteService;
import java.io.IOException;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RevisionReporteContractTest {
  private static final String CONTEXT = "/pedidos-reportes-service";
  private static final String API = CONTEXT + "/api/v1/pedidos";
  private static final String UPSTREAM = "http://pedidos.test/api/v1/pedidos/revisiones";
  private static final String PEDIDO = """
      {"pedidoId":1,"cliente":"Ana","productoCodigo":"P1","total":20,
       "revisado":true,"observacion":"Conforme","fechaRevision":"2026-12-12T10:30:00"}
      """;
  MockRestServiceServer server;
  MockMvc mvc;

  @BeforeEach void preparar() {
    var builder = RestClient.builder().baseUrl("http://pedidos.test");
    server = MockRestServiceServer.bindTo(builder).build();
    var service = new RevisionReporteService(new PedidosRevisionClient(builder.build()));
    mvc = MockMvcBuilders.standaloneSetup(new RevisionReporteController(service))
        .setControllerAdvice(new RevisionReporteAdvice()).build();
  }
  @AfterEach void verificar() { server.verify(); }

  @ParameterizedTest @NullSource @ValueSource(strings = {"PENDIENTE", "REVISADO"})
  void consultaHttpConservaFiltroYDto(String estado) throws Exception {
    server.expect(requestTo(UPSTREAM + (estado == null ? "" : "?estado=" + estado)))
        .andExpect(method(HttpMethod.GET)).andRespond(withSuccess("[" + PEDIDO + "]", MediaType.APPLICATION_JSON));
    var request = get(API + "/revisiones").contextPath(CONTEXT);
    if (estado != null) request.param("estado", estado);
    mvc.perform(request).andExpect(status().isOk()).andExpect(jsonPath("$[0].pedidoId").value(1))
        .andExpect(jsonPath("$[0].cliente").value("Ana"))
        .andExpect(jsonPath("$[0].productoCodigo").value("P1"))
        .andExpect(jsonPath("$[0].total").value(20))
        .andExpect(jsonPath("$[0].revisado").value(true))
        .andExpect(jsonPath("$[0].observacion").value("Conforme"))
        .andExpect(jsonPath("$[0].fechaRevision").value("2026-12-12T10:30:00"));
  }

  @Test void filtroInvalidoDevuelve400SinHttp() throws Exception {
    mvc.perform(get(API + "/revisiones").contextPath(CONTEXT).param("estado", "OTRO"))
        .andExpect(status().isBadRequest());
  }

  @Test void estadisticasUsanConsultaSinFiltroYRedondean() throws Exception {
    server.expect(requestTo(UPSTREAM)).andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("[" + PEDIDO + "," + PEDIDO.replace("true", "false") + ","
            + PEDIDO.replace("true", "false") + "]", MediaType.APPLICATION_JSON));
    mvc.perform(get(API + "/estadisticas/revisiones").contextPath(CONTEXT))
        .andExpect(status().isOk()).andExpect(jsonPath("$.totalPedidos").value(3))
        .andExpect(jsonPath("$.totalRevisados").value(1))
        .andExpect(jsonPath("$.totalPendientes").value(2))
        .andExpect(jsonPath("$.porcentajeRevisado").value(33.33));
  }

  @Test void estadisticasVaciasDevuelvenCeros() throws Exception {
    server.expect(requestTo(UPSTREAM)).andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
    mvc.perform(get(API + "/estadisticas/revisiones").contextPath(CONTEXT))
        .andExpect(status().isOk()).andExpect(jsonPath("$.totalPedidos").value(0))
        .andExpect(jsonPath("$.totalRevisados").value(0))
        .andExpect(jsonPath("$.totalPendientes").value(0))
        .andExpect(jsonPath("$.porcentajeRevisado").value(0));
  }

  @Test void conexionFallidaDevuelve503() throws Exception {
    server.expect(requestTo(UPSTREAM)).andRespond(withException(new IOException("conexion de prueba")));
    mvc.perform(get(API + "/revisiones").contextPath(CONTEXT)).andExpect(status().isServiceUnavailable());
  }

  @Test void upstream503NoSeConvierteEnEstadisticasCero() throws Exception {
    server.expect(requestTo(UPSTREAM)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
    mvc.perform(get(API + "/estadisticas/revisiones").contextPath(CONTEXT))
        .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.totalPedidos").doesNotExist());
  }
}
