package com.facturas.entity;

import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "tbl_estado")
public class Estado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_estado")
    private Long estadoId;

    @Column(name = "nombre", nullable = false, unique = true, length = 50)
    private String nombre;
}

