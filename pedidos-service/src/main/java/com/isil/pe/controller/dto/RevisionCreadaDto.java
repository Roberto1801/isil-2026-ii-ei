package com.isil.pe.controller.dto;

import java.time.LocalDateTime;

public record RevisionCreadaDto(long pedidoId, boolean revisado, String observacion,
                               LocalDateTime fechaRevision) { }
