package com.luizalebs.comunicacao_api.business.service;

import com.luizalebs.comunicacao_api.api.dto.ComunicacaoInDTO;
import com.luizalebs.comunicacao_api.api.dto.ComunicacaoOutDTO;
import com.luizalebs.comunicacao_api.api.dto.NotificacaoEmailDTO;
import com.luizalebs.comunicacao_api.business.converter.ComunicacaoConverter;
import com.luizalebs.comunicacao_api.infraestructure.client.config.NotificacaoClient;
import com.luizalebs.comunicacao_api.infraestructure.entities.ComunicacaoEntity;
import com.luizalebs.comunicacao_api.infraestructure.enums.ModoEnvioEnum;
import com.luizalebs.comunicacao_api.infraestructure.enums.StatusEnvioEnum;
import com.luizalebs.comunicacao_api.infraestructure.repositories.ComunicacaoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;

/**
 * Camada de regras de negócio responsável por orquestrar o agendamento, disparo
 * multicanal (SMS via Twilio / E-mail via Notificação API) e rastreamento no MySQL.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComunicacaoService {

    private final ComunicacaoRepository repository;
    private final ComunicacaoConverter converter;
    private final SmsService smsService;
    private final NotificacaoClient notificacaoClient;

    public ComunicacaoOutDTO agendarComunicacao(ComunicacaoInDTO dto) {
        if (Objects.isNull(dto)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dados da comunicação são obrigatórios.");
        }

        if (dto.getModoDeEnvio() == ModoEnvioEnum.SMS) {
            smsService.enviarSms(dto.getTelefoneDestinatario(), dto.getMensagem());
            dto.setStatusEnvio(StatusEnvioEnum.ENVIADO);
        } else if (dto.getModoDeEnvio() == ModoEnvioEnum.EMAIL) {
            dispararEmailExterno(dto);
            dto.setStatusEnvio(StatusEnvioEnum.ENVIADO);
        } else {
            dto.setStatusEnvio(StatusEnvioEnum.PENDENTE);
        }

        ComunicacaoEntity entity = converter.paraEntity(dto);
        ComunicacaoEntity salva = repository.save(entity);
        return converter.paraDTO(salva);
    }

    private void dispararEmailExterno(ComunicacaoInDTO dto) {
        if (dto.getEmailDestinatario() == null || dto.getEmailDestinatario().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O e-mail do destinatário é obrigatório para envio via EMAIL.");
        }

        NotificacaoEmailDTO emailPayload = NotificacaoEmailDTO.builder()
                .nomeTarefa("Comunicação Agendada - " + (dto.getNomeDestinatario() != null ? dto.getNomeDestinatario() : "Destinatário"))
                .descricao(dto.getMensagem())
                .dataEvento(dto.getDataHoraEnvio())
                .emailUsuario(dto.getEmailDestinatario())
                .statusNotificacaoEnum("PENDENTE")
                .build();

        notificacaoClient.enviarEmail(emailPayload);
        log.info("E-mail transacional encaminhado com sucesso ao microsserviço de Notificação.");
    }

    public List<ComunicacaoOutDTO> buscarStatusComunicacao(String emailDestinatario) {
        List<ComunicacaoEntity> lista = repository.findByEmailDestinatario(emailDestinatario);
        if (lista.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Nenhuma comunicação encontrada para o e-mail informado.");
        }
        return lista.stream().map(converter::paraDTO).toList();
    }

    public ComunicacaoOutDTO alterarStatusComunicacao(Long id) {
        ComunicacaoEntity entity = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comunicação não encontrada para o ID: " + id));

        entity.setStatusEnvio(StatusEnvioEnum.CANCELADO);
        return converter.paraDTO(repository.save(entity));
    }
}
