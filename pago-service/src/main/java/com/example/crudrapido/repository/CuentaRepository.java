package com.example.crudrapido.repository;

import com.example.crudrapido.entity.Cuenta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CuentaRepository extends JpaRepository<Cuenta, Long> {

    Optional<Cuenta> findByClienteId(Integer clienteId);

    @Query(value = "SELECT * FROM tbl_cuenta WHERE id_cliente = :clienteId", nativeQuery = true)
    Optional<Cuenta> findCuentaByClienteId(@Param("clienteId") Integer clienteId);

    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM Movimiento m WHERE m.cuenta.cuentaId = :cuentaId")
    Double obtenerSaldoPorCuenta(@Param("cuentaId") Long cuentaId);
}
