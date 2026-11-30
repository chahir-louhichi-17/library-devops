package tn.esprit.devops.library.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class AppConfig {

    /** Horloge injectable : permet de figer la date dans les tests. */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
