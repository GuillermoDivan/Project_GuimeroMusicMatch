package com.c1632mjava.c1632mjava.Domain.Dtos.ReportedMessage;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ReportedMessageCreateDto(
    @NotNull(message = "El ID del mensaje no puede ser nulo.")
    @Min(message = "El ID del mensaje no puede ser menor a 1.", value = 1)
    Long messageId,
    @NotNull(message = "El motivo del reporte no puede ser nulo.")
    @NotBlank(message = "El motivo del reporte no puede estar vacío.")
    String reason) {
}
