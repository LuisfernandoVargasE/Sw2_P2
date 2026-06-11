package com.aguapago.usuarios.controller;

import com.aguapago.usuarios.dto.ReporteQuery;
import com.aguapago.usuarios.dto.ReporteResultado;
import com.aguapago.usuarios.dto.ReporteResultadoGraphQL;
import com.aguapago.usuarios.service.AuthService;
import com.aguapago.usuarios.service.ReporteService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.HashMap;
import java.util.Map;

/**
 * Resolver GraphQL para Reportes Dinámicos con Agente Inteligente
 * 
 * Este resolver expone la funcionalidad del Agente Inteligente de Reportes Dinámicos
 * que permite generar reportes mediante consultas en lenguaje natural.
 * 
 * El agente inteligente:
 * - Procesa consultas en lenguaje natural (español)
 * - Se conecta directamente a las bases de datos
 * - Genera reportes dinámicos personalizados
 * - Integra múltiples microservicios
 * 
 * Ejemplo de consulta:
 * "mostrar clientes que no han pagado"
 * "usuarios activos"
 * "facturas pendientes"
 */
@Controller
public class ReporteResolver {

    @Autowired
    private ReporteService reporteService;

    @Autowired
    private AuthService authService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Genera un reporte dinámico basado en una consulta
     * Requiere: Rol ADMIN
     * GraphQL: generarReporte(consulta: String!, tipoReporte: String, parametros: String, formato: String, usuarioEmail: String!): ReporteResultado!
     */
    @QueryMapping
    public ReporteResultadoGraphQL generarReporte(
            @Argument String consulta,
            @Argument String tipoReporte,
            @Argument String parametros,
            @Argument String formato,
            @Argument String usuarioEmail) {
        
        // Validar que sea ADMIN
        if (!authService.tieneRol(usuarioEmail, "ADMIN")) {
            ReporteResultado resultado = new ReporteResultado();
            resultado.setExito(false);
            resultado.setMensaje("Solo los administradores pueden generar reportes");
            return ReporteResultadoGraphQL.from(resultado);
        }
        
        // Parsear parámetros desde JSON string
        Map<String, Object> parametrosMap = new HashMap<>();
        if (parametros != null && !parametros.trim().isEmpty()) {
            try {
                parametrosMap = objectMapper.readValue(parametros, new TypeReference<Map<String, Object>>() {});
            } catch (Exception e) {
                // Si falla el parsing, usar mapa vacío
                parametrosMap = new HashMap<>();
            }
        }
        
        // Crear objeto de consulta
        ReporteQuery query = new ReporteQuery();
        query.setConsulta(consulta);
        query.setTipoReporte(tipoReporte);
        query.setParametros(parametrosMap);
        query.setFormato(formato != null ? formato : "json");
        
        // Procesar consulta
        ReporteResultado resultado = reporteService.procesarConsulta(query, usuarioEmail);
        return ReporteResultadoGraphQL.from(resultado);
    }
}

