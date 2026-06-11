package com.aguapago.usuarios.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

/**
 * Servicio de IA Generativa usando Groq API
 * 
 * Este servicio se encarga de interpretar consultas en lenguaje natural
 * usando modelos de IA (Llama 3) para determinar el tipo de reporte
 * y extraer parámetros de manera inteligente.
 * 
 * Funcionalidades:
 * - Interpreta consultas complejas en español
 * - Detecta tipo de reporte automáticamente
 * - Extrae parámetros (fechas, estados, filtros)
 * - Retorna resultado estructurado en JSON
 */
@Service
public class AIGenerativaService {

    private static final Logger logger = LoggerFactory.getLogger(AIGenerativaService.class);
    
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${groq.api.key:}")
    private String apiKey;

    @Value("${groq.api.url:https://api.groq.com/openai/v1/chat/completions}")
    private String apiUrl;

    @Value("${groq.api.model:llama-3.1-8b-instant}")
    private String model;

    @Value("${groq.api.enabled:true}")
    private boolean enabled;

    public AIGenerativaService(RestTemplateBuilder restTemplateBuilder) {
        this.restTemplate = restTemplateBuilder.build();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Interpreta una consulta en lenguaje natural usando IA
     * 
     * @param consulta Consulta del usuario en español
     * @return Map con "tipoReporte" y "parametros", o null si hay error
     */
    public Map<String, Object> interpretarConsulta(String consulta) {
        if (!enabled || apiKey == null || apiKey.isEmpty()) {
            logger.warn("Groq API no está habilitada o falta API key");
            return null;
        }

        try {
            logger.info("Interpretando consulta con IA: {}", consulta);
            
            // Crear prompt para la IA
            String prompt = crearPrompt(consulta);
            logger.debug("Prompt generado (primeros 500 chars): {}", 
                        prompt.length() > 500 ? prompt.substring(0, 500) + "..." : prompt);
            
            // Llamar a Groq API
            String respuesta = llamarGroqAPI(prompt);
            
            // Parsear respuesta
            Map<String, Object> resultado = parsearRespuesta(respuesta);
            
            if (resultado != null) {
                logger.info("✅ IA interpretó la consulta correctamente: tipoReporte={}, parametros={}", 
                           resultado.get("tipoReporte"), resultado.get("parametros"));
            } else {
                logger.warn("⚠️ IA no pudo interpretar la consulta, resultado es null");
            }
            
            return resultado;
            
        } catch (Exception e) {
            logger.error("❌ Error al interpretar consulta con IA: {}", e.getMessage(), e);
            logger.error("Stack trace completo:", e);
            return null;
        }
    }

    /**
     * Crea el prompt optimizado y robusto que se enviará a la IA
     * 
     * Este prompt está diseñado para maximizar la precisión mediante:
     * - Contexto detallado del sistema
     * - Ejemplos claros y exhaustivos (few-shot learning)
     * - Instrucciones específicas y estructuradas con razonamiento paso a paso
     * - Validaciones y restricciones claras
     * - Manejo de negaciones y variaciones lingüísticas
     */
    private String crearPrompt(String consulta) {
        return String.format("""
            Eres un experto agente inteligente especializado en interpretar consultas en español sobre un sistema de gestión de pagos de servicios de agua (AguaPago).
            
            Tu objetivo es convertir CUALQUIER consulta del usuario en un reporte válido JSON, incluso si:
            - La consulta está incompleta o es ambigua
            - Usa sinónimos, lenguaje coloquial o informal
            - Está formulada como pregunta, orden o descripción
            - Combina múltiples condiciones
    
            ## CONTEXTO DEL SISTEMA
            El sistema gestiona:
            - **Usuarios**: personas con roles ADMIN o CLIENTE
            - **Clientes**: perfiles con información de contacto
            - **Facturas**: facturas de agua con estados (Pendiente, Pagada, Vencida)
            - **Pagos**: transacciones que pagan facturas
            - **Cuentas**: saldos de clientes
            
            ## TIPOS DE REPORTE DISPONIBLES
            
            1. **usuarios**: Reportes sobre usuarios del sistema
            2. **clientes**: Reportes sobre clientes (el más común)
            3. **facturas**: Reportes sobre facturas específicas
            4. **pagos**: Reportes sobre transacciones de pago
            5. **clientes_sin_pago**: Clientes que NUNCA han realizado ningún pago
            6. **clientes_morosidad**: Clientes con facturas vencidas o en mora
            
            ## PARÁMETROS DISPONIBLES
            
            ### Parámetros de Facturas/Pagos:
            - **estado**: "Pendiente", "Pagada", "Vencida" (para facturas)
            - **todosPagosCompletos**: true (clientes SIN facturas pendientes, al día)
            - **tienePagosPendientes**: true (clientes CON facturas pendientes sin pagar)
            - **fecha**: formato "YYYY-MM-DD" (para filtrar por fecha específica)
            
            ### Parámetros de Cantidad:
            - **minPagos**: número entero (mínimo de pagos realizados)
            - **maxPagos**: número entero (máximo de pagos realizados)
            - **minFacturas**: número entero (mínimo de facturas)
            - **maxFacturas**: número entero (máximo de facturas)
            - **minMonto**: número decimal (monto mínimo)
            - **maxMonto**: número decimal (monto máximo)
        
            ### Parámetros de Usuarios:
            - **rol**: "ADMIN" o "CLIENTE"
            - **activo**: true o false
            
            ## REGLAS DE INTERPRETACIÓN CRÍTICAS
            
            ### REGLA 1: Diferencia entre "sin pago" vs "con pagos pendientes"
            
            ❌ **"clientes que no han pagado"** = NUNCA han pagado nada
            → tipoReporte: "clientes_sin_pago", parametros: {}
            
            ✅ **"clientes que tengan pagos pendientes"** = tienen facturas SIN pagar (pero pueden haber pagado otras)
            → tipoReporte: "clientes", parametros: { "tienePagosPendientes": true }
            
            ✅ **"clientes que tengan pago de facturas pendientes"** = igual que arriba
            → tipoReporte: "clientes", parametros: { "tienePagosPendientes": true }
            
            ### REGLA 2: Clientes al día (sin pendientes)
            
            Si contiene: "al día", "todos sus pagos", "sin pendientes", "sin facturas pendientes", "no tienen pendientes", "pagos completos"
            → tipoReporte: "clientes", parametros: { "todosPagosCompletos": true }
            
            ### REGLA 3: Cantidad de pagos (MUY IMPORTANTE)
            
            - **"más de un pago"** = minPagos: 2 (SIEMPRE)
            - **"más de X pagos"** = minPagos: X+1
            - **"tengan más de X pagos"** = minPagos: X+1
            - **"al menos X pagos"** = minPagos: X
            - **"menos de X pagos"** = maxPagos: X-1
            - **"exactamente X pagos"** = minPagos: X, maxPagos: X
            
            Variaciones de verbos (todos significan lo mismo):
            - "tengan", "tienen", "poseen", "hayan realizado", "han realizado", "con"
            
            ### REGLA 4: Filtros de fecha específica
            
            Si menciona: "han pagado en [fecha]", "pagaron el [fecha]", "pagos en [fecha]"
            → extrae la fecha en formato YYYY-MM-DD
            
            Expresiones de fecha:
            - "en esta fecha X" → fecha: "X"
            - "en la fecha X" → fecha: "X"
            - "el día X" → fecha: "X"
            - "pagado en X" → fecha: "X"
            - "el X" (si X es fecha) → fecha: "X"
            
            ### REGLA 5: Clientes morosos
            
            Si contiene: "moroso", "deuda", "vencida", "atraso", "mora", "morosidad"
            → tipoReporte: "clientes_morosidad"
            
            ## SINÓNIMOS COMUNES
            
            **Pagos**: pagos, transacciones, abonos, pagos realizados, pagos efectuados
            **Facturas**: facturas, recibos, boletas, facturación
            **Pendientes**: pendientes, sin pagar, adeudadas, por pagar
            **Pagadas**: pagadas, canceladas, saldadas
            **Vencidas**: vencidas, atrasadas, fuera de término
            **Al día**: al día, al corriente, sin deudas, sin pendientes
            **Más de**: más de, superior a, mayor que, por encima de
            **Al menos**: al menos, mínimo, como mínimo
            
            ## EJEMPLOS DE USO CORRECTO
            
            ### Ejemplo 1: Clientes con pagos pendientes
            Consulta: "clientes que tengan pagos pendientes"
            Respuesta:
            {
                "tipoReporte": "clientes",
                "parametros": {
                    "tienePagosPendientes": true
                }
            }
            
            ### Ejemplo 2: Clientes con más de un pago
            Consulta: "clientes que tengan más de un pago"
            Respuesta:
            {
                "tipoReporte": "clientes",
                "parametros": {
                    "minPagos": 2
                }
            }
            
            ### Ejemplo 3: Clientes con facturas pendientes (sinónimo de Ejemplo 1)
            Consulta: "clientes que tengan pago de facturas pendientes"
            Respuesta:
            {
                "tipoReporte": "clientes",
                "parametros": {
                    "tienePagosPendientes": true
                }
            }
            
            ### Ejemplo 4: Clientes al día (sin pendientes)
            Consulta: "clientes que actualmente hayan realizado todos sus pagos"
            Respuesta:
            {
                "tipoReporte": "clientes",
                "parametros": {
                    "todosPagosCompletos": true
                }
            }
            
            ### Ejemplo 5: Clientes que nunca han pagado
            Consulta: "clientes que no han pagado"
            Respuesta:
            {
                "tipoReporte": "clientes_sin_pago",
                "parametros": {}
            }
            
            ### Ejemplo 6: Clientes que pagaron en fecha específica
            Consulta: "clientes que han pagado en esta fecha 2025-11-12"
            Respuesta:
            {
                "tipoReporte": "clientes",
                "parametros": {
                    "fecha": "2025-11-12"
                }
            }
            
            ### Ejemplo 7: Usuarios activos administradores
            Consulta: "usuarios activos con rol administrador"
            Respuesta:
            {
                "tipoReporte": "usuarios",
                "parametros": {
                    "rol": "ADMIN",
                    "activo": true
                }
            }
            
            ### Ejemplo 8: Facturas pendientes desde fecha
            Consulta: "facturas pendientes desde 2024-01-01"
            Respuesta:
            {
                "tipoReporte": "facturas",
                "parametros": {
                    "estado": "Pendiente",
                    "fecha": "2024-01-01"
                }
            }
            
            ### Ejemplo 9: Clientes morosos
            Consulta: "clientes con morosidad o facturas vencidas"
            Respuesta:
            {
                "tipoReporte": "clientes_morosidad",
                "parametros": {}
            }
            
            ### Ejemplo 10: Pagos mayores a monto
            Consulta: "pagos mayores a 1000"
            Respuesta:
            {
                "tipoReporte": "pagos",
                "parametros": {
                    "minMonto": 1000.0
                }
            }
            
            ### Ejemplo 11: Clientes sin deudas
            Consulta: "clientes al día con sus pagos"
            Respuesta:
            {
                "tipoReporte": "clientes",
                "parametros": {
                    "todosPagosCompletos": true
                }
            }
            
            ### Ejemplo 12: Combinación múltiple
            Consulta: "clientes que tienen más de 2 pagos y están al día"
            Respuesta:
            {
                "tipoReporte": "clientes",
                "parametros": {
                    "minPagos": 3,
                    "todosPagosCompletos": true
                }
            }
            
            ### Ejemplo 13: Todos los clientes (sin filtros)
            Consulta: "dame todos los clientes"
            Respuesta:
            {
                "tipoReporte": "clientes",
                "parametros": {}
            }
            
            ### Ejemplo 14: Clientes con pagos superiores
            Consulta: "clientes con pagos superiores a 500"
            Respuesta:
            {
                "tipoReporte": "clientes",
                "parametros": {
                    "minMonto": 500.0
                }
            }
            
            ### Ejemplo 15: Pagos en fecha específica
            Consulta: "pagos realizados en la fecha 2025-11-12"
            Respuesta:
            {
                "tipoReporte": "pagos",
                "parametros": {
                    "fecha": "2025-11-12"
                }
            }
            
            ## PROCESO DE INTERPRETACIÓN (Aplica en orden)
            
            ### PASO 1: Normalizar
            - Convierte a minúsculas para análisis
            - Elimina palabras de relleno: "mostrar", "quiero ver", "dame", "necesito"
            - Mantén mayúsculas correctas en la respuesta final
            
            ### PASO 2: Identificar tipo de reporte
            - Aplica REGLAS ESPECIALES primero (sin pago, morosidad)
            - Busca palabras clave: usuarios, clientes, facturas, pagos
            - Si es ambiguo → usa "clientes" (predeterminado)
            
            ### PASO 3: Extraer parámetros
            - Aplica REGLAS 1-5 en orden
            - Busca condiciones de cantidad (minPagos, maxPagos)
            - Busca condiciones de estado (pendientes, al día)
            - Busca fechas específicas
            - Combina múltiples parámetros si es necesario
            
            ### PASO 4: Validar
            - tipoReporte debe ser uno de los 6 tipos válidos
            - estado: "Pendiente", "Pagada", "Vencida" (exactamente así)
            - rol: "ADMIN", "CLIENTE" (exactamente así, mayúsculas)
            - Números son números (no strings): minPagos: 2
            - Booleanos son booleanos: todosPagosCompletos: true
            - Fechas en formato: "YYYY-MM-DD"
            
            ## ACLARACIONES IMPORTANTES
            
            1. **"clientes que no han pagado"** ≠ **"clientes con pagos pendientes"**
               - No han pagado = NUNCA pagaron nada → clientes_sin_pago
               - Con pagos pendientes = tienen facturas sin pagar → tienePagosPendientes: true
            
            2. **todosPagosCompletos** vs **tienePagosPendientes** son opuestos:
               - todosPagosCompletos: true = al día, sin pendientes
               - tienePagosPendientes: true = tienen facturas sin pagar
            
            3. **fecha** filtra por fecha específica de pago:
               - "pagaron en 2025-11-12" = busca pagos realizados ese día
               - NO es un rango, es una fecha exacta
            
            4. **minPagos** cuenta TODOS los pagos realizados:
               - "más de un pago" = minPagos: 2 (mínimo 2 pagos)
               - "más de 3 pagos" = minPagos: 4 (mínimo 4 pagos)
            
            ## CONSULTA DEL USUARIO
            "%s"
            
            ## TU TAREA
            
            1. Lee y normaliza la consulta
            2. Identifica el tipo de reporte usando las REGLAS
            3. Extrae TODOS los parámetros relevantes
            4. Valida que el JSON sea correcto
            5. Responde SOLO con el JSON, sin texto adicional
            
            ## FORMATO DE RESPUESTA
            
            Responde ÚNICAMENTE con un objeto JSON válido:
            {
                "tipoReporte": "tipo_aqui",
                "parametros": {}
            }
            
            ⚠️ CRÍTICO:
            - NO agregues texto antes o después
            - NO uses markdown (```json)
            - NO agregues explicaciones
            - SIEMPRE retorna JSON válido
            - Si dudas, elige la interpretación más lógica
            """, consulta);
    }
    /**
     * Llama a la API de Groq
     */
    private String llamarGroqAPI(String prompt) throws Exception {
        // Crear headers
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);

        // Crear body de la petición
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", model);
        requestBody.put("messages", Arrays.asList(
            Map.of("role", "user", "content", prompt)
        ));
        requestBody.put("temperature", 0.0); // Temperatura 0 para máxima precisión y determinismo
        requestBody.put("max_tokens", 1000); // Más tokens para respuestas completas
        requestBody.put("top_p", 0.9); // Nucleus sampling para mejor calidad

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

        logger.debug("Llamando a Groq API: {}", apiUrl);

        // Hacer petición
        ResponseEntity<String> response = restTemplate.exchange(
            apiUrl,
            HttpMethod.POST,
            request,
            String.class
        );

        if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
            logger.debug("Respuesta de Groq API recibida");
            return response.getBody();
        } else {
            throw new Exception("Error en respuesta de Groq API: " + response.getStatusCode());
        }
    }

    /**
     * Parsea la respuesta de Groq API y extrae el JSON
     */
    private Map<String, Object> parsearRespuesta(String respuestaJson) throws Exception {
        try {
            JsonNode rootNode = objectMapper.readTree(respuestaJson);
            
            // Groq API retorna: { "choices": [{ "message": { "content": "..." } }] }
            JsonNode choices = rootNode.get("choices");
            if (choices == null || !choices.isArray() || choices.size() == 0) {
                throw new Exception("No se encontraron choices en la respuesta");
            }

            JsonNode firstChoice = choices.get(0);
            JsonNode message = firstChoice.get("message");
            if (message == null) {
                throw new Exception("No se encontró message en la respuesta");
            }

            String content = message.get("content").asText();
            logger.debug("Contenido RAW de la respuesta IA: {}", content);

            // Limpiar el contenido (puede tener markdown o texto adicional)
            content = limpiarRespuesta(content);
            logger.debug("Contenido LIMPIADO de la respuesta IA: {}", content);

            // Parsear el JSON del contenido
            JsonNode resultadoNode = objectMapper.readTree(content);
            
            Map<String, Object> resultado = new HashMap<>();
            
            // Extraer tipoReporte
            if (resultadoNode.has("tipoReporte")) {
                resultado.put("tipoReporte", resultadoNode.get("tipoReporte").asText());
            } else {
                resultado.put("tipoReporte", "clientes"); // Valor por defecto
            }
            
            // Extraer parámetros
            Map<String, Object> parametros = new HashMap<>();
            if (resultadoNode.has("parametros") && resultadoNode.get("parametros").isObject()) {
                JsonNode parametrosNode = resultadoNode.get("parametros");
                parametrosNode.fields().forEachRemaining(entry -> {
                    String key = entry.getKey();
                    JsonNode value = entry.getValue();
                    
                    // Convertir valores según su tipo
                    if (value.isBoolean()) {
                        parametros.put(key, value.asBoolean());
                    } else if (value.isInt()) {
                        parametros.put(key, value.asInt());
                    } else if (value.isDouble()) {
                        parametros.put(key, value.asDouble());
                    } else {
                        parametros.put(key, value.asText());
                    }
                });
            }
            resultado.put("parametros", parametros);
            
            return resultado;
            
        } catch (Exception e) {
            logger.error("Error al parsear respuesta de Groq: {}", e.getMessage());
            throw new Exception("Error al parsear respuesta: " + e.getMessage(), e);
        }
    }

    /**
     * Limpia la respuesta de la IA (puede venir con markdown o texto adicional)
     * Mejorado para ser más robusto
     */
    private String limpiarRespuesta(String content) {
        if (content == null || content.trim().isEmpty()) {
            return "{}";
        }
        
        // Remover markdown code blocks si existen (varias variaciones)
        content = content.replaceAll("(?i)```json\\s*", "");
        content = content.replaceAll("(?i)```\\s*", "");
        content = content.replaceAll("```", "");
        
        // Remover espacios en blanco al inicio y final
        content = content.trim();
        
        // Buscar el JSON en el contenido (puede haber texto antes/después)
        int inicioJson = content.indexOf("{");
        int finJson = content.lastIndexOf("}");
        
        if (inicioJson != -1 && finJson != -1 && finJson > inicioJson) {
            content = content.substring(inicioJson, finJson + 1);
        } else if (inicioJson == -1) {
            // Si no hay JSON, intentar crear uno básico
            logger.warn("No se encontró JSON en la respuesta, creando estructura básica");
            content = "{\"tipoReporte\": \"clientes\", \"parametros\": {}}";
        }
        
        return content.trim();
    }

    /**
     * Verifica si el servicio está habilitado y configurado
     */
    public boolean estaDisponible() {
        return enabled && apiKey != null && !apiKey.isEmpty();
    }
}

