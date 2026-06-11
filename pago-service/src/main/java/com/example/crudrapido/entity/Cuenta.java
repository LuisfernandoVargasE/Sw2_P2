package com.example.crudrapido.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.util.List;
import jakarta.persistence.Transient;

@Data
@Entity
@Table(name = "tbl_cuenta")
public class Cuenta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cuenta")
    private Long cuentaId;

    @Column(name = "id_cliente", nullable = false)
    private Integer clienteId;

    // RELACIÓN ONE-TO-MANY: Una cuenta tiene muchos movimientos
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(mappedBy = "cuenta", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Movimiento> movimientos;

    // RELACIÓN ONE-TO-MANY: Una cuenta tiene muchos pagos
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(mappedBy = "cuenta", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Pago> pagos;

    @Transient
    private Double saldo;
}
