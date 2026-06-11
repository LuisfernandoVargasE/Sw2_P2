package com.example.crudrapido.service;

import com.example.crudrapido.entity.Cuenta;
import com.example.crudrapido.entity.Movimiento;
import com.example.crudrapido.repository.CuentaRepository;
import com.example.crudrapido.repository.MovimientoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class MovimientoService {

    @Autowired
    private MovimientoRepository movimientoRepository;

    @Autowired
    private CuentaRepository cuentaRepository;

    public List<Movimiento> getMovimientos() {
        return movimientoRepository.findAll();
    }

    public Optional<Movimiento> getMovimiento(Long movimientoId) {
        return movimientoRepository.findById(movimientoId);
    }

    public List<Movimiento> getMovimientosPorCuenta(Long cuentaId) {
        return movimientoRepository.findByCuentaId(cuentaId);
    }

    public Movimiento registrarMovimiento(Integer clienteId, Long cuentaId, LocalDate fecha, Double monto) {
        if (fecha == null) {
            fecha = LocalDate.now();
        }
        if (monto == null) {
            throw new IllegalArgumentException("El monto del movimiento es obligatorio");
        }
        Cuenta cuenta = obtenerCuenta(clienteId, cuentaId);
        Movimiento movimiento = new Movimiento();
        movimiento.setCuenta(cuenta);
        movimiento.setFecha(fecha);
        movimiento.setMonto(monto);
        return movimientoRepository.save(movimiento);
    }

    private Cuenta obtenerCuenta(Integer clienteId, Long cuentaId) {
        if (cuentaId != null) {
            return cuentaRepository.findById(cuentaId)
                    .orElseThrow(() -> new IllegalArgumentException("Cuenta no encontrada (ID: " + cuentaId + ")"));
        }
        if (clienteId == null) {
            throw new IllegalArgumentException("Debe proporcionar el ID del cliente o de la cuenta");
        }
        return cuentaRepository.findByClienteId(clienteId)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró cuenta para el cliente " + clienteId));
    }
}

