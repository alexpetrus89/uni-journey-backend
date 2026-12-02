package com.alex.unijourneybackend.infrastructure.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UniJourneyClockConfig {

    @Bean
    @SuppressWarnings("unused")
    Clock clock() { return Clock.systemDefaultZone(); }


}