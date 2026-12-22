package com.pgoogol.reels.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Harmonogramy workerów. Testy wyłączają je i wołają workery same, żeby praca w
 * tle nie zmieniała im danych.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "reels.scheduling.enabled", havingValue = "true",
    matchIfMissing = true)
public class SchedulingConfig {

}
