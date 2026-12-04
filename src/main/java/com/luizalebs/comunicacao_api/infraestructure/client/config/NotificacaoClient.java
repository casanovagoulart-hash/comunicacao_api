package com.luizalebs.comunicacao_api.infraestructure.client.config;

import com.luizalebs.comunicacao_api.api.dto.NotificacaoEmailDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Cliente HTTP declarativo (OpenFeign) para comunicação síncrona
 * com o microsserviço de envio de e-mails ({@code notificacao}).
 */
@FeignClient(name = "notificacao", url = "${notificacao.url}")
public interface NotificacaoClient {

    @PostMapping("/email")
    void enviarEmail(@RequestBody NotificacaoEmailDTO dto);
}
