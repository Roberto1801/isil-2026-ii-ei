package com.isil.pe;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.support.RouterFunctionMapping;
import org.springframework.web.util.ServletRequestPathUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.rewritePath;

// Solo selecciona handlers y aplica el rewrite: nunca ejecuta HTTP ni inicia un servidor.
@SpringBootTest
@ActiveProfiles("test")
class RevisionRoutesTest {
  @Autowired @Qualifier("routerFunctionMapping") RouterFunctionMapping mapping;
  @Autowired Environment env;

  private boolean enruta(String method, String path) throws Exception {
    var request = new MockHttpServletRequest(method, path);
    ServletRequestPathUtils.parseAndCache(request);
    return mapping.getHandler(request) != null;
  }

  @Test void publicaPostRevisionYConservaPedidos() throws Exception {
    assertTrue(enruta("POST", "/api/v1/pedidos/1/revisiones"));
    assertTrue(enruta("GET", "/api/v1/pedidos"));
    assertTrue(enruta("POST", "/api/v1/pedidos"));
    assertEquals("lb://pedidos-service", env.getProperty("spring.cloud.gateway.server.webmvc.routes[0].uri"));
    assertFalse(env.getProperty("spring.cloud.loadbalancer.retry.enabled", Boolean.class, true));
  }

  @Test void noPublicaGetInternoNiReservaStock() throws Exception {
    assertFalse(enruta("GET", "/api/v1/pedidos/revisiones"));
    assertFalse(enruta("GET", "/api/v1/pedidos/1/revisiones"));
    assertFalse(enruta("POST", "/api/v1/inventario/reservas"));
    assertFalse(enruta("POST", "/api/v1/inventario/productos/codigo/P1/reservar"));
    assertFalse(enruta("POST", "/api/v1/reportes/revisiones"));
    assertTrue(enruta("GET", "/api/v1/inventario/productos"));
    assertTrue(enruta("GET", "/api/v1/inventario/productos/codigo/P1/stock"));
  }

  @Test void reportesConservanContextoYQueryAlReescribir() throws Exception {
    String rule = env.getRequiredProperty("spring.cloud.gateway.server.webmvc.routes[2].filters[0]");
    String[] args = rule.substring("RewritePath=".length()).split(",", 2);
    for (String suffix : List.of("/revisiones", "/estadisticas/revisiones")) {
      String path = "/api/v1/reportes" + suffix;
      assertTrue(enruta("GET", path));
      var request = new MockHttpServletRequest("GET", path);
      request.setQueryString("estado=PENDIENTE");
      ServletRequestPathUtils.parseAndCache(request);
      var rewritten = rewritePath(args[0].trim(), args[1].trim()).apply(ServerRequest.create(request, List.of()));
      assertEquals("/pedidos-reportes-service/api/v1/pedidos" + suffix, rewritten.uri().getPath());
      assertEquals("estado=PENDIENTE", rewritten.uri().getQuery());
    }
  }
}
