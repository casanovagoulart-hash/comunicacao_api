package com.luizalebs.comunicacao_api.api;

import com.luizalebs.comunicacao_api.api.dto.ComunicacaoInDTO;
import com.luizalebs.comunicacao_api.api.dto.ComunicacaoOutDTO;
import com.luizalebs.comunicacao_api.business.service.ComunicacaoService;
import com.luizalebs.comunicacao_api.infraestructure.enums.ModoEnvioEnum;
import com.luizalebs.comunicacao_api.infraestructure.enums.StatusEnvioEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ComunicacaoControllerTest {

    @Mock
    private ComunicacaoService service;

    @InjectMocks
    private ComunicacaoController controller;

    private ComunicacaoInDTO inDTO;
    private ComunicacaoOutDTO outDTO;

    @BeforeEach
    void setUp() {
        LocalDateTime agora = LocalDateTime.of(2026, 12, 4, 18, 0);

        inDTO = ComunicacaoInDTO.builder()
                .dataHoraEnvio(agora)
                .nomeDestinatario("Casanova")
                .emailDestinatario("usuario@email.com")
                .telefoneDestinatario("+5521999999999")
                .mensagem("sms_appointment_reminders")
                .modoDeEnvio(ModoEnvioEnum.SMS)
                .build();

        outDTO = ComunicacaoOutDTO.builder()
                .id(1L)
                .dataHoraEnvio(agora)
                .nomeDestinatario("Casanova")
                .emailDestinatario("usuario@email.com")
                .telefoneDestinatario("+5521999999999")
                .mensagem("sms_appointment_reminders")
                .modoDeEnvio(ModoEnvioEnum.SMS)
                .statusEnvio(StatusEnvioEnum.ENVIADO)
                .build();
    }

    @Test
    @DisplayName("POST /comunicacao/agendar deve retornar 200 OK com dados persistidos")
    void deveAgendarComunicacao() {
        when(service.agendarComunicacao(inDTO)).thenReturn(outDTO);

        ResponseEntity<ComunicacaoOutDTO> response = controller.agendar(inDTO);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1L, response.getBody().getId());
        assertEquals(StatusEnvioEnum.ENVIADO, response.getBody().getStatusEnvio());
        verify(service, times(1)).agendarComunicacao(inDTO);
    }

    @Test
    @DisplayName("GET /comunicacao deve retornar 200 OK com lista de comunicações")
    void deveBuscarStatus() {
        when(service.buscarStatusComunicacao("usuario@email.com")).thenReturn(List.of(outDTO));

        ResponseEntity<List<ComunicacaoOutDTO>> response = controller.buscarStatus("usuario@email.com");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        verify(service, times(1)).buscarStatusComunicacao("usuario@email.com");
    }

    @Test
    @DisplayName("PATCH /comunicacao/cancelar/{id} deve retornar 200 OK com status CANCELADO")
    void deveCancelarComunicacao() {
        outDTO.setStatusEnvio(StatusEnvioEnum.CANCELADO);
        when(service.alterarStatusComunicacao(1L)).thenReturn(outDTO);

        ResponseEntity<ComunicacaoOutDTO> response = controller.cancelarStatus(1L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(StatusEnvioEnum.CANCELADO, response.getBody().getStatusEnvio());
        verify(service, times(1)).alterarStatusComunicacao(1L);
    }
}
