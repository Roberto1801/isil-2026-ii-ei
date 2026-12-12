package com.isil.edu.pe.spedidos.controller;

import com.isil.edu.pe.spedidos.client.supervision.EstadisticasRevisionView;
import com.isil.edu.pe.spedidos.client.supervision.SupervisionClient;
import com.isil.edu.pe.spedidos.client.supervision.SupervisionException;
import java.util.List;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class SupervisionSecurityTest {
  @Autowired WebApplicationContext context;
  @MockitoBean SupervisionClient client;
  MockMvc mvc;

  @BeforeEach void preparar() {
    mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    when(client.listar(null)).thenReturn(List.of());
    when(client.estadisticas()).thenReturn(new EstadisticasRevisionView());
  }

  @Test void anonimoRequiereAutenticacion() throws Exception {
    mvc.perform(get("/supervision/pedidos")).andExpect(status().is3xxRedirection());
    verifyNoInteractions(client);
  }

  @ParameterizedTest @ValueSource(strings = {"OPERADOR", "CONSULTA"})
  void ambosRolesConsultanYModeloRestringeFormulario(String rol) throws Exception {
    mvc.perform(get("/supervision/pedidos").with(user("usuario-prueba").roles(rol)))
        .andExpect(status().isOk()).andExpect(view().name("supervision-pedidos"))
        .andExpect(model().attribute("puedeRevisar", rol.equals("OPERADOR")))
        .andExpect(model().attributeExists("pedidos", "resumen"));
  }

  @Test void consultaNoPuedeRevisarAunqueTengaCsrf() throws Exception {
    mvc.perform(post("/supervision/pedidos/1/revisar").with(user("consulta").roles("CONSULTA"))
        .with(csrf()).param("observacion", "Conforme")).andExpect(status().isForbidden());
    verifyNoInteractions(client);
  }

  @Test void operadorSinCsrfNoPuedeRevisar() throws Exception {
    mvc.perform(post("/supervision/pedidos/1/revisar").with(user("operador").roles("OPERADOR"))
        .param("observacion", "Conforme")).andExpect(status().isForbidden());
    verifyNoInteractions(client);
  }

  @Test void operadorConCsrfUsaPrgYMensajeExito() throws Exception {
    mvc.perform(post("/supervision/pedidos/1/revisar").with(user("operador").roles("OPERADOR"))
        .with(csrf()).param("observacion", "Conforme"))
        .andExpect(status().isSeeOther()).andExpect(redirectedUrl("/supervision/pedidos"))
        .andExpect(flash().attributeExists("exito"));
    verify(client).revisar(1, "Conforme");
  }

  @ParameterizedTest @ValueSource(ints = {400, 404, 409, 503})
  void erroresDeRevisionUsanPrgYMensajeSeguro(int status) throws Exception {
    var error = new SupervisionException(status);
    doThrow(error).when(client).revisar(1, "Conforme");
    mvc.perform(post("/supervision/pedidos/1/revisar").with(user("operador").roles("OPERADOR"))
        .with(csrf()).param("observacion", "Conforme"))
        .andExpect(status().isSeeOther()).andExpect(redirectedUrl("/supervision/pedidos"))
        .andExpect(flash().attribute("error", error.getMessage()));
  }

  @Test void indisponibilidadDeConsultaMuestra503SinEstadisticasFalsas() throws Exception {
    when(client.listar(null)).thenThrow(new SupervisionException(503));
    mvc.perform(get("/supervision/pedidos").with(user("consulta").roles("CONSULTA")))
        .andExpect(status().isServiceUnavailable()).andExpect(view().name("supervision-pedidos"))
        .andExpect(model().attributeExists("error")).andExpect(model().attributeDoesNotExist("resumen"));
  }
}
