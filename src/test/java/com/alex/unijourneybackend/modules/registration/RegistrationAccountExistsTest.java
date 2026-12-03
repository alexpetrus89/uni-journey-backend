package com.alex.unijourneybackend.modules.registration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.domain.exception.AccountExistsException;
import com.alex.unijourneybackend.infrastructure.web.error.ErrorLogger;
import com.alex.unijourneybackend.infrastructure.web.error.GlobalExceptionHandler;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailFactory;
import com.alex.unijourneybackend.modules.professor.web.mapper.ProfessorRegistrationMapper;
import com.alex.unijourneybackend.modules.registration.web.controller.RegistrationController;
import com.alex.unijourneybackend.modules.student.web.mapper.StudentRegistrationMapper;
import com.alex.unijourneybackend.modules.user.application.query.accountexists.AccountExistsQuery;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;

import jakarta.validation.Validator;

/** Public registration with the e-mail or tax code of an existing account: 409 ACCOUNT_EXISTS. */
class RegistrationAccountExistsTest {

    private static final String BODY = """
        {"username":"mario.rossi@example.com","password":"Secret!Passw0rd","confirm":"Secret!Passw0rd",
         "firstName":"Mario","lastName":"Rossi","dob":"1980-05-15","taxCode":"RSSMRA80E15H501Z",
         "street":"Via Roma 1","city":"Milano","country":"Italy","zip":"20121","phone":"+39 02 1234567",
         "role":"STUDENT","degreeCourse":"INGEGNERIA INFORMATICA","ordering":"ORD270"}
        """;

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private final Validator validator = mock(Validator.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        RegistrationController controller = new RegistrationController(
            commandBus, queryBus, validator, new StudentRegistrationMapper(), new ProfessorRegistrationMapper());
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new GlobalExceptionHandler(new ProblemDetailFactory(Clock.systemUTC()), new ErrorLogger()))
            .build();
    }

    @Test
    void anExistingAccountIsToldToSignInInsteadOfGettingUsernameTaken() throws Exception {
        when(queryBus.dispatch(any(AccountExistsQuery.class))).thenReturn(true);

        mvc.perform(post("/api/v1/registration").contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("ACCOUNT_EXISTS"))
            .andExpect(jsonPath("$.detail").value(AccountExistsException.MESSAGE));

        verifyNoInteractions(commandBus, validator);
        verify(queryBus).dispatch(new AccountExistsQuery("mario.rossi@example.com", "RSSMRA80E15H501Z"));
    }

    @Test
    void aNewPersonIsValidatedAndRegistered() throws Exception {
        when(queryBus.dispatch(any(AccountExistsQuery.class))).thenReturn(false);
        when(validator.validate(any())).thenReturn(Set.of());
        when(commandBus.dispatch(any())).thenReturn(new RegistrationResult("id", "mario.rossi@example.com", "STUDENT", "ok", "100001"));

        mvc.perform(post("/api/v1/registration").contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.role").value("STUDENT"));

        verify(validator).validate(any());
        verify(commandBus).dispatch(any());
    }

    @Test
    void anAdminCannotSelfRegisterEvenAsANewPerson() throws Exception {
        when(queryBus.dispatch(any(AccountExistsQuery.class))).thenReturn(false);
        when(validator.validate(any())).thenReturn(Set.of());

        mvc.perform(post("/api/v1/registration").contentType(MediaType.APPLICATION_JSON)
                .content(BODY.replace("\"STUDENT\"", "\"ADMIN\"")))
            .andExpect(status().isForbidden());
        verify(commandBus, never()).dispatch(any());
    }
}
