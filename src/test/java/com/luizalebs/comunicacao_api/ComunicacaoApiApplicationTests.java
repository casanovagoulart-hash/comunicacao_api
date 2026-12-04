package com.luizalebs.comunicacao_api;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Disabled("Desabilitado em testes unitários offline pois exige instância ativa do MySQL")
class ComunicacaoApiApplicationTests {

    @Test
    void contextLoads() {
    }
}
