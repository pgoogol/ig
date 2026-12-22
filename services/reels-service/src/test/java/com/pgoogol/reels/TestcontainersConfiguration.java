package com.pgoogol.reels;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Prawdziwy Postgres do testów (nigdy H2), w tej samej wersji co w
 * {@code deploy/compose}. Jeden kontener na cache'owany kontekst Springa.
 *
 * <p>Gdy środowisko ma już Postgresa albo nie może pobrać obrazu, ustaw
 * {@code TEST_POSTGRES_CONTAINER=false} i podaj
 * {@code SPRING_DATASOURCE_URL/USERNAME/PASSWORD} do pustej bazy.</p>
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    @ConditionalOnProperty(name = "test.postgres.container", havingValue = "true",
        matchIfMissing = true)
    PostgreSQLContainer postgresContainer() {

        return new PostgreSQLContainer("postgres:19-alpine");
    }
}
