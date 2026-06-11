package com.facturas.service;

import com.facturas.entity.Factura;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Servicio simple para enviar notificaciones push a través del servicio de Expo.
 */
@Service
@Slf4j
public class PushNotificationService {

    private static final String EXPO_PUSH_URL = "https://exp.host/--/api/v2/push/send";

    private final RestTemplate restTemplate;
    private final String usuariosServiceBaseUrl;

    public PushNotificationService(
            RestTemplate restTemplate,
            @Value("${usuarios.service.base-url:http://localhost:8081}") String usuariosServiceBaseUrl) {
        this.restTemplate = restTemplate;
        this.usuariosServiceBaseUrl = usuariosServiceBaseUrl;
    }

    public void notificarAsignacionFactura(Integer clienteId, Factura factura) {
        if (clienteId == null || factura == null || factura.getFacturaId() == null) {
            return;
        }

        try {
            Optional<String> maybeToken = obtenerTokenExpo(clienteId.longValue());
            if (maybeToken.isEmpty()) {
                log.debug("No se encontró token Expo para cliente {}", clienteId);
                return;
            }

            enviarNotificacionFactura(maybeToken.get(), factura);
        } catch (Exception ex) {
            log.warn("No se pudo enviar la notificación push para la factura {}: {}", factura.getFacturaId(), ex.getMessage());
        }
    }

    private Optional<String> obtenerTokenExpo(Long clienteId) {
        String url = usuariosServiceBaseUrl + "/api/notificaciones/token/cliente/" + clienteId;
        try {
            ResponseEntity<TokenResponse> response = restTemplate.getForEntity(url, TokenResponse.class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return Optional.ofNullable(response.getBody().expoPushToken());
            }
            if (response.getStatusCode().is2xxSuccessful()) {
                log.debug("Cliente {} sin token registrado", clienteId);
            }
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 404) {
                log.debug("Cliente {} no encontrado para token Expo", clienteId);
            } else {
                log.warn("Error al consultar token Expo para cliente {}: {}", clienteId, e.getStatusCode());
            }
        }
        return Optional.empty();
    }

    private void enviarNotificacionFactura(String expoPushToken, Factura factura) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("to", expoPushToken);
        payload.put("title", "Nueva factura asignada");
        payload.put("body", "Se te asignó la factura #" + factura.getFacturaId());

        Map<String, Object> data = new HashMap<>();
        data.put("facturaId", factura.getFacturaId());
        data.put("clienteId", factura.getClienteId());
        data.put("monto", factura.getMonto());
        payload.put("data", data);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        restTemplate.postForEntity(EXPO_PUSH_URL, new HttpEntity<>(payload, headers), String.class);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TokenResponse(Long usuarioId, Long clienteId, String expoPushToken) {
    }
}

