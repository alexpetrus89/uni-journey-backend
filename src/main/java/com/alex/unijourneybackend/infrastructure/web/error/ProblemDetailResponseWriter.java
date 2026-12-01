package com.alex.unijourneybackend.infrastructure.web.error;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Scrive un ProblemDetail direttamente sulla response, per i punti fuori da Spring MVC
 * (entry point e access denied handler di Spring Security). Usa l'ObjectMapper di Spring Boot,
 * che registra {@code ProblemDetailJacksonMixin}: le proprieta' aggiuntive escono "piatte"
 * come nelle risposte dei controller.
 */
@Component
public class ProblemDetailResponseWriter {

    private final ObjectMapper mapper;

    public ProblemDetailResponseWriter(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public void write(HttpServletResponse response, ProblemDetail problem) throws IOException {
        if (response.isCommitted())
            return;
        response.setStatus(problem.getStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        mapper.writeValue(response.getOutputStream(), problem);
    }
}
