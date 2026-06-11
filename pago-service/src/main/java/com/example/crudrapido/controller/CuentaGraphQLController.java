package com.example.crudrapido.controller;

import com.example.crudrapido.entity.Cuenta;
import com.example.crudrapido.service.CuentaService;
import com.example.crudrapido.service.SaldoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import java.util.List;

@Controller
public class CuentaGraphQLController {

    @Autowired
    private CuentaService cuentaService;

    @Autowired
    private SaldoService saldoService;

    // QUERIES (Consultas)
    
    @QueryMapping
    public List<Cuenta> getAllCuentas() {
        List<Cuenta> cuentas = cuentaService.getCuenta();
        cuentas.forEach(this::adjuntarSaldo);
        return cuentas;
    }

    @QueryMapping
    public Cuenta getCuentaById(@Argument Long cuentaId) {
        return cuentaService.getCuenta(cuentaId)
                .map(this::adjuntarSaldo)
                .orElse(null);
    }

    @QueryMapping
    public Cuenta getCuentaByClienteId(@Argument Integer clienteId) {
        return cuentaService.getCuentaByClienteId(clienteId)
                .map(this::adjuntarSaldo)
                .orElse(null);
    }

    @SchemaMapping(typeName = "Cuenta", field = "saldo")
    public Double saldo(Cuenta cuenta) {
        return saldoService.calcularSaldo(cuenta);
    }

    // MUTATIONS (Modificaciones)
    
    @MutationMapping
    public Cuenta createCuenta(@Argument Integer clienteId) {
        Cuenta cuenta = new Cuenta();
        cuenta.setClienteId(clienteId);
        Cuenta saved = cuentaService.saveOrUpdate(cuenta);
        return adjuntarSaldo(saved);
    }

    @MutationMapping
    public Cuenta updateCuenta(@Argument Long cuentaId,
                               @Argument Integer clienteId) {
        Cuenta cuenta = cuentaService.getCuenta(cuentaId)
                .orElseThrow(() -> new RuntimeException("Cuenta no encontrada con ID: " + cuentaId));

        if (clienteId != null) {
            cuenta.setClienteId(clienteId);
        }

        Cuenta updated = cuentaService.saveOrUpdate(cuenta);
        return adjuntarSaldo(updated);
    }

    @MutationMapping
    public Boolean deleteCuenta(@Argument Long cuentaId) {
        try {
            cuentaService.delete(cuentaId);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private Cuenta adjuntarSaldo(Cuenta cuenta) {
        if (cuenta != null) {
            cuenta.setSaldo(saldoService.calcularSaldo(cuenta));
        }
        return cuenta;
    }
}

