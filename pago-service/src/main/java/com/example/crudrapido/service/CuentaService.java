package com.example.crudrapido.service;

import com.example.crudrapido.entity.Cuenta;
import com.example.crudrapido.repository.CuentaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class CuentaService {

    @Autowired
    CuentaRepository cuentaRepository;

    public List<Cuenta> getCuenta(){
        return cuentaRepository.findAll();
    }

    public Optional<Cuenta> getCuenta(Long id){
        return cuentaRepository.findById(id);
    }
    public Optional<Cuenta> getCuentaByClienteId(Integer clienteId){
        return cuentaRepository.findByClienteId(clienteId);
    }

    public Cuenta saveOrUpdate(Cuenta cuenta){
        return cuentaRepository.save(cuenta);
    }

    public void delete(Long id){
        cuentaRepository.deleteById(id);
    }

}
