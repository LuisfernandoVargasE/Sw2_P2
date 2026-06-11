package com.example.crudrapido.repository;

import com.example.crudrapido.entity.Pago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PagoRepository extends JpaRepository<Pago, Long> {
    
    // MÉTODO 1: Query Methods (métodos derivados)
    // Spring genera la consulta automáticamente basándose en el nombre del método
    Optional<Pago> findByFacturaId(Integer facturaId);

    @Query(value = "SELECT * FROM tbl_pago WHERE id_factura = :facturaId", nativeQuery = true)
    Optional<Pago> findPagoByFacturaId(@Param("facturaId") Integer facturaId);
}
