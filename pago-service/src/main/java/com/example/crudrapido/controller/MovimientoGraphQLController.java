package com.example.crudrapido.controller;

import com.example.crudrapido.entity.Movimiento;
import com.example.crudrapido.service.MovimientoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.time.LocalDate;
import java.util.List;

@Controller
public class MovimientoGraphQLController {

    @Autowired
    private MovimientoService movimientoService;

    @QueryMapping
    public List<Movimiento> getAllMovimientos() {
        return movimientoService.getMovimientos();
    }

    @QueryMapping
    public Movimiento getMovimientoById(@Argument Long movimientoId) {
        return movimientoService.getMovimiento(movimientoId).orElse(null);
    }

    @QueryMapping
    public List<Movimiento> getMovimientosByCuentaId(@Argument Long cuentaId) {
        return movimientoService.getMovimientosPorCuenta(cuentaId);
    }

    @MutationMapping
    public Movimiento createMovimiento(@Argument Integer clienteId,
                                       @Argument Long cuentaId,
                                       @Argument Double monto,
                                       @Argument String fecha) {
        LocalDate fechaMovimiento = LocalDate.now();
        if (fecha != null && !fecha.isBlank()) {
            try {
                fechaMovimiento = LocalDate.parse(fecha);
            } catch (Exception ex) {
                throw new IllegalArgumentException("Formato de fecha inválido. Usa yyyy-MM-dd.");
            }
        }
        return movimientoService.registrarMovimiento(clienteId, cuentaId, fechaMovimiento, monto);
    }
}

