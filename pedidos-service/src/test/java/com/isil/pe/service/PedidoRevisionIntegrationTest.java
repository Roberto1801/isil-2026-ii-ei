package com.isil.pe.service;

import com.isil.pe.controller.PedidoApiAdvice;
import com.isil.pe.controller.PedidoRevisionController;
import com.isil.pe.entity.Pedido;
import com.isil.pe.exception.PedidoRevisionException;
import com.isil.pe.repository.PedidoRevisionJdbcRepository;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Sin @Transactional en la prueba: cada llamada debe terminar su propio commit/rollback.
// El contexto solo contiene JDBC local; no crea clientes HTTP, Eureka ni servidores.
@SpringJUnitConfig(PedidoRevisionIntegrationTest.Config.class)
class PedidoRevisionIntegrationTest {
  @Configuration
  @EnableTransactionManagement
  static class Config {
    @Bean DataSource dataSource() {
      return new DriverManagerDataSource(
          "jdbc:h2:mem:ei_revision;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
    }
    @Bean JdbcTemplate jdbcTemplate(DataSource ds) { return new JdbcTemplate(ds); }
    @Bean JdbcTransactionManager transactionManager(DataSource ds) { return new JdbcTransactionManager(ds); }
    @Bean PedidoRevisionJdbcRepository repository(JdbcTemplate jdbc) { return new PedidoRevisionJdbcRepository(jdbc); }
    @Bean PedidoRevisionService service(PedidoRevisionJdbcRepository repository) {
      return new PedidoRevisionService(repository);
    }
  }

  @Autowired DataSource dataSource;
  @Autowired JdbcTemplate jdbc;
  @Autowired PedidoRevisionService service;
  @MockitoSpyBean PedidoRevisionJdbcRepository repository;
  MockMvc mvc;

  @BeforeEach
  void preparar() {
    new ResourceDatabasePopulator(new ClassPathResource("revision-schema.sql")).execute(dataSource);
    jdbc.update("DELETE FROM pedido_revision");
    jdbc.update("DELETE FROM pedido");
    insertarPedido(1);
    mvc = MockMvcBuilders.standaloneSetup(new PedidoRevisionController(service))
        .setControllerAdvice(new PedidoApiAdvice()).build();
  }

  private void insertarPedido(long id) {
    jdbc.update("""
        INSERT INTO pedido(id,cliente,producto_codigo,producto_nombre,precio_unitario,cantidad,total,fecha)
        VALUES (?,'Ana','P1','Producto',10,2,20,CURRENT_TIMESTAMP)
        """, id);
  }

  @Test
  void revisionValidaConfirmaCommitYPersistencia() throws Exception {
    assertFalse(new Pedido().isRevisado());
    assertFalse(jdbc.queryForObject("SELECT revisado FROM pedido WHERE id=1", Boolean.class));
    assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
    var result = service.revisar(1, "  Conforme  ");
    assertEquals(1L, result.pedidoId());
    assertTrue(result.revisado());
    assertEquals("Conforme", result.observacion());
    assertNotNull(result.fechaRevision());
    assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
    // Conexion nueva e independiente, despues de salir del proxy transaccional.
    try (var connection = dataSource.getConnection();
         var statement = connection.prepareStatement("""
             SELECT p.revisado, p.cantidad, p.total, r.observacion, r.fecha_revision
             FROM pedido p JOIN pedido_revision r ON r.pedido_id=p.id WHERE p.id=?
             """)) {
      assertTrue(connection.getAutoCommit());
      statement.setLong(1, 1);
      try (var rows = statement.executeQuery()) {
        assertTrue(rows.next());
        assertTrue(rows.getBoolean("revisado"));
        assertEquals("Conforme", rows.getString("observacion"));
        assertEquals(result.fechaRevision(), rows.getTimestamp("fecha_revision").toLocalDateTime());
        assertEquals(2, rows.getInt("cantidad"));
        assertEquals(0, new java.math.BigDecimal("20").compareTo(rows.getBigDecimal("total")));
        assertFalse(rows.next());
      }
    }
    assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM pedido_revision", Integer.class));
  }

  @Test
  void falloRealDelInsertRevierteUpdate() throws Exception {
    // Inconsistencia deliberada SOLO en H2 para que falle el INSERT por UNIQUE.
    jdbc.update("INSERT INTO pedido_revision(pedido_id,observacion,fecha_revision) VALUES(1,'Anterior',CURRENT_TIMESTAMP)");
    Timestamp original = jdbc.queryForObject("SELECT fecha_revision FROM pedido_revision", Timestamp.class);
    AtomicBoolean updateObservado = new AtomicBoolean();
    doAnswer(invocation -> {
      assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
      assertTrue(jdbc.queryForObject("SELECT revisado FROM pedido WHERE id=1", Boolean.class));
      updateObservado.set(true);
      return invocation.callRealMethod(); // JDBC real: no se simula la excepcion.
    }).when(repository).insertar(eq(1L), eq("Nueva"), any(LocalDateTime.class));

    var error = assertThrows(PedidoRevisionException.class, () -> service.revisar(1, "Nueva"));
    assertEquals(PedidoRevisionException.Motivo.YA_REVISADO, error.getMotivo());
    assertTrue(updateObservado.get(), "El UPDATE debe haberse ejecutado antes del INSERT fallido");
    assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
    try (var connection = dataSource.getConnection(); var statement = connection.createStatement();
         var rows = statement.executeQuery("SELECT revisado FROM pedido WHERE id=1")) {
      assertTrue(rows.next());
      assertFalse(rows.getBoolean(1), "El UPDATE real debe quedar revertido");
    }
    assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM pedido_revision", Integer.class));
    assertEquals("Anterior", jdbc.queryForObject("SELECT observacion FROM pedido_revision", String.class));
    assertEquals(original, jdbc.queryForObject("SELECT fecha_revision FROM pedido_revision", Timestamp.class));
  }

  @Test
  void contratoHttpRechazaDuplicadoYDatosInvalidos() throws Exception {
    insertarPedido(2);
    mvc.perform(post("/api/v1/pedidos/1/revisiones").contentType("application/json")
        .content("{\"observacion\":\"Conforme\"}"))
        .andExpect(status().isCreated()).andExpect(jsonPath("$.pedidoId").value(1))
        .andExpect(jsonPath("$.revisado").value(true))
        .andExpect(jsonPath("$.observacion").value("Conforme"))
        .andExpect(jsonPath("$.fechaRevision").isNotEmpty());
    mvc.perform(post("/api/v1/pedidos/1/revisiones").contentType("application/json")
        .content("{\"observacion\":\"Otra\"}"))
        .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
    for (String body : new String[]{"{}", "{\"observacion\":\"   \"}", "{\"observacion\":null}"}) {
      mvc.perform(post("/api/v1/pedidos/2/revisiones").contentType("application/json").content(body))
          .andExpect(status().isBadRequest());
    }
    mvc.perform(post("/api/v1/pedidos/0/revisiones").contentType("application/json")
        .content("{\"observacion\":\"Conforme\"}")).andExpect(status().isBadRequest());
    mvc.perform(post("/api/v1/pedidos/99/revisiones").contentType("application/json")
        .content("{\"observacion\":\"Conforme\"}")).andExpect(status().isNotFound());
    mvc.perform(get("/api/v1/pedidos/revisiones"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].cliente").value("Ana"))
        .andExpect(jsonPath("$[0].productoCodigo").value("P1"))
        .andExpect(jsonPath("$[0].total").value(20.0));
    mvc.perform(get("/api/v1/pedidos/revisiones").param("estado", "PENDIENTE"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].pedidoId").value(2))
        .andExpect(jsonPath("$[0].revisado").value(false))
        .andExpect(jsonPath("$[0].observacion").value(nullValue()))
        .andExpect(jsonPath("$[0].fechaRevision").value(nullValue()));
    mvc.perform(get("/api/v1/pedidos/revisiones").param("estado", "REVISADO"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].pedidoId").value(1))
        .andExpect(jsonPath("$[0].revisado").value(true));
    mvc.perform(get("/api/v1/pedidos/revisiones").param("estado", "OTRO"))
        .andExpect(status().isBadRequest());
    assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM pedido_revision", Integer.class));
    assertEquals("Conforme", jdbc.queryForObject("SELECT observacion FROM pedido_revision", String.class));
    assertFalse(jdbc.queryForObject("SELECT revisado FROM pedido WHERE id=2", Boolean.class));
  }
}
