package com.aguapago.usuarios.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO para resumen de reporte
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReporteResumenDTO {
    private Integer total;
    private Double totalMonto;
    private Integer clientesConFacturasPendientes;
    private String porRol;
}

