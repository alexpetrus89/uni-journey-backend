package com.alex.unijourneybackend.common.web.config;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UniJourneyHttpClientConfig {

    /**
     * Provides an HttpClient bean for making HTTP requests.
     * The connect timeout avoids blocking threads when a remote provider is unreachable.
     * @return HttpClient
     */
    @Bean
    @SuppressWarnings("unused")
    HttpClient httpClient() {
        return HttpClient
            .newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    }


}
