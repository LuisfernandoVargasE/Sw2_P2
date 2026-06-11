package com.aguapago.usuarios.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO para resultados de reportes en formato GraphQL
 * Adaptador para mapear ReporteResultado a GraphQL
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReporteResultadoGraphQL {
    private String consultaOriginal;
    private String consultaInterpretada;
    private String tipoReporte;
    private String datos; // JSON string
    private ReporteResumenDTO resumen;
    private String mensaje;
    private boolean exito;
    
    /**
     * Convierte un ReporteResultado a ReporteResultadoGraphQL
     */
    public static ReporteResultadoGraphQL from(ReporteResultado resultado) {
        ReporteResultadoGraphQL graphQLResultado = new ReporteResultadoGraphQL();
        graphQLResultado.setConsultaOriginal(resultado.getConsultaOriginal());
        graphQLResultado.setConsultaInterpretada(resultado.getConsultaInterpretada());
        graphQLResultado.setTipoReporte(resultado.getTipoReporte());
        graphQLResultado.setDatos(resultado.getDatosJson());
        graphQLResultado.setResumen(resultado.getResumenFormateado());
        graphQLResultado.setMensaje(resultado.getMensaje());
        graphQLResultado.setExito(resultado.isExito());
        return graphQLResultado;
    }
}

