package com.isil.edu.pe.spedidos.controller;

import com.isil.edu.pe.spedidos.client.supervision.SupervisionClient;
import com.isil.edu.pe.spedidos.client.supervision.SupervisionException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.view.RedirectView;

@Controller
@RequestMapping("/supervision/pedidos")
public class SupervisionController {
  private final SupervisionClient client;
  public SupervisionController(SupervisionClient client) { this.client = client; }

  @GetMapping
  public String listar(@RequestParam(required = false) String estado, Model model,
      HttpServletRequest request, HttpServletResponse response) {
    String filtro = estado == null || estado.isEmpty() ? null : estado;
    model.addAttribute("estado", filtro);
    model.addAttribute("puedeRevisar", request.isUserInRole("OPERADOR"));
    try {
      var pedidos = client.listar(filtro);
      var resumen = client.estadisticas();
      model.addAttribute("pedidos", pedidos);
      model.addAttribute("resumen", resumen);
    } catch (SupervisionException e) {
      response.setStatus(e.getStatus());
      model.addAttribute("pedidos", List.of());
      model.addAttribute("error", e.getMessage());
    }
    return "supervision-pedidos";
  }

  @PostMapping("/{id}/revisar")
  public RedirectView revisar(@PathVariable long id, @RequestParam(required = false) String observacion,
      RedirectAttributes flash) {
    try {
      client.revisar(id, observacion);
      flash.addFlashAttribute("exito", "La revision del pedido #" + id + " fue registrada.");
    } catch (SupervisionException e) {
      flash.addFlashAttribute("error", e.getMessage());
    }
    var redirect = new RedirectView("/supervision/pedidos", true);
    redirect.setStatusCode(HttpStatus.SEE_OTHER);
    return redirect;
  }
}
