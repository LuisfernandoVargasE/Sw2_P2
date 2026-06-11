package com.facturas.service;

import com.facturas.entity.Estado;
import com.facturas.entity.Factura;
import com.facturas.repository.EstadoRepository;
import com.facturas.repository.FacturaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class FacturaService {

    private final FacturaRepository facturaRepository;
    private final EstadoRepository estadoRepository;
    private final PushNotificationService pushNotificationService;

    public FacturaService(FacturaRepository facturaRepository,
                          EstadoRepository estadoRepository,
                          PushNotificationService pushNotificationService) {
        this.facturaRepository = facturaRepository;
        this.estadoRepository = estadoRepository;
        this.pushNotificationService = pushNotificationService;
    }

    @Transactional(readOnly = true)
    public List<Factura> getFacturas() {
        return facturaRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Factura> getFacturasByClienteId(Integer clienteId) {
        return facturaRepository.findByClienteId(clienteId);
    }

    @Transactional(readOnly = true)
    public Optional<Factura> getFactura(Long facturaId) {
        return facturaRepository.findById(facturaId);
    }

    @Transactional
    public Factura createFactura(Integer clienteId,
                                 String fechaLectura,
                                 String descripcion,
                                 Double monto,
                                 Long estadoId,
                                 String estadoNombre) {
        Factura factura = new Factura();
        factura.setClienteId(clienteId);
        factura.setFechaLectura(parseFecha(fechaLectura));
        factura.setDescripcion(descripcion);
        factura.setMonto(monto != null ? monto : 0D);
        factura.setEstado(resolveEstado(estadoId, estadoNombre));

        Factura facturaGuardada = facturaRepository.save(factura);

        pushNotificationService.notificarAsignacionFactura(clienteId, facturaGuardada);

        return facturaGuardada;
    }

    @Transactional
    public Factura updateFactura(Long facturaId,
                                 Integer clienteId,
                                 String fechaLectura,
                                 String descripcion,
                                 Double monto,
                                 Long estadoId,
                                 String estadoNombre) {
        Factura factura = facturaRepository.findById(facturaId)
                .orElseThrow(() -> new IllegalArgumentException("Factura no encontrada con ID: " + facturaId));

        if (clienteId != null) {
            factura.setClienteId(clienteId);
        }
        if (fechaLectura != null) {
            factura.setFechaLectura(parseFecha(fechaLectura));
        }
        if (descripcion != null) {
            factura.setDescripcion(descripcion);
        }
        if (monto != null) {
            factura.setMonto(monto);
        }
        if (estadoId != null || (estadoNombre != null && !estadoNombre.isBlank())) {
            factura.setEstado(resolveEstado(estadoId, estadoNombre));
        }

        return facturaRepository.save(factura);
    }

    @Transactional
    public boolean deleteFactura(Long facturaId) {
        if (!facturaRepository.existsById(facturaId)) {
            return false;
        }
        facturaRepository.deleteById(facturaId);
        return true;
    }

    @Transactional(readOnly = true)
    public List<Estado> getEstados() {
        return estadoRepository.findAll();
    }

    private Estado resolveEstado(Long estadoId, String estadoNombre) {
        if (estadoId != null) {
            return estadoRepository.findById(estadoId)
                    .orElseThrow(() -> new IllegalArgumentException("Estado no encontrado con ID: " + estadoId));
        }

        if (estadoNombre != null && !estadoNombre.isBlank()) {
            return estadoRepository.findByNombreIgnoreCase(estadoNombre)
                    .orElseThrow(() -> new IllegalArgumentException("Estado no encontrado con nombre: " + estadoNombre));
        }

        return estadoRepository.findByNombreIgnoreCase("Pendiente")
                .orElseThrow(() -> new IllegalStateException("Debe existir un estado 'Pendiente' en la base de datos"));
    }

    private LocalDate parseFecha(String fecha) {
        return LocalDate.parse(fecha);
    }
}

