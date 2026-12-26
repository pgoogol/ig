package com.pgoogol.reels.config;

import com.pgoogol.reels.domain.download.DownloadFailurePolicy;
import com.pgoogol.reels.domain.ingest.ShortcodeParser;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Moduł domeny nie ma Springa na classpathie, więc jego klasy nie mogą nosić
 * {@code @Component}. Beanem staje się każda klasa wpisana do {@code @Import}.
 */
@Configuration
@Import({ShortcodeParser.class, DownloadFailurePolicy.class})
public class DomainConfig {

    @Bean
    public Clock clock() {

        return Clock.systemUTC();
    }
}
