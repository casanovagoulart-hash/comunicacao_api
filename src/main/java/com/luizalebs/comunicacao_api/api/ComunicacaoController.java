package com.luizalebs.comunicacao_api.api;

import com.luizalebs.comunicacao_api.api.dto.ComunicacaoInDTO;
import com.luizalebs.comunicacao_api.api.dto.ComunicacaoOutDTO;
import com.luizalebs.comunicacao_api.business.service.ComunicacaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/comunicacao")
@RequiredArgsConstructor
public class ComunicacaoController {

    private final ComunicacaoService service;

    @PostMapping("/agendar")
    public ResponseEntity<ComunicacaoOutDTO> agendar(@RequestBody ComunicacaoInDTO dto) {
        return ResponseEntity.ok(service.agendarComunicacao(dto));
    }

    @GetMapping
    public ResponseEntity<List<ComunicacaoOutDTO>> buscarStatus(@RequestParam String emailDestinatario) {
        return ResponseEntity.ok(service.buscarStatusComunicacao(emailDestinatario));
    }

    @PatchMapping("/cancelar/{id}")
    public ResponseEntity<ComunicacaoOutDTO> cancelarStatus(@PathVariable Long id) {
        return ResponseEntity.ok(service.alterarStatusComunicacao(id));
    }
}
