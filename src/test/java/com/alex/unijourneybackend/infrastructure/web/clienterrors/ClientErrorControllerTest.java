package com.alex.unijourneybackend.infrastructure.web.clienterrors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class ClientErrorControllerTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new ClientErrorController(registry)).setValidator(validator).build();
    }

    @Test
    void aReportIsAcceptedAndCounted() throws Exception {
        mvc.perform(post("/api/v1/client-errors").contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"http\",\"message\":\"Http failure\",\"url\":\"/user_admin/audit\",\"status\":503}"))
            .andExpect(status().isAccepted());

        assertThat(registry.counter("unijourney.client.errors", "kind", "http").count()).isEqualTo(1);
    }

    @Test
    void anUnknownKindOrAMissingMessageIsRefused() throws Exception {
        mvc.perform(post("/api/v1/client-errors").contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"spam\",\"message\":\"x\"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/client-errors").contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"error\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void controlCharactersCannotSplitTheLogLine() {
        assertThat(ClientErrorController.oneLine("boom\r\n2026-12-07 INFO forged")).doesNotContain("\n").doesNotContain("\r");
    }
}
