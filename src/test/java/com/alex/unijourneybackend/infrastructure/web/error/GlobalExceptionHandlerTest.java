package com.alex.unijourneybackend.infrastructure.web.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.apache.catalina.connector.ClientAbortException;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.DuplicateUsernameException;
import com.alex.unijourneybackend.infrastructure.web.filter.CorrelationIdFilter;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    record Payload(@NotBlank(message = "Name is mandatory") String name) {}

    @RestController
    static class FailingController {
        @GetMapping("/duplicate")  String duplicate()  { throw new DuplicateUsernameException("mario@example.com"); }
        @GetMapping("/boom")       String boom()       { throw new IllegalStateException("secret internal detail"); }
        @GetMapping("/iae")        String iae()        { throw new IllegalArgumentException("library internals"); }
        @GetMapping("/domain")     String domain()     { throw new DomainValidationException("User must be adult"); }
        @GetMapping("/db")         String db()         { throw new DataAccessServiceException("connection refused"); }
        @GetMapping("/no-tx")      String noTx()       { throw new CannotCreateTransactionException("Could not open JPA EntityManager for transaction"); }
        @GetMapping("/redis")      String redis()      { throw new DataAccessResourceFailureException("Unable to connect to Redis"); }
        @GetMapping("/gone")       String gone()       {
            // the operating system translates the message: only the type tells what happened
            throw new HttpMessageNotWritableException("Could not write JSON",
                new ClientAbortException(new IOException("Connessione interrotta dal software del computer host")));
        }
        @GetMapping("/unwritable") String unwritable() { throw new HttpMessageNotWritableException("No serializer found"); }
        @GetMapping("/bad-query")  String badQuery()   { throw new InvalidParameterException("Invalid chunk"); }
        @GetMapping("/rejected")   String rejected()   { throw new RequestRejectedException("The request was rejected"); }
        @PostMapping("/validate")  String validate(@Valid @RequestBody Payload payload) { return "ok"; }
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC);
        mvc = MockMvcBuilders.standaloneSetup(new FailingController())
            .setControllerAdvice(new GlobalExceptionHandler(new ProblemDetailFactory(clock), new ErrorLogger()))
            .addFilters(new CorrelationIdFilter())
            .build();
    }

    @Test
    void unreadableParametersAreTheCallersMistake() throws Exception {
        for (String path : new String[] { "/bad-query", "/rejected" })
            mvc.perform(get(path))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void applicationExceptionCarriesCodeAndFieldErrors() throws Exception {
        var response = mvc.perform(get("/duplicate"))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.type").value("urn:unijourney:problem:username-taken"))
            .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"))
            .andExpect(jsonPath("$.errors.username").exists())
            .andExpect(jsonPath("$.instance").value("/duplicate"))
            .andExpect(jsonPath("$.traceId").value(matchesPattern("[0-9a-f]{32}")))
            .andExpect(jsonPath("$.timestamp").value("2026-11-30T12:00:00Z"))
            .andReturn().getResponse();
        // the reference shown to the user is the id of the response header
        assertThat(response.getContentAsString())
            .contains("\"traceId\":\"" + response.getHeader(CorrelationIdFilter.HEADER) + "\"");
    }

    @Test
    void unexpectedExceptionIsGeneric500() throws Exception {
        mvc.perform(get("/boom"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
            .andExpect(jsonPath("$.detail").value("An unexpected error occurred"))
            .andExpect(jsonPath("$.traceId").exists());
    }

    @Test
    void plainIllegalArgumentDoesNotLeakMessage() throws Exception {
        mvc.perform(get("/iae"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
            .andExpect(jsonPath("$.detail").value("Invalid request"));
    }

    @Test
    void domainValidationExposesMessage() throws Exception {
        mvc.perform(get("/domain"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("DOMAIN_VALIDATION"))
            .andExpect(jsonPath("$.detail").value("User must be adult"));
    }

    @Test
    void databaseFailureIs503WithRetryAfterAndNoDetail() throws Exception {
        mvc.perform(get("/db"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(header().string("Retry-After", "5"))
            .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
            .andExpect(jsonPath("$.detail").value("Service temporarily unavailable"));
    }

    @Test
    void databaseUnreachableBeforeTheAdapterIsAlso503() throws Exception {
        for (String path : new String[] { "/no-tx", "/redis" })
            mvc.perform(get(path))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "5"))
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
                .andExpect(jsonPath("$.detail").value("Service temporarily unavailable"));
    }

    @Test
    void beanValidationReturnsFieldErrors() throws Exception {
        mvc.perform(post("/validate").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.detail").value("Name is mandatory"))
            .andExpect(jsonPath("$.errors.name").value("Name is mandatory"));
    }

    @Test
    void frameworkExceptionsKeepTheirStatus() throws Exception {
        mvc.perform(delete("/boom"))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));

        mvc.perform(post("/validate").contentType(MediaType.APPLICATION_JSON).content("{not json"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
            .andExpect(jsonPath("$.type", startsWith("urn:unijourney:problem:")));
    }

    @Test
    void clientGoneWhileWritingIsNotAServerError(CapturedOutput output) throws Exception {
        String body = mvc.perform(get("/gone")).andReturn().getResponse().getContentAsString();

        assertThat(body).isEmpty();
        assertThat(output).doesNotContain("INTERNAL_ERROR");
    }

    @Test
    void aBodyThatCannotBeWrittenStaysAServerError(CapturedOutput output) throws Exception {
        mvc.perform(get("/unwritable"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));

        assertThat(output).contains("GET /unwritable -> 500 INTERNAL_ERROR");
    }
}
