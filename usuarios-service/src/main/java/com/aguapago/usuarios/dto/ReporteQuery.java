package com.aguapago.usuarios.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * DTO para consultas de reportes dinámicos
 * Representa una consulta en lenguaje natural o parametrizada
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReporteQuery {
    private String consulta; // Consulta en lenguaje natural
    private String tipoReporte; // Tipo de reporte: usuarios, clientes, facturas, pagos
    private Map<String, Object> parametros; // Parámetros adicionales
    private String formato; // Formato de salida: json, pdf, excel
}

