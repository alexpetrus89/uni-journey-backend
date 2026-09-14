package com.alex.unijourneybackend.infrastructure.web.mvc;


import java.io.Serializable;

import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;




@Configuration
public class UniJourneyMvcConfig implements WebMvcConfigurer, Serializable {

    private final String allowedOrigins;

    public UniJourneyMvcConfig(
        @Value("${app.frontend.allowed-origins}") String allowedOrigins
    ) {
        this.allowedOrigins = allowedOrigins;
    }

    /**
     * Configure CORS
     * @return
     */
    @Override
    @SuppressWarnings("unused")
    public void addCorsMappings(@NonNull CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOrigins(StringUtils.commaDelimitedListToStringArray(allowedOrigins))
            .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
            .allowedHeaders("*")
            .allowCredentials(true);
    }


}
