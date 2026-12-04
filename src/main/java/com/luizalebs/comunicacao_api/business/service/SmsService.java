package com.luizalebs.comunicacao_api.business.service;

import com.twilio.Twilio;
import com.twilio.exception.ApiException;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Serviço de domínio responsável pelo disparo transacional de mensagens SMS via SDK oficial da Twilio.
 *
 * <p><b>Modos de Operação e Limitações do Provedor:</b></p>
 * <ol>
 *   <li><b>Modo Simulação ({@code AC_FICTICIO...}):</b> Ativado automaticamente quando não há credenciais
 *       reais no {@code .env}. Registra a tentativa no log sem realizar chamadas externas nem consumir cota.</li>
 *   <li><b>Modo Twilio Free Trial (Limitação de Template):</b> Contas gratuitas da Twilio bloqueiam texto
 *       livre via API (erro {@code Invalid template name. Trial accounts can only use predefined SMS templates})
 *       e restringem o envio a números verificados no painel. Este serviço captura essa exceção específica e
 *       executa fallback transparente usando o template oficial {@value #TWILIO_TRIAL_TEMPLATE}.</li>
 *   <li><b>Modo Produção (Conta Twilio Paga):</b> Envia texto livre diretamente sem alterar código-fonte.</li>
 * </ol>
 */
@Slf4j
@Service
public class SmsService {

    /** Identificador do template pré-aprovado exigido pelo ambiente gratuito (Trial) da Twilio. */
    private static final String TWILIO_TRIAL_TEMPLATE = "sms_appointment_reminders";

    /** Expressão regular para validar padrão internacional brasileiro: +55 + DDD (2 dígitos) + número (8 ou 9 dígitos). */
    private static final String REGEX_TELEFONE_BR = "^\\+55\\d{10,11}$";

    @Value("${twilio.account-sid}")
    private String accountSid;

    @Value("${twilio.auth-token}")
    private String authToken;

    @Value("${twilio.phone-number}")
    private String fromPhoneNumber;

    /**
     * Inicializa o cliente HTTP estático da Twilio apenas quando credenciais reais estão configuradas.
     */
    @PostConstruct
    public void init() {
        if (isCredencialReal()) {
            Twilio.init(accountSid, authToken);
        }
    }

    /**
     * Valida o formato E.164 brasileiro e executa o envio do SMS.
     *
     * @param telefoneDestino Número do destinatário no formato {@code +55DDDNUMERO}.
     * @param textoMensagem   Conteúdo da mensagem ou identificador de template Twilio.
     * @throws IllegalArgumentException Se o telefone não atender ao padrão obrigatório {@code +55 + DDD}.
     */
    public void enviarSms(String telefoneDestino, String textoMensagem) {
        if (telefoneDestino == null || !telefoneDestino.matches(REGEX_TELEFONE_BR)) {
            throw new IllegalArgumentException(
                    "Telefone inválido. É obrigatório informar +55 + DDD + número (ex: +5521999999999)."
            );
        }

        // Trava de segurança para ambientes de desenvolvimento/portfólio sem credenciais ativas
        if (!isCredencialReal()) {
            log.info("[SIMULAÇÃO SMS] Disparo simulado registrado para destino validado | Tamanho da mensagem: {} chars",
                    textoMensagem != null ? textoMensagem.length() : 0);
            return;
        }

        try {
            dispararTwilio(telefoneDestino, textoMensagem);
            log.info("SMS transacional enviado com sucesso via Twilio API.");
        } catch (ApiException e) {
            // Tratamento defensivo para contas Twilio Free Trial que bloqueiam texto livre
            if (e.getMessage() != null && e.getMessage().contains("predefined SMS templates")) {
                log.warn("Limitação Twilio Trial detectada: texto livre bloqueado pelo provedor. Executando fallback com template oficial '{}'.",
                        TWILIO_TRIAL_TEMPLATE);
                dispararTwilio(telefoneDestino, TWILIO_TRIAL_TEMPLATE);
            } else {
                throw e;
            }
        }
    }

    private boolean isCredencialReal() {
        return accountSid != null && !accountSid.isBlank() && !accountSid.startsWith("AC_FICTICIO");
    }

    private void dispararTwilio(String telefoneDestino, String body) {
        Message.creator(
                new PhoneNumber(telefoneDestino),
                new PhoneNumber(fromPhoneNumber),
                body
        ).create();
    }
}
