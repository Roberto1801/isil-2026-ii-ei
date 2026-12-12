package com.isil.pe.controller;

import com.isil.pe.controller.dto.CrearRevisionRequest;
import com.isil.pe.controller.dto.PedidoRevisionDto;
import com.isil.pe.controller.dto.RevisionCreadaDto;
import com.isil.pe.service.PedidoRevisionService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/pedidos")
public class PedidoRevisionController {
  private final PedidoRevisionService service;

  public PedidoRevisionController(PedidoRevisionService service) { this.service = service; }

  @PostMapping("/{id}/revisiones")
  @ResponseStatus(HttpStatus.CREATED)
  public RevisionCreadaDto revisar(@PathVariable long id, @RequestBody CrearRevisionRequest request) {
    return service.revisar(id, request.observacion());
  }

  @GetMapping("/revisiones")
  public List<PedidoRevisionDto> listar(@RequestParam(required = false) String estado) {
    return service.listar(estado);
  }
}
