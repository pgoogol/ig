package com.pgoogol.reels.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * Praca w tle, razem z odbieraniem wiadomości przez bota. Wyłączają ją testy, bo wołają
 * workery same, i CI, żeby nie łączyć się z Instagramem.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "reels.scheduling.enabled", havingValue = "true",
    matchIfMissing = true)
public class SchedulingConfig {

    /** Wątków jest więcej niż zadań, więc długie pobieranie nie zatrzymuje pozostałych. */
    @Bean
    public ThreadPoolTaskScheduler taskScheduler() {

        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(6);
        scheduler.setThreadNamePrefix("worker-");
        return scheduler;
    }
}
