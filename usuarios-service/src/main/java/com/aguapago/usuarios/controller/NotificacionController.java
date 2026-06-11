package com.aguapago.usuarios.controller;

import com.aguapago.usuarios.dto.ExpoPushTokenRequest;
import com.aguapago.usuarios.dto.ExpoPushTokenResponse;
import com.aguapago.usuarios.entity.Cliente;
import com.aguapago.usuarios.service.ClienteService;
import com.aguapago.usuarios.service.UsuarioService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints REST sencillos para registrar tokens de Expo Push.
 */
@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionController {

    private final UsuarioService usuarioService;
    private final ClienteService clienteService;

    public NotificacionController(UsuarioService usuarioService, ClienteService clienteService) {
        this.usuarioService = usuarioService;
        this.clienteService = clienteService;
    }

    @PostMapping("/token")
    public ResponseEntity<Void> registrarToken(@Validated @RequestBody ExpoPushTokenRequest request) {
        usuarioService.actualizarExpoPushToken(request.getUsuarioId(), request.getExpoPushToken());
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @GetMapping("/token/cliente/{clienteId}")
    public ResponseEntity<ExpoPushTokenResponse> obtenerTokenPorCliente(@PathVariable Long clienteId) {
        Cliente cliente = clienteService.obtenerClientePorId(clienteId)
                .orElse(null);

        if (cliente == null || cliente.getUsuario() == null) {
            return ResponseEntity.notFound().build();
        }

        String token = cliente.getUsuario().getExpoPushToken();
        if (token == null || token.isBlank()) {
            return ResponseEntity.noContent().build();
        }

        ExpoPushTokenResponse response = new ExpoPushTokenResponse(
                cliente.getUsuario().getId(),
                cliente.getId(),
                token
        );
        return ResponseEntity.ok(response);
    }
}

