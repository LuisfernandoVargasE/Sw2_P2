package com.aguapago.usuarios.dto;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * DTO para resultados de reportes dinámicos
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReporteResultado {
    private String consultaOriginal;
    private String consultaInterpretada;
    private String tipoReporte;
    private List<Map<String, Object>> datos;
    private Map<String, Object> resumen;
    private String mensaje;
    private boolean exito;
    
    private static final ObjectMapper objectMapper = new ObjectMapper();
    
    /**
     * Convierte los datos a JSON string para GraphQL
     */
    public String getDatosJson() {
        try {
            return datos != null ? objectMapper.writeValueAsString(datos) : "[]";
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }
    
    /**
     * Convierte el resumen a ReporteResumenDTO para GraphQL
     */
    public ReporteResumenDTO getResumenFormateado() {
        if (resumen == null) {
            return null;
        }
        
        ReporteResumenDTO resumenDTO = new ReporteResumenDTO();
        if (resumen.containsKey("total")) {
            Object total = resumen.get("total");
            if (total instanceof Number) {
                resumenDTO.setTotal(((Number) total).intValue());
            }
        }
        if (resumen.containsKey("totalMonto")) {
            Object totalMonto = resumen.get("totalMonto");
            if (totalMonto instanceof Number) {
                resumenDTO.setTotalMonto(((Number) totalMonto).doubleValue());
            }
        }
        if (resumen.containsKey("clientesConFacturasPendientes")) {
            Object clientes = resumen.get("clientesConFacturasPendientes");
            if (clientes instanceof Number) {
                resumenDTO.setClientesConFacturasPendientes(((Number) clientes).intValue());
            }
        }
        if (resumen.containsKey("porRol")) {
            Object porRol = resumen.get("porRol");
            resumenDTO.setPorRol(porRol != null ? porRol.toString() : null);
        }
        
        return resumenDTO;
    }
}

