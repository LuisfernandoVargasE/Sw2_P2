package com.aguapago.usuarios.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.boot.web.client.RestTemplateBuilder;

import java.util.HashMap;
import java.util.Map;

@Service
public class PagoServiceClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(PagoServiceClient.class);

    private static final String CREATE_CUENTA_MUTATION =
            "mutation CrearCuenta($clienteId: Int!) { createCuenta(clienteId: $clienteId) { cuentaId clienteId } }";

    private final RestTemplate restTemplate;
    private final String graphqlUrl;

    public PagoServiceClient(RestTemplateBuilder restTemplateBuilder,
                             @Value("${pago.service.graphql-url}") String graphqlUrl) {
        this.restTemplate = restTemplateBuilder.build();
        this.graphqlUrl = graphqlUrl;
    }

    public void crearCuentaParaCliente(Long clienteId) {
        if (clienteId == null) {
            throw new IllegalArgumentException("El ID de cliente es obligatorio para crear la cuenta en pago-service");
        }

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("query", CREATE_CUENTA_MUTATION);
        Map<String, Object> variables = new HashMap<>();
        variables.put("clienteId", clienteId.intValue());
        requestBody.put("variables", variables);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(requestBody, headers);

        try {
            ResponseEntity<JsonNode> response = restTemplate.exchange(
                    graphqlUrl,
                    HttpMethod.POST,
                    requestEntity,
                    JsonNode.class
            );

            JsonNode body = response.getBody();
            if (body == null) {
                throw new IllegalStateException("Respuesta vacía al crear la cuenta en pago-service");
            }
            if (body.has("errors") && body.get("errors").isArray() && body.get("errors").size() > 0) {
                LOGGER.error("Errores al crear cuenta en pago-service: {}", body.get("errors"));
                throw new IllegalStateException("Pago-service respondió con errores al crear la cuenta");
            }
            LOGGER.info("Cuenta creada exitosamente en pago-service para cliente {}", clienteId);
        } catch (RestClientException ex) {
            LOGGER.error("Error de comunicación con pago-service al crear la cuenta del cliente {}: {}",
                    clienteId, ex.getMessage(), ex);
            throw new IllegalStateException("No fue posible crear la cuenta en pago-service", ex);
        }
    }
}

