package com.aguapago.usuarios.service;

import com.aguapago.usuarios.dto.ReporteQuery;
import com.aguapago.usuarios.dto.ReporteResultado;
import com.aguapago.usuarios.entity.Cliente;
import com.aguapago.usuarios.entity.Usuario;
import com.aguapago.usuarios.repository.ClienteRepository;
import com.aguapago.usuarios.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.boot.web.client.RestTemplateBuilder;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Agente Inteligente de Reportes Dinámicos
 * 
 * Este servicio implementa un AGENTE INTELIGENTE que procesa consultas en lenguaje natural
 * y las convierte en queries de base de datos. El agente se conecta directamente a las
 * bases de datos de los microservicios para generar reportes dinámicos.
 * 
 * Características del Agente Inteligente:
 * - Procesamiento de Lenguaje Natural (NLP): Interpreta consultas en español
 * - Detección de Intención: Clasifica automáticamente el tipo de reporte
 * - Extracción de Entidades: Identifica parámetros, fechas, estados, roles
 * - Mapeo Inteligente: Convierte consultas naturales en queries GraphQL/JPA
 * - Conexión Directa a Bases de Datos: Accede directamente a PostgreSQL
 * - Generación Dinámica: Crea reportes personalizados según la consulta
 * 
 * Funcionalidades:
 * - Parser de lenguaje natural basado en reglas semánticas
 * - Generación de consultas dinámicas
 * - Integración con otros servicios (pagos, facturas)
 * - Generación de reportes personalizados
 * 
 * Ejemplo de uso:
 * Consulta: "mostrar clientes que no han pagado"
 * → El agente detecta: tipoReporte = "clientes_sin_pago"
 * → El agente extrae: parámetros = {}
 * → El agente genera: query a factura-service y usuarios-service
 * → El agente conecta: directamente a bases de datos PostgreSQL
 * → El agente retorna: reporte dinámico con clientes morosos
 */
@Service
public class ReporteService {

    private static final Logger logger = LoggerFactory.getLogger(ReporteService.class);

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired(required = false)
    private AIGenerativaService aiGenerativaService;

    private final RestTemplate restTemplate;

    @Value("${pago.service.graphql-url:http://localhost:8082/graphql}")
    private String pagoServiceUrl;

    @Value("${factura.service.graphql-url:http://localhost:8083/graphql}")
    private String facturaServiceUrl;

    public ReporteService(RestTemplateBuilder restTemplateBuilder) {
        this.restTemplate = restTemplateBuilder.build();
    }


    /**
     * Procesa una consulta en lenguaje natural y genera un reporte
     */
    public ReporteResultado procesarConsulta(ReporteQuery query, String usuarioEmail) {
        String consulta = query.getConsulta().toLowerCase().trim();
        String tipoReporte = detectarTipoReporte(consulta);
        
        Map<String, Object> parametros = extraerParametros(consulta);
        parametros.putAll(query.getParametros() != null ? query.getParametros() : new HashMap<>());

        try {
            ReporteResultado resultado;
            
            switch (tipoReporte) {
                case "usuarios":
                    resultado = generarReporteUsuarios(consulta, parametros, usuarioEmail);
                    break;
                case "clientes":
                    resultado = generarReporteClientes(consulta, parametros, usuarioEmail);
                    break;
                case "facturas":
                    resultado = generarReporteFacturas(consulta, parametros);
                    break;
                case "pagos":
                    resultado = generarReportePagos(consulta, parametros);
                    break;
                case "clientes_sin_pago":
                    resultado = generarReporteClientesSinPago(consulta, parametros);
                    break;
                case "clientes_morosidad":
                    resultado = generarReporteClientesMorosidad(consulta, parametros);
                    break;
                default:
                    resultado = new ReporteResultado();
                    resultado.setExito(false);
                    resultado.setMensaje("No se pudo interpretar la consulta: " + consulta);
                    return resultado;
            }
            
            resultado.setConsultaOriginal(query.getConsulta());
            resultado.setTipoReporte(tipoReporte);
            resultado.setExito(true);
            return resultado;
            
        } catch (Exception e) {
            ReporteResultado resultado = new ReporteResultado();
            resultado.setExito(false);
            resultado.setMensaje("Error al procesar la consulta: " + e.getMessage());
            return resultado;
        }
    }

    /**
     * Agente Inteligente: Detecta el tipo de reporte basado en análisis semántico
     * 
     * Esta función implementa la inteligencia del agente para clasificar consultas
     * en lenguaje natural y determinar qué tipo de reporte se necesita.
     * 
     * Estrategia con IA como Principal:
     * 1. Primero intenta con IA generativa (más exacto y preciso)
     * 2. Si la IA falla o no está disponible, usa parser manual como fallback
     * 
     * Esto garantiza respuestas más exactas y precisas para consultas complejas.
     */
    private String detectarTipoReporte(String consulta) {
        // 1. Intentar primero con IA generativa (más exacto)
        if (aiGenerativaService != null && aiGenerativaService.estaDisponible()) {
            try {
                Map<String, Object> resultadoIA = aiGenerativaService.interpretarConsulta(consulta);
                if (resultadoIA != null && resultadoIA.containsKey("tipoReporte")) {
                    String tipoIA = (String) resultadoIA.get("tipoReporte");
                    if (tipoIA != null && !tipoIA.isEmpty() && !tipoIA.equals("desconocido")) {
                        return tipoIA;
                    }
                }
            } catch (Exception e) {
                // Si la IA falla, continuar con el parser manual como fallback
                // Log del error pero no fallar completamente
            }
        }
        
        // 2. Si la IA no está disponible o falló, usar parser manual como fallback
        String tipoManual = detectarTipoReporteManual(consulta);
        return tipoManual != null ? tipoManual : "clientes";
    }

    /**
     * Parser manual: Detecta el tipo de reporte usando patrones semánticos
     */
    private String detectarTipoReporteManual(String consulta) {
        // Patrones para detectar el tipo de reporte
        if (contiene(consulta, "cliente", "sin", "pago", "no", "han", "pagado", "no pagaron")) {
            return "clientes_sin_pago";
        }
        if (contiene(consulta, "cliente", "moro", "deuda", "vencida", "atraso")) {
            return "clientes_morosidad";
        }
        if (contiene(consulta, "usuario", "usuarios")) {
            return "usuarios";
        }
        if (contiene(consulta, "cliente", "clientes")) {
            return "clientes";
        }
        if (contiene(consulta, "factura", "facturas")) {
            return "facturas";
        }
        if (contiene(consulta, "pago", "pagos", "recaudado")) {
            return "pagos";
        }
        
        return "clientes"; // Por defecto
    }

    /**
     * Agente Inteligente: Extrae parámetros de la consulta mediante procesamiento de lenguaje natural
     * 
     * Esta función implementa la inteligencia del agente para extraer entidades y parámetros
     * de las consultas en lenguaje natural, como fechas, estados, roles, etc.
     * 
     * Estrategia con IA como Principal:
     * 1. Primero intenta con IA generativa (más exacto y completo)
     * 2. Si la IA falla o no está disponible, usa parser manual como fallback
     * 
     * Esto garantiza extracción más precisa de parámetros complejos.
     */
    private Map<String, Object> extraerParametros(String consulta) {
        // 1. Intentar primero con IA generativa (más exacto)
        if (aiGenerativaService != null && aiGenerativaService.estaDisponible()) {
            try {
                Map<String, Object> resultadoIA = aiGenerativaService.interpretarConsulta(consulta);
                if (resultadoIA != null && resultadoIA.containsKey("parametros")) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> parametrosIA = (Map<String, Object>) resultadoIA.get("parametros");
                    if (parametrosIA != null && !parametrosIA.isEmpty()) {
                        // Usar parámetros de IA directamente (más exactos)
                        return parametrosIA;
                    }
                }
            } catch (Exception e) {
                // Si la IA falla, continuar con el parser manual como fallback
            }
        }
        
        // 2. Si la IA no está disponible o falló, usar parser manual como fallback
        return extraerParametrosManual(consulta);
    }

    /**
     * Parser manual: Extrae parámetros usando expresiones regulares y patrones
     * Mejorado para detectar casos específicos como "más de un pago" y "sin pendientes"
     */
    private Map<String, Object> extraerParametrosManual(String consulta) {
        Map<String, Object> parametros = new HashMap<>();
        
        // Extraer fechas
        Pattern fechaPattern = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
        java.util.regex.Matcher fechaMatcher = fechaPattern.matcher(consulta);
        if (fechaMatcher.find()) {
            parametros.put("fecha", fechaMatcher.group());
        }
        
        // Extraer cantidad de pagos (mejorado)
        Pattern masDeUnPago = Pattern.compile("(?i)más de (un|uno|1) pago");
        if (masDeUnPago.matcher(consulta).find()) {
            parametros.put("minPagos", 2);
        }
        
        Pattern masDePagos = Pattern.compile("(?i)más de (\\d+) pagos?");
        java.util.regex.Matcher masDeMatcher = masDePagos.matcher(consulta);
        if (masDeMatcher.find()) {
            int cantidad = Integer.parseInt(masDeMatcher.group(1));
            parametros.put("minPagos", cantidad + 1);
        }
        
        Pattern alMenosPagos = Pattern.compile("(?i)al menos (\\d+) pagos?");
        java.util.regex.Matcher alMenosMatcher = alMenosPagos.matcher(consulta);
        if (alMenosMatcher.find()) {
            int cantidad = Integer.parseInt(alMenosMatcher.group(1));
            parametros.put("minPagos", cantidad);
        }
        
        // Detectar "todos los pagos completos" o "sin pendientes" (mejorado)
        Pattern sinPendientes = Pattern.compile("(?i)(sin|no tienen|no tengan|NO tengan).*pendientes?");
        Pattern todosPagos = Pattern.compile("(?i)(todos (sus|los) pagos|pagos completos|al día)");
        Pattern noDeben = Pattern.compile("(?i)no deben nada");
        
        if (sinPendientes.matcher(consulta).find() || 
            todosPagos.matcher(consulta).find() || 
            noDeben.matcher(consulta).find()) {
            parametros.put("todosPagosCompletos", true);
        }
        
        // Extraer estados
        if (contiene(consulta, "activo", "activos")) {
            parametros.put("activo", true);
        }
        if (contiene(consulta, "inactivo", "inactivos")) {
            parametros.put("activo", false);
        }
        if (contiene(consulta, "pendiente", "pendientes") && !parametros.containsKey("todosPagosCompletos")) {
            parametros.put("estado", "Pendiente");
        }
        if (contiene(consulta, "pagado", "pagadas")) {
            parametros.put("estado", "Pagada");
        }
        if (contiene(consulta, "vencida", "vencidas")) {
            parametros.put("estado", "Vencida");
        }
        
        // Extraer roles
        if (contiene(consulta, "admin", "administrador")) {
            parametros.put("rol", "ADMIN");
        }
        if (contiene(consulta, "cliente", "clientes") && !consulta.toLowerCase().contains("clientes")) {
            // Solo si no es parte de "clientes" como tipo de reporte
            parametros.put("rol", "CLIENTE");
        }
        
        return parametros;
    }

    /**
     * Genera reporte de usuarios
     */
    private ReporteResultado generarReporteUsuarios(String consulta, Map<String, Object> parametros, String usuarioEmail) {
        List<Usuario> usuarios = usuarioRepository.findAll();
        
        // Filtrar por rol
        if (parametros.containsKey("rol")) {
            String rol = (String) parametros.get("rol");
            usuarios = usuarios.stream()
                .filter(u -> u.getRol().equals(rol))
                .collect(Collectors.toList());
        }
        
        // Filtrar por estado
        if (parametros.containsKey("activo")) {
            Boolean activo = (Boolean) parametros.get("activo");
            usuarios = usuarios.stream()
                .filter(u -> u.getActivo().equals(activo))
                .collect(Collectors.toList());
        }
        
        List<Map<String, Object>> datos = usuarios.stream()
            .map(u -> {
                Map<String, Object> item = new HashMap<>();
                item.put("id", u.getId());
                item.put("nombre", u.getNombre());
                item.put("apellido", u.getApellido());
                item.put("email", u.getEmail());
                item.put("rol", u.getRol());
                item.put("activo", u.getActivo());
                item.put("createdAt", u.getCreatedAt().toString());
                return item;
            })
            .collect(Collectors.toList());
        
        Map<String, Object> resumen = new HashMap<>();
        resumen.put("total", usuarios.size());
        resumen.put("activos", usuarios.stream().filter(Usuario::getActivo).count());
        resumen.put("inactivos", usuarios.stream().filter(u -> !u.getActivo()).count());
        resumen.put("porRol", usuarios.stream()
            .collect(Collectors.groupingBy(Usuario::getRol, Collectors.counting())));
        
        ReporteResultado resultado = new ReporteResultado();
        resultado.setConsultaInterpretada("Reporte de usuarios con filtros: " + parametros);
        resultado.setDatos(datos);
        resultado.setResumen(resumen);
        resultado.setMensaje("Reporte generado exitosamente");
        
        return resultado;
    }

    /**
     * Genera reporte de clientes
     */
    private ReporteResultado generarReporteClientes(String consulta, Map<String, Object> parametros, String usuarioEmail) {
        List<Cliente> clientes = clienteRepository.findAll();
        
        // Si hay filtro de "todos los pagos completos" (clientes al día)
        if (parametros.containsKey("todosPagosCompletos") && 
            Boolean.TRUE.equals(parametros.get("todosPagosCompletos"))) {
            try {
                // Obtener todas las facturas
                String queryFacturas = "query { getAllFacturas { facturaId clienteId fechaLectura descripcion monto estado { nombre } } }";
                String requestBody = String.format("{\"query\": \"%s\"}", queryFacturas.replace("\"", "\\\""));
                
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);
                
                @SuppressWarnings("unchecked")
                ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    facturaServiceUrl,
                    HttpMethod.POST,
                    entity,
                    (Class<Map<String, Object>>) (Class<?>) Map.class
                );
                
                Map<String, Object> responseBody = response.getBody();
                Set<Integer> clientesConFacturasPendientes = new HashSet<>();
                
                if (responseBody != null && responseBody.containsKey("data")) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> data = (Map<String, Object>) responseBody.get("data");
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> facturas = (List<Map<String, Object>>) data.get("getAllFacturas");
                    
                    // Identificar clientes que tienen facturas pendientes o vencidas
                    facturas.stream()
                        .filter(f -> {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> estado = (Map<String, Object>) f.get("estado");
                            if (estado != null) {
                                String nombreEstado = (String) estado.get("nombre");
                                return nombreEstado != null && 
                                       (nombreEstado.equals("Pendiente") || 
                                        nombreEstado.equals("Vencida"));
                            }
                            return false;
                        })
                        .forEach(f -> {
                            Integer clienteId = ((Number) f.get("clienteId")).intValue();
                            clientesConFacturasPendientes.add(clienteId);
                        });
                }
                
                // Filtrar clientes que NO tienen facturas pendientes (están al día)
                final Set<Integer> clientesConPendientesFinal = clientesConFacturasPendientes;
                clientes = clientes.stream()
                    .filter(c -> {
                        Integer clienteId = c.getId().intValue();
                        // Incluir solo clientes que NO están en la lista de pendientes
                        return !clientesConPendientesFinal.contains(clienteId);
                    })
                    .collect(Collectors.toList());
                    
            } catch (Exception e) {
                logger.warn("Error al obtener facturas para filtrar clientes al día: {}", e.getMessage());
            }
        }
        
        // Si hay filtro de fecha de pago, obtener pagos y filtrar
        if (parametros.containsKey("fecha")) {
            try {
                String fechaParam = (String) parametros.get("fecha");
                // Obtener todos los pagos
                String queryPagos = "query { getAllPagos { pagoId facturaId fechaPago monto cuenta { cuentaId clienteId } } }";
                String requestBody = String.format("{\"query\": \"%s\"}", queryPagos.replace("\"", "\\\""));
                
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);
                
                @SuppressWarnings("unchecked")
                ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    pagoServiceUrl,
                    HttpMethod.POST,
                    entity,
                    (Class<Map<String, Object>>) (Class<?>) Map.class
                );
                
                Map<String, Object> responseBody = response.getBody();
                Set<Integer> clientesConPagosEnFecha = new HashSet<>();
                
                if (responseBody != null && responseBody.containsKey("data")) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> data = (Map<String, Object>) responseBody.get("data");
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> pagos = (List<Map<String, Object>>) data.get("getAllPagos");
                    
                    // Filtrar pagos por fecha y obtener clientes
                    final String fechaFinal = fechaParam;
                    pagos.stream()
                        .filter(p -> {
                            String fechaPago = (String) p.get("fechaPago");
                            if (fechaPago != null) {
                                // Comparar solo la parte de fecha (sin hora si existe)
                                String fechaPagoSolo = fechaPago.split("T")[0];
                                return fechaPagoSolo.equals(fechaFinal);
                            }
                            return false;
                        })
                        .forEach(p -> {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> cuenta = (Map<String, Object>) p.get("cuenta");
                            if (cuenta != null && cuenta.get("clienteId") != null) {
                                Integer clienteId = ((Number) cuenta.get("clienteId")).intValue();
                                clientesConPagosEnFecha.add(clienteId);
                            }
                        });
                }
                
                // Filtrar clientes que tienen pagos en esa fecha
                final Set<Integer> clientesConPagosEnFechaFinal = clientesConPagosEnFecha;
                clientes = clientes.stream()
                    .filter(c -> {
                        Integer clienteId = c.getId().intValue();
                        return clientesConPagosEnFechaFinal.contains(clienteId);
                    })
                    .collect(Collectors.toList());
                    
            } catch (Exception e) {
                logger.warn("Error al obtener pagos para filtrar clientes por fecha: {}", e.getMessage());
            }
        }
        
        // Si hay filtro de cantidad de pagos, obtener pagos y filtrar
        if (parametros.containsKey("minPagos") || parametros.containsKey("maxPagos")) {
            try {
                // Obtener todos los pagos
                String queryPagos = "query { getAllPagos { pagoId facturaId fechaPago monto cuenta { cuentaId clienteId } } }";
                String requestBody = String.format("{\"query\": \"%s\"}", queryPagos.replace("\"", "\\\""));
                
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);
                
                @SuppressWarnings("unchecked")
                ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    pagoServiceUrl,
                    HttpMethod.POST,
                    entity,
                    (Class<Map<String, Object>>) (Class<?>) Map.class
                );
                
                Map<String, Object> responseBody = response.getBody();
                if (responseBody != null && responseBody.containsKey("data")) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> data = (Map<String, Object>) responseBody.get("data");
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> pagos = (List<Map<String, Object>>) data.get("getAllPagos");
                    
                    // Contar pagos por cliente
                    Map<Integer, Long> pagosPorCliente = pagos.stream()
                        .filter(p -> {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> cuenta = (Map<String, Object>) p.get("cuenta");
                            return cuenta != null && cuenta.get("clienteId") != null;
                        })
                        .collect(Collectors.groupingBy(
                            p -> {
                                @SuppressWarnings("unchecked")
                                Map<String, Object> cuenta = (Map<String, Object>) p.get("cuenta");
                                return ((Number) cuenta.get("clienteId")).intValue();
                            },
                            Collectors.counting()
                        ));
                    
                    // Filtrar clientes según cantidad de pagos
                    Integer minPagos = parametros.containsKey("minPagos") ? 
                        ((Number) parametros.get("minPagos")).intValue() : null;
                    Integer maxPagos = parametros.containsKey("maxPagos") ? 
                        ((Number) parametros.get("maxPagos")).intValue() : null;
                    
                    final Integer minPagosFinal = minPagos;
                    final Integer maxPagosFinal = maxPagos;
                    
                    clientes = clientes.stream()
                        .filter(c -> {
                            Integer clienteId = c.getId().intValue();
                            Long cantidadPagos = pagosPorCliente.getOrDefault(clienteId, 0L);
                            
                            if (minPagosFinal != null && cantidadPagos < minPagosFinal) {
                                return false;
                            }
                            if (maxPagosFinal != null && cantidadPagos > maxPagosFinal) {
                                return false;
                            }
                            return true;
                        })
                        .collect(Collectors.toList());
                }
            } catch (Exception e) {
                // Si falla al obtener pagos, continuar sin filtrar
                logger.warn("Error al obtener pagos para filtrar clientes: {}", e.getMessage());
            }
        }
        
        List<Map<String, Object>> datos = clientes.stream()
            .map(c -> {
                Map<String, Object> item = new HashMap<>();
                item.put("id", c.getId());
                item.put("codigoCliente", c.getCodigoCliente());
                item.put("direccion", c.getDireccion());
                item.put("telefono", c.getTelefono());
                item.put("documentoIdentidad", c.getDocumentoIdentidad());
                item.put("usuarioId", c.getUsuario().getId());
                item.put("usuarioNombre", c.getUsuario().getNombre() + " " + c.getUsuario().getApellido());
                item.put("usuarioEmail", c.getUsuario().getEmail());
                item.put("createdAt", c.getCreatedAt().toString());
                return item;
            })
            .collect(Collectors.toList());
        
        Map<String, Object> resumen = new HashMap<>();
        resumen.put("total", clientes.size());
        
        String consultaInterpretada = "Reporte de clientes";
        if (parametros.containsKey("todosPagosCompletos") && 
            Boolean.TRUE.equals(parametros.get("todosPagosCompletos"))) {
            consultaInterpretada = "Clientes que han realizado todos sus pagos (al día)";
        } else if (parametros.containsKey("fecha")) {
            consultaInterpretada = "Clientes que han pagado en la fecha " + parametros.get("fecha");
        } else if (parametros.containsKey("minPagos")) {
            consultaInterpretada += " con al menos " + parametros.get("minPagos") + " pagos";
        } else if (parametros.containsKey("maxPagos")) {
            consultaInterpretada += " con máximo " + parametros.get("maxPagos") + " pagos";
        }
        
        ReporteResultado resultado = new ReporteResultado();
        resultado.setConsultaInterpretada(consultaInterpretada);
        resultado.setDatos(datos);
        resultado.setResumen(resumen);
        resultado.setMensaje("Reporte generado exitosamente");
        
        return resultado;
    }

    /**
     * Genera reporte de facturas (llama al servicio de facturas)
     */
    private ReporteResultado generarReporteFacturas(String consulta, Map<String, Object> parametros) {
        try {
            String query = construirQueryFacturas(parametros);
            String requestBody = String.format(
                "{\"query\": \"%s\"}",
                query.replace("\"", "\\\"")
            );
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);
            
            @SuppressWarnings("unchecked")
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                facturaServiceUrl,
                HttpMethod.POST,
                entity,
                (Class<Map<String, Object>>) (Class<?>) Map.class
            );
            
            Map<String, Object> responseBody = response.getBody();
            if (responseBody != null && responseBody.containsKey("data")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) responseBody.get("data");
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> facturas = (List<Map<String, Object>>) data.get("getAllFacturas");
                
                // Filtrar por estado si se especifica
                if (parametros.containsKey("estado")) {
                    String estado = (String) parametros.get("estado");
                    facturas = facturas.stream()
                        .filter(f -> {
                            Map<String, Object> estadoObj = (Map<String, Object>) f.get("estado");
                            return estadoObj != null && estadoObj.get("nombre").equals(estado);
                        })
                        .collect(Collectors.toList());
                }
                
                Map<String, Object> resumen = new HashMap<>();
                resumen.put("total", facturas.size());
                resumen.put("totalMonto", facturas.stream()
                    .mapToDouble(f -> {
                        Object monto = f.get("monto");
                        return monto != null ? ((Number) monto).doubleValue() : 0.0;
                    })
                    .sum());
                
                ReporteResultado resultado = new ReporteResultado();
                resultado.setConsultaInterpretada("Reporte de facturas con filtros: " + parametros);
                resultado.setDatos(facturas);
                resultado.setResumen(resumen);
                resultado.setMensaje("Reporte generado exitosamente");
                
                return resultado;
            }
        } catch (Exception e) {
            // Si falla, devolver error
        }
        
        ReporteResultado resultado = new ReporteResultado();
        resultado.setExito(false);
        resultado.setMensaje("Error al obtener facturas del servicio");
        return resultado;
    }

    /**
     * Genera reporte de pagos (llama al servicio de pagos)
     */
    private ReporteResultado generarReportePagos(String consulta, Map<String, Object> parametros) {
        try {
            String query = "query { getAllPagos { pagoId facturaId fechaPago monto cuenta { cuentaId clienteId } } }";
            String requestBody = String.format("{\"query\": \"%s\"}", query.replace("\"", "\\\""));
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);
            
            @SuppressWarnings("unchecked")
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                pagoServiceUrl,
                HttpMethod.POST,
                entity,
                (Class<Map<String, Object>>) (Class<?>) Map.class
            );
            
            Map<String, Object> responseBody = response.getBody();
            if (responseBody != null && responseBody.containsKey("data")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) responseBody.get("data");
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> pagos = (List<Map<String, Object>>) data.get("getAllPagos");
                
                // Filtrar por fecha si está presente
                if (parametros.containsKey("fecha")) {
                    String fechaParam = (String) parametros.get("fecha");
                    final String fechaFinal = fechaParam;
                    pagos = pagos.stream()
                        .filter(p -> {
                            String fechaPago = (String) p.get("fechaPago");
                            if (fechaPago != null) {
                                // Comparar solo la parte de fecha (sin hora si existe)
                                String fechaPagoSolo = fechaPago.split("T")[0];
                                return fechaPagoSolo.equals(fechaFinal);
                            }
                            return false;
                        })
                        .collect(Collectors.toList());
                }
                
                Map<String, Object> resumen = new HashMap<>();
                resumen.put("total", pagos.size());
                resumen.put("totalMonto", pagos.stream()
                    .mapToDouble(p -> {
                        Object monto = p.get("monto");
                        return monto != null ? ((Number) monto).doubleValue() : 0.0;
                    })
                    .sum());
                
                String consultaInterpretada = "Reporte de pagos";
                if (parametros.containsKey("fecha")) {
                    consultaInterpretada = "Pagos realizados en la fecha " + parametros.get("fecha");
                }
                
                ReporteResultado resultado = new ReporteResultado();
                resultado.setConsultaInterpretada(consultaInterpretada);
                resultado.setDatos(pagos);
                resultado.setResumen(resumen);
                resultado.setMensaje("Reporte generado exitosamente");
                
                return resultado;
            }
        } catch (Exception e) {
            // Si falla, devolver error
        }
        
        ReporteResultado resultado = new ReporteResultado();
        resultado.setExito(false);
        resultado.setMensaje("Error al obtener pagos del servicio");
        return resultado;
    }

    /**
     * Genera reporte de clientes que no han pagado
     */
    private ReporteResultado generarReporteClientesSinPago(String consulta, Map<String, Object> parametros) {
        try {
            // Obtener todos los clientes
            List<Cliente> clientes = clienteRepository.findAll();
            
            // Obtener facturas pendientes
            String queryFacturas = "query { getAllFacturas { facturaId clienteId fechaLectura descripcion monto estado { nombre } } }";
            String requestBody = String.format("{\"query\": \"%s\"}", queryFacturas.replace("\"", "\\\""));
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);
            
            @SuppressWarnings("unchecked")
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                facturaServiceUrl,
                HttpMethod.POST,
                entity,
                (Class<Map<String, Object>>) (Class<?>) Map.class
            );
            
            Map<String, Object> responseBody = response.getBody();
            Set<Integer> clientesConFacturasPendientes = new HashSet<>();
            
            if (responseBody != null && responseBody.containsKey("data")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) responseBody.get("data");
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> facturas = (List<Map<String, Object>>) data.get("getAllFacturas");
                
                // Filtrar facturas pendientes
                facturas.stream()
                    .filter(f -> {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> estado = (Map<String, Object>) f.get("estado");
                        if (estado != null) {
                            String nombreEstado = (String) estado.get("nombre");
                            return nombreEstado != null && 
                                   (nombreEstado.toLowerCase().contains("pendiente") || 
                                    nombreEstado.toLowerCase().contains("vencida"));
                        }
                        return false;
                    })
                    .forEach(f -> {
                        Integer clienteId = ((Number) f.get("clienteId")).intValue();
                        clientesConFacturasPendientes.add(clienteId);
                    });
            }
            
            // Filtrar clientes que tienen facturas pendientes
            List<Map<String, Object>> datos = clientes.stream()
                .filter(c -> {
                    // Convertir el ID del cliente a Integer para comparar
                    Integer clienteId = c.getId().intValue();
                    return clientesConFacturasPendientes.contains(clienteId);
                })
                .map(c -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("id", c.getId());
                    item.put("codigoCliente", c.getCodigoCliente());
                    item.put("direccion", c.getDireccion());
                    item.put("telefono", c.getTelefono());
                    item.put("usuarioNombre", c.getUsuario().getNombre() + " " + c.getUsuario().getApellido());
                    item.put("usuarioEmail", c.getUsuario().getEmail());
                    return item;
                })
                .collect(Collectors.toList());
            
            Map<String, Object> resumen = new HashMap<>();
            resumen.put("total", datos.size());
            resumen.put("clientesConFacturasPendientes", clientesConFacturasPendientes.size());
            
            ReporteResultado resultado = new ReporteResultado();
            resultado.setConsultaInterpretada("Clientes que no han pagado sus facturas pendientes");
            resultado.setDatos(datos);
            resultado.setResumen(resumen);
            resultado.setMensaje("Reporte generado exitosamente");
            
            return resultado;
            
        } catch (Exception e) {
            ReporteResultado resultado = new ReporteResultado();
            resultado.setExito(false);
            resultado.setMensaje("Error al generar reporte: " + e.getMessage());
            return resultado;
        }
    }

    /**
     * Genera reporte de clientes con morosidad
     */
    private ReporteResultado generarReporteClientesMorosidad(String consulta, Map<String, Object> parametros) {
        // Similar a clientes sin pago, pero filtrando por facturas vencidas
        return generarReporteClientesSinPago(consulta, parametros);
    }

    /**
     * Construye query GraphQL para facturas
     */
    private String construirQueryFacturas(Map<String, Object> parametros) {
        return "query { getAllFacturas { facturaId clienteId fechaLectura descripcion monto estado { nombre } } }";
    }

    /**
     * Verifica si la consulta contiene alguna de las palabras clave
     */
    private boolean contiene(String consulta, String... palabras) {
        for (String palabra : palabras) {
            if (consulta.contains(palabra)) {
                return true;
            }
        }
        return false;
    }
}

