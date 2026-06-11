package com.example.crudrapido.controller;

import com.example.crudrapido.entity.Pago;
import com.example.crudrapido.service.PagoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

@Controller
public class PagoGraphQLController {

    @Autowired
    private PagoService pagoService;

    // QUERIES (Consultas)
    
    @QueryMapping
    public List<Pago> getAllPagos() {
        return pagoService.getPago();
    }

    @QueryMapping
    public Pago getPagoById(@Argument Long pagoId) {
        return pagoService.getPago(pagoId).orElse(null);
    }

    @QueryMapping
    public Pago getPagoByFacturaId(@Argument Integer facturaId) {
        return pagoService.getPagoByFacturaId(facturaId).orElse(null);
    }

    // MUTATIONS (Modificaciones)
    
    @MutationMapping
    public Pago createPago(@Argument Integer facturaId,
                           @Argument String fechaPago,
                           @Argument Double monto,
                           @Argument Long cuentaId) {
        Pago pago = new Pago();
        pago.setFacturaId(facturaId);
        pago.setFechaPago(parseFechaPago(fechaPago));
        pago.setMonto(monto);
        if (cuentaId != null) {
            pago.setCuenta(pagoService.getCuentaReference(cuentaId)
                    .orElseThrow(() -> new RuntimeException("Cuenta no encontrada con ID: " + cuentaId)));
        }
        return pagoService.saveOrUpdate(pago);
    }

    @MutationMapping
    public Pago updatePago(@Argument Long pagoId,
                           @Argument Integer facturaId,
                           @Argument String fechaPago,
                           @Argument Double monto,
                           @Argument Long cuentaId) {
        Pago pago = pagoService.getPago(pagoId)
                .orElseThrow(() -> new RuntimeException("Pago no encontrado con ID: " + pagoId));
        if (facturaId != null) {
            pago.setFacturaId(facturaId);
        }
        if (fechaPago != null) {
            pago.setFechaPago(parseFechaPago(fechaPago));
        }
        if (monto != null) {
            pago.setMonto(monto);
        }
        if (cuentaId != null) {
            pago.setCuenta(pagoService.getCuentaReference(cuentaId)
                    .orElseThrow(() -> new RuntimeException("Cuenta no encontrada con ID: " + cuentaId)));
        }
        return pagoService.saveOrUpdate(pago);
    }

    @MutationMapping
    public Boolean deletePago(@Argument Long pagoId) {
        try {
            pagoService.delete(pagoId);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private LocalDate parseFechaPago(String fechaPago) {
        try {
            return LocalDate.parse(fechaPago);
        } catch (DateTimeParseException ex) {
            throw new RuntimeException("Formato de fecha inválido. Usa el formato ISO-8601: yyyy-MM-dd", ex);
        }
    }
}

