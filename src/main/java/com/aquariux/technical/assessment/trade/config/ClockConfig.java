package com.aquariux.technical.assessment.trade.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /** Injected wherever "now" is needed so tests can fix the time. */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
