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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ComunicacaoServiceTest {

    @Mock
    private ComunicacaoRepository repository;

    @Mock
    private ComunicacaoConverter converter;

    @Mock
    private SmsService smsService;

    @Mock
    private NotificacaoClient notificacaoClient;

    @InjectMocks
    private ComunicacaoService service;

    private ComunicacaoInDTO inDTO;
    private ComunicacaoEntity entity;
    private ComunicacaoOutDTO outDTO;

    @BeforeEach
    void setUp() {
        LocalDateTime dataEnvio = LocalDateTime.of(2026, 12, 4, 18, 0);

        inDTO = ComunicacaoInDTO.builder()
                .dataHoraEnvio(dataEnvio)
                .nomeDestinatario("Destinatário Teste")
                .emailDestinatario("teste@email.com")
                .telefoneDestinatario("+5521999999999")
                .mensagem("sms_appointment_reminders")
                .modoDeEnvio(ModoEnvioEnum.SMS)
                .build();

        entity = ComunicacaoEntity.builder()
                .id(1L)
                .dataHoraEnvio(dataEnvio)
                .nomeDestinatario("Destinatário Teste")
                .emailDestinatario("teste@email.com")
                .telefoneDestinatario("+5521999999999")
                .mensagem("sms_appointment_reminders")
                .modoDeEnvio(ModoEnvioEnum.SMS)
                .statusEnvio(StatusEnvioEnum.ENVIADO)
                .build();

        outDTO = ComunicacaoOutDTO.builder()
                .id(1L)
                .dataHoraEnvio(dataEnvio)
                .nomeDestinatario("Destinatário Teste")
                .emailDestinatario("teste@email.com")
                .telefoneDestinatario("+5521999999999")
                .mensagem("sms_appointment_reminders")
                .modoDeEnvio(ModoEnvioEnum.SMS)
                .statusEnvio(StatusEnvioEnum.ENVIADO)
                .build();
    }

    @Test
    @DisplayName("Deve disparar SMS com sucesso e salvar status como ENVIADO")
    void deveAgendarEDispararSmsComSucesso() {
        when(converter.paraEntity(inDTO)).thenReturn(entity);
        when(repository.save(entity)).thenReturn(entity);
        when(converter.paraDTO(entity)).thenReturn(outDTO);

        ComunicacaoOutDTO resultado = service.agendarComunicacao(inDTO);

        assertNotNull(resultado);
        assertEquals(StatusEnvioEnum.ENVIADO, resultado.getStatusEnvio());
        verify(smsService, times(1)).enviarSms("+5521999999999", "sms_appointment_reminders");
        verify(notificacaoClient, never()).enviarEmail(any());
        verify(repository, times(1)).save(entity);
    }

    @Test
    @DisplayName("Deve disparar E-mail externo via OpenFeign quando modoDeEnvio for EMAIL")
    void deveAgendarEDispararEmailComSucesso() {
        inDTO.setModoDeEnvio(ModoEnvioEnum.EMAIL);
        inDTO.setMensagem("Lembrete por e-mail");
        outDTO.setModoDeEnvio(ModoEnvioEnum.EMAIL);

        when(converter.paraEntity(inDTO)).thenReturn(entity);
        when(repository.save(entity)).thenReturn(entity);
        when(converter.paraDTO(entity)).thenReturn(outDTO);

        ComunicacaoOutDTO resultado = service.agendarComunicacao(inDTO);

        assertNotNull(resultado);
        assertEquals(StatusEnvioEnum.ENVIADO, resultado.getStatusEnvio());
        verify(notificacaoClient, times(1)).enviarEmail(any(NotificacaoEmailDTO.class));
        verify(smsService, never()).enviarSms(any(), any());
    }

    @Test
    @DisplayName("Deve lançar 400 Bad Request quando modoDeEnvio for EMAIL e emailDestinatario estiver vazio")
    void deveLancarErroQuandoEmailDestinatarioVazio() {
        inDTO.setModoDeEnvio(ModoEnvioEnum.EMAIL);
        inDTO.setEmailDestinatario("");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.agendarComunicacao(inDTO));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Deve retornar lista de comunicações ao buscar por e-mail existente")
    void deveBuscarStatusPorEmailComSucesso() {
        when(repository.findByEmailDestinatario("teste@email.com")).thenReturn(List.of(entity));
        when(converter.paraDTO(entity)).thenReturn(outDTO);

        List<ComunicacaoOutDTO> lista = service.buscarStatusComunicacao("teste@email.com");

        assertFalse(lista.isEmpty());
        assertEquals(1, lista.size());
        assertEquals("teste@email.com", lista.get(0).getEmailDestinatario());
    }

    @Test
    @DisplayName("Deve lançar 404 Not Found ao buscar por e-mail sem registros")
    void deveLancar404QuandoEmailNaoEncontrado() {
        when(repository.findByEmailDestinatario("inexistente@email.com")).thenReturn(Collections.emptyList());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.buscarStatusComunicacao("inexistente@email.com"));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    @DisplayName("Deve alterar status para CANCELADO ao cancelar comunicação existente")
    void deveCancelarComunicacaoComSucesso() {
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        when(repository.save(entity)).thenReturn(entity);
        outDTO.setStatusEnvio(StatusEnvioEnum.CANCELADO);
        when(converter.paraDTO(entity)).thenReturn(outDTO);

        ComunicacaoOutDTO resultado = service.alterarStatusComunicacao(1L);

        assertEquals(StatusEnvioEnum.CANCELADO, resultado.getStatusEnvio());
        assertEquals(StatusEnvioEnum.CANCELADO, entity.getStatusEnvio());
    }

    @Test
    @DisplayName("Deve lançar 404 Not Found ao tentar cancelar ID inexistente")
    void deveLancar404AoCancelarIdInexistente() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.alterarStatusComunicacao(99L));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }
}
