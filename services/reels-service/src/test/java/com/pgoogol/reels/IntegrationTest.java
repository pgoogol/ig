package com.pgoogol.reels;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.jdbc.Sql;

/**
 * Cała aplikacja na prawdziwej bazie. Wspólna adnotacja daje wszystkim testom ten
 * sam kontekst, więc aplikacja i kontener wstają raz. Tabele są puste przed
 * każdym testem.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql(statements = "truncate table reel, worker_pause")
public @interface IntegrationTest {

    String BEARER = "Bearer test-token-test-token-test-token";
}
