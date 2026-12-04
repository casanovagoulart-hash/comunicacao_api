package com.luizalebs.comunicacao_api.infraestructure.client.config;

import feign.Response;
import feign.codec.ErrorDecoder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public class FeingError implements ErrorDecoder {

    @Override
    public Exception decode(String methodKey, Response response) {
        String mensagemErro = extrairMensagemErro(response);

        return switch (response.status()) {
            case 400 -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Erro: " + mensagemErro);
            case 401 -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Não autorizado: " + mensagemErro);
            case 403 -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado: " + mensagemErro);
            case 404 -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Não encontrado: " + mensagemErro);
            case 409 -> new ResponseStatusException(HttpStatus.CONFLICT, "Conflito: " + mensagemErro);
            default -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Erro na integração: " + mensagemErro);
        };
    }

    private String extrairMensagemErro(Response response) {
        try {
            if (Objects.isNull(response.body())) {
                return "";
            }
            return new String(response.body().asInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Falha ao ler resposta de erro.", e);
        }
    }
}
