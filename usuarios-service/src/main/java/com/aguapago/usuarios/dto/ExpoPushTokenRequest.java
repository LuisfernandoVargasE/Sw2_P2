package com.aguapago.usuarios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * DTO para registrar el token de notificaciones push de un usuario.
 */
@Data
public class ExpoPushTokenRequest {

    @NotNull(message = "El ID del usuario es obligatorio")
    private Long usuarioId;

    @NotBlank(message = "El token Expo Push es obligatorio")
    private String expoPushToken;
}

