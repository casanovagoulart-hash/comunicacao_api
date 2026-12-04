package com.luizalebs.comunicacao_api.api.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.luizalebs.comunicacao_api.infraestructure.enums.ModoEnvioEnum;
import com.luizalebs.comunicacao_api.infraestructure.enums.StatusEnvioEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.*;

import java.time.LocalDateTime;

/**
 * DTO de entrada (Request) do microsserviço {@code comunicacao_api} para o endpoint {@code POST /comunicacao/agendar}.
 *
 * <p><b>Limitações Técnicas por Canal de Disparo:</b></p>
 * <ul>
 *   <li><b>Canal SMS (Provedor Twilio Free Trial):</b> Contas gratuitas exigem que o número de
 *       destino esteja previamente verificado no painel da Twilio, possuem cota total limitada
 *       (100 mensagens / 30 dias) e aceitam apenas identificadores de templates pré-aprovados
 *       (ex.: {@code sms_appointment_reminders}). O envio de texto livre via SMS requer upgrade
 *       da conta Twilio.</li>
 *   <li><b>Canal EMAIL:</b> Aceita texto livre sem restrição de templates pré-aprovados, ficando
 *       registrado como {@code PENDENTE} na base MySQL para processamento assíncrono.</li>
 * </ul>
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ComunicacaoInDTO {

    @Schema(
            type = "string",
            description = "Data e hora programada para o envio no formato brasileiro (dd-MM-yyyy HH:mm:ss).",
            example = "03-12-2026 17:00:00"
    )
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
    private LocalDateTime dataHoraEnvio;

    @Schema(
            description = "Nome completo do destinatário (livre para edição).",
            example = "Nome do Destinatário"
    )
    private String nomeDestinatario;

    @Schema(
            description = "E-mail válido do destinatário (utilizado para consultas e disparos via canal EMAIL).",
            example = "usuario@email.com"
    )
    private String emailDestinatario;

    @Schema(
            description = "Telefone celular no padrão internacional E.164. Uso obrigatório de +55 + DDD + número (ex: +5521999999999). Em contas Twilio Trial, o número deve estar validado no painel do provedor.",
            example = "+5521999999999"
    )
    @Pattern(
            regexp = "^\\+55\\d{10,11}$",
            message = "O telefone deve seguir o formato obrigatório +55 + DDD + número (ex: +5521999999999)."
    )
    private String telefoneDestinatario;

    @Schema(
            description = "Conteúdo da mensagem. ATENÇÃO (Limitação Twilio SMS Trial): Em contas gratuitas da Twilio, o disparo SMS aceita apenas templates pré-aprovados (ex: 'sms_appointment_reminders'); caso seja enviado texto livre, o microsserviço aplicará fallback automático para o template oficial. Para texto livre sem restrições, utilize modoDeEnvio = EMAIL.",
            example = "sms_appointment_reminders"
    )
    @NotBlank(message = "O conteúdo da mensagem não pode estar vazio.")
    private String mensagem;

    @Schema(
            description = "Canal de disparo desejado: selecione EMAIL (registro pendente para fila SMTP) ou SMS (disparo síncrono via Twilio).",
            allowableValues = {"EMAIL", "SMS"},
            example = "SMS"
    )
    private ModoEnvioEnum modoDeEnvio;

    /**
     * Campo controlado internamente pela regra de negócio ({@code ComunicacaoService}).
     * Ocultado do contrato JSON de entrada via {@code @JsonIgnore} para evitar manipulação externa.
     */
    @JsonIgnore
    private StatusEnvioEnum statusEnvio;
}
