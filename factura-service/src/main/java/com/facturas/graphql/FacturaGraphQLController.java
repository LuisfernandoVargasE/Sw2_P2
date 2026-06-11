package com.facturas.graphql;

import com.facturas.entity.Estado;
import com.facturas.entity.Factura;
import com.facturas.service.FacturaService;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.List;

@Controller
public class FacturaGraphQLController {

    private final FacturaService facturaService;

    public FacturaGraphQLController(FacturaService facturaService) {
        this.facturaService = facturaService;
    }

    @QueryMapping
    public List<Factura> getAllFacturas() {
        return facturaService.getFacturas();
    }

    @QueryMapping
    public List<Factura> getFacturasByClienteId(@Argument Integer clienteId) {
        return facturaService.getFacturasByClienteId(clienteId);
    }

    @QueryMapping
    public Factura getFacturaById(@Argument Long facturaId) {
        return facturaService.getFactura(facturaId).orElse(null);
    }

    @QueryMapping
    public List<Estado> getAllEstados() {
        return facturaService.getEstados();
    }

    @MutationMapping
    public Factura createFactura(@Argument Integer clienteId,
                                 @Argument String fechaLectura,
                                 @Argument String descripcion,
                                 @Argument Double monto,
                                 @Argument Long estadoId,
                                 @Argument String estadoNombre) {
        return facturaService.createFactura(clienteId, fechaLectura, descripcion, monto, estadoId, estadoNombre);
    }

    @MutationMapping
    public Factura updateFactura(@Argument Long facturaId,
                                 @Argument Integer clienteId,
                                 @Argument String fechaLectura,
                                 @Argument String descripcion,
                                 @Argument Double monto,
                                 @Argument Long estadoId,
                                 @Argument String estadoNombre) {
        return facturaService.updateFactura(facturaId, clienteId, fechaLectura, descripcion, monto, estadoId, estadoNombre);
    }

    @MutationMapping
    public Boolean deleteFactura(@Argument Long facturaId) {
        return facturaService.deleteFactura(facturaId);
    }
}

