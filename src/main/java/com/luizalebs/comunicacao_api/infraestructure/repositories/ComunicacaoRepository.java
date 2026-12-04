package com.luizalebs.comunicacao_api.infraestructure.repositories;

import com.luizalebs.comunicacao_api.infraestructure.entities.ComunicacaoEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComunicacaoRepository extends JpaRepository<ComunicacaoEntity, Long> {

    List<ComunicacaoEntity> findByEmailDestinatario(String emailDestinatario);
}
