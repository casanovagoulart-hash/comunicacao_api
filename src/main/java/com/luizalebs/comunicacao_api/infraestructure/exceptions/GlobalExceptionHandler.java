package com.luizalebs.comunicacao_api.infraestructure.exceptions;

import com.twilio.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

/**
 * Interceptador global de exceções REST responsável por padronizar todas as respostas
 * de erro HTTP do microsserviço {@code comunicacao_api}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Captura erros de validação de Bean Validation (@Pattern, @NotBlank) nos DTOs de entrada.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDTO> handleValidationException(
            MethodArgumentNotValidException ex, HttpServletRequest request) {

        String mensagens = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));

        return buildResponse(HttpStatus.BAD_REQUEST, "Erro de Validação", mensagens, request);
    }

    /**
     * Captura exceções de negócio lançadas com status HTTP explícito (400, 404, etc.).
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponseDTO> handleResponseStatusException(
            ResponseStatusException ex, HttpServletRequest request) {

        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String mensagem = ex.getReason() != null ? ex.getReason() : status.getReasonPhrase();
        return buildResponse(status, status.getReasonPhrase(), mensagem, request);
    }

    /**
     * Captura argumentos inválidos (ex.: telefone fora do padrão +55 + DDD).
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponseDTO> handleIllegalArgumentException(
            IllegalArgumentException ex, HttpServletRequest request) {

        return buildResponse(HttpStatus.BAD_REQUEST, "Requisição Inválida", ex.getMessage(), request);
    }

    /**
     * Captura falhas retornadas pela API externa da Twilio sem expor stack trace interno.
     */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponseDTO> handleTwilioApiException(
            ApiException ex, HttpServletRequest request) {

        return buildResponse(HttpStatus.BAD_GATEWAY, "Erro no Provedor SMS (Twilio)", ex.getMessage(), request);
    }

    private ResponseEntity<ErrorResponseDTO> buildResponse(
            HttpStatus status, String error, String message, HttpServletRequest request) {

        ErrorResponseDTO body = ErrorResponseDTO.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(error)
                .message(message)
                .path(request.getRequestURI())
                .build();

        return ResponseEntity.status(status).body(body);
    }
}
