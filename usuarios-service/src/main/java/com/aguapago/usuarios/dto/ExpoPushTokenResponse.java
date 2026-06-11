package com.aguapago.usuarios.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * Respuesta simple que expone el token Expo Push asociado a un cliente/usuario.
 */
@Data
@AllArgsConstructor
public class ExpoPushTokenResponse {

    private Long usuarioId;
    private Long clienteId;
    private String expoPushToken;
}

