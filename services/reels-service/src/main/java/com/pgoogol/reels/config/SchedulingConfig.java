package com.pgoogol.reels.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * Harmonogramy workerów. Testy wyłączają je i wołają workery same, żeby praca w
 * tle nie zmieniała im danych.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "reels.scheduling.enabled", havingValue = "true",
    matchIfMissing = true)
public class SchedulingConfig {

    /**
     * Pobieranie trwa do kilku minut, więc ma własny wątek. Na wspólnym
     * zatrzymałoby pozostałe harmonogramy.
     */
    @Bean(defaultCandidate = false)
    public ThreadPoolTaskScheduler downloadScheduler() {

        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("download-");
        return scheduler;
    }
}
