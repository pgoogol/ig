package com.pgoogol.reels.config;

import com.pgoogol.reels.domain.ingest.ShortcodeParser;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Klasy z czystej domeny nie mają adnotacji Springa, więc beany powstają tutaj. */
@Configuration
public class DomainConfig {

    @Bean
    public Clock clock() {

        return Clock.systemUTC();
    }

    @Bean
    public ShortcodeParser shortcodeParser() {

        return new ShortcodeParser();
    }
}
