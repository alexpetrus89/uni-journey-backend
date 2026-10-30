package com.alex.unijourneybackend.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {
    @Bean
    @SuppressWarnings("unused")
    Clock clock() { return Clock.systemDefaultZone(); }


}