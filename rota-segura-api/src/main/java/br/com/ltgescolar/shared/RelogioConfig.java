package br.com.ltgescolar.shared;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Relógio do sistema, injetado para os testes poderem fixar a hora. */
@Configuration
public class RelogioConfig {

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
