package com.luizalebs.comunicacao_api.infraestructure.client.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FeingConfig {

    @Bean
    public FeingError feingError() {
        return new FeingError();
    }

}
