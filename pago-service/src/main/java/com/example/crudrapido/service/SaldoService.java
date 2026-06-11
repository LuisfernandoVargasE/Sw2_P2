package com.example.crudrapido.service;

import com.example.crudrapido.entity.Cuenta;
import com.example.crudrapido.repository.CuentaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class SaldoService {

    @Autowired
    private CuentaRepository cuentaRepository;

    public double calcularSaldo(Cuenta cuenta) {
        if (cuenta == null || cuenta.getCuentaId() == null) {
            return 0;
        }
        Double suma = cuentaRepository.obtenerSaldoPorCuenta(cuenta.getCuentaId());
        if (suma == null) {
            return 0;
        }
        return BigDecimal.valueOf(suma)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}

