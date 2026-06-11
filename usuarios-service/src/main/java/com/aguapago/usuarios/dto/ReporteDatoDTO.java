package com.aguapago.usuarios.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO para datos de reporte (clave-valor)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReporteDatoDTO {
    private String clave;
    private String valor;
}

