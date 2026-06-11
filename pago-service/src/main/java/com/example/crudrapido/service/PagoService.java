package com.example.crudrapido.service;

import com.example.crudrapido.entity.Cuenta;
import com.example.crudrapido.entity.Pago;
import com.example.crudrapido.repository.CuentaRepository;
import com.example.crudrapido.repository.PagoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class PagoService {

    @Autowired
    private PagoRepository pagoRepository;

    @Autowired
    private CuentaRepository cuentaRepository;

    public List<Pago> getPago(){
        return pagoRepository.findAll();
    }

    public Optional<Pago> getPago(Long id){
        return pagoRepository.findById(id);
    }

    public Optional<Pago> getPagoByFacturaId(Integer facturaId){
        return pagoRepository.findByFacturaId(facturaId);
    }

    public Pago saveOrUpdate(Pago pago){
        return pagoRepository.save(pago);
    }

    public void delete(Long id){
        pagoRepository.deleteById(id);
    }

    public Optional<Cuenta> getCuentaReference(Long cuentaId){
        return cuentaRepository.findById(cuentaId);
    }
}
