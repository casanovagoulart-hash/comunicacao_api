package com.luizalebs.comunicacao_api.business.service;

import com.luizalebs.comunicacao_api.api.dto.ComunicacaoInDTO;
import com.luizalebs.comunicacao_api.api.dto.ComunicacaoOutDTO;
import com.luizalebs.comunicacao_api.business.converter.ComunicacaoConverter;
import com.luizalebs.comunicacao_api.infraestructure.entities.ComunicacaoEntity;
import com.luizalebs.comunicacao_api.infraestructure.enums.ModoEnvioEnum;
import com.luizalebs.comunicacao_api.infraestructure.enums.StatusEnvioEnum;
import com.luizalebs.comunicacao_api.infraestructure.repositories.ComunicacaoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;

/**
 * Camada de regras de negócio responsável por orquestrar o agendamento, disparo e
 * rastreamento de status das comunicações persistidas no banco MySQL.
 */
@Service
@RequiredArgsConstructor
public class ComunicacaoService {

    private final ComunicacaoRepository repository;
    private final ComunicacaoConverter converter;
    private final SmsService smsService;

    /**
     * Registra uma nova comunicação e executa o disparo conforme o canal escolhido.
     *
     * <p><b>Comportamento por Canal:</b></p>
     * <ul>
     *   <li><b>SMS:</b> Realiza o disparo síncrono imediato via {@link SmsService} (Twilio) e marca
     *       o registro como {@link StatusEnvioEnum#ENVIADO} antes de persistir no MySQL.</li>
     *   <li><b>EMAIL:</b> Como o envio SMTP dedicado reside no microsserviço {@code notificacao},
     *       este serviço persiste a solicitação como {@link StatusEnvioEnum#PENDENTE} para consumo futuro.</li>
     * </ul>
     *
     * @param dto Dados validados da comunicação.
     * @return DTO de saída contendo o ID gerado e o status atualizado.
     */
    public ComunicacaoOutDTO agendarComunicacao(ComunicacaoInDTO dto) {
        if (Objects.isNull(dto)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dados da comunicação são obrigatórios.");
        }

        if (dto.getModoDeEnvio() == ModoEnvioEnum.SMS) {
            smsService.enviarSms(dto.getTelefoneDestinatario(), dto.getMensagem());
            dto.setStatusEnvio(StatusEnvioEnum.ENVIADO);
        } else {
            // Canal EMAIL fica aguardando processamento assíncrono pelo microsserviço de Notificação
            dto.setStatusEnvio(StatusEnvioEnum.PENDENTE);
        }

        ComunicacaoEntity entity = converter.paraEntity(dto);
        ComunicacaoEntity salva = repository.save(entity);
        return converter.paraDTO(salva);
    }

    /**
     * Consulta o histórico de comunicações associadas a um e-mail de destinatário.
     *
     * @param emailDestinatario E-mail utilizado no cadastro da comunicação.
     * @return Lista de comunicações encontradas.
     * @throws ResponseStatusException HTTP 404 caso não existam registros para o e-mail informado.
     */
    public List<ComunicacaoOutDTO> buscarStatusComunicacao(String emailDestinatario) {
        List<ComunicacaoEntity> lista = repository.findByEmailDestinatario(emailDestinatario);
        if (lista.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Nenhuma comunicação encontrada para o e-mail informado.");
        }
        return lista.stream().map(converter::paraDTO).toList();
    }

    /**
     * Realiza o cancelamento lógico de uma comunicação agendada, alterando seu status para
     * {@link StatusEnvioEnum#CANCELADO} sem apagar o histórico de auditoria no banco.
     *
     * @param id Identificador único do registro no MySQL.
     * @return DTO atualizado com o status {@code CANCELADO}.
     * @throws ResponseStatusException HTTP 404 caso o ID não exista.
     */
    public ComunicacaoOutDTO alterarStatusComunicacao(Long id) {
        ComunicacaoEntity entity = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comunicação não encontrada para o ID: " + id));

        entity.setStatusEnvio(StatusEnvioEnum.CANCELADO);
        return converter.paraDTO(repository.save(entity));
    }
}
