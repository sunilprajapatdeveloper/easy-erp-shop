package nextpos.app.nextpos.config;

import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

@Configuration
public class FlywayPostgresConfig {
    @Bean
    FlywayConfigurationCustomizer postgresFlywayLockCustomizer() {
        return configuration -> configuration
                .mixed(true)
                .configuration(Map.of("flyway.postgresql.transactional.lock", "false"));
    }
}
