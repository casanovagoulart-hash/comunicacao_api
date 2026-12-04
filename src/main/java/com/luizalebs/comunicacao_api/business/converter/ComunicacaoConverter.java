package com.luizalebs.comunicacao_api.business.converter;

import com.luizalebs.comunicacao_api.api.dto.ComunicacaoInDTO;
import com.luizalebs.comunicacao_api.api.dto.ComunicacaoOutDTO;
import com.luizalebs.comunicacao_api.infraestructure.entities.ComunicacaoEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Mapper declarativo gerenciado pelo MapStruct para conversão em tempo de compilação
 * entre DTOs de entrada/saída e a entidade JPA {@link ComunicacaoEntity}.
 */
@Mapper(componentModel = "spring")
public interface ComunicacaoConverter {

    /**
     * Converte o DTO de entrada em entidade JPA ignorando o ID (gerado automaticamente pelo MySQL).
     */
    @Mapping(target = "id", ignore = true)
    ComunicacaoEntity paraEntity(ComunicacaoInDTO dto);

    /**
     * Converte a entidade persistida no DTO de resposta da API.
     */
    ComunicacaoOutDTO paraDTO(ComunicacaoEntity entity);
}
