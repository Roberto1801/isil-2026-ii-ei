package com.isil.edu.pe.pedidos.reportes.controller;

import com.isil.edu.pe.pedidos.reportes.controller.dto.EstadisticasRevisionDto;
import com.isil.edu.pe.pedidos.reportes.controller.dto.PedidoRevisionDto;
import com.isil.edu.pe.pedidos.reportes.service.RevisionReporteService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/pedidos")
public class RevisionReporteController {
  private final RevisionReporteService service;
  public RevisionReporteController(RevisionReporteService service) { this.service = service; }

  @GetMapping("/revisiones")
  public List<PedidoRevisionDto> listar(@RequestParam(required = false) String estado) {
    return service.listar(estado);
  }

  @GetMapping("/estadisticas/revisiones")
  public EstadisticasRevisionDto estadisticas() { return service.estadisticas(); }
}
