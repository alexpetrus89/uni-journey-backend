package com.alex.unijourneybackend.modules.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.infrastructure.web.error.ErrorLogger;
import com.alex.unijourneybackend.infrastructure.web.error.GlobalExceptionHandler;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailFactory;
import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterInvitedProfessorCommand;
import com.alex.unijourneybackend.modules.professor.web.mapper.ProfessorRegistrationMapperImpl;
import com.alex.unijourneybackend.modules.registration.application.command.activate.ActivateRegistrationCommand;
import com.alex.unijourneybackend.modules.registration.application.command.request.RequestRegistrationCommand;
import com.alex.unijourneybackend.modules.registration.application.query.getpending.GetPendingRegistrationQuery;
import com.alex.unijourneybackend.modules.registration.domain.model.RegistrationData;
import com.alex.unijourneybackend.modules.registration.web.controller.RegistrationController;
import com.alex.unijourneybackend.modules.student.application.command.register.RegisterStudentCommand;
import com.alex.unijourneybackend.modules.student.web.mapper.StudentRegistrationMapperImpl;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/** Public registration: always the same answer, the account is created from the e-mail link. */
class RegistrationControllerTest {

    private static final String BODY = """
        {"username":"Mario.Rossi@example.com","firstName":"Mario","lastName":"Rossi","dob":"1980-05-15",
         "taxCode":"rssmra80e15h501z","street":"Via Roma 1","city":"Milano","country":"IT","zip":"20121",
         "phone":"+39021234567","role":"STUDENT","degreeCourse":"INGEGNERIA INFORMATICA","curriculum":" Automazione ","ordering":"ORD270"}
        """;

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        RegistrationController controller = new RegistrationController(
            commandBus, queryBus, new StudentRegistrationMapperImpl(), new ProfessorRegistrationMapperImpl());
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new GlobalExceptionHandler(new ProblemDetailFactory(Clock.systemUTC()), new ErrorLogger()))
            .build();
    }

    @Test
    void aRequestIsAcceptedWithTheSameAnswerAndNoPassword() throws Exception {
        mvc.perform(post("/api/v1/registration").contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.message").exists())
            .andExpect(jsonPath("$.username").doesNotExist());

        ArgumentCaptor<RequestRegistrationCommand> sent = ArgumentCaptor.forClass(RequestRegistrationCommand.class);
        verify(commandBus).dispatch(sent.capture());
        RegistrationData data = sent.getValue().data();
        assertThat(data.username()).isEqualTo("mario.rossi@example.com");
        assertThat(data.taxCode()).isEqualTo("RSSMRA80E15H501Z");
        assertThat(data.role()).isEqualTo(RoleType.STUDENT);
        assertThat(data.curriculum()).isEqualTo("Automazione");
        assertThat(data.invitationCode()).isNull();
    }

    @Test
    void aStudentWithoutDegreeCourseIsRefused() throws Exception {
        mvc.perform(post("/api/v1/registration").contentType(MediaType.APPLICATION_JSON)
                .content(BODY.replace("\"degreeCourse\":\"INGEGNERIA INFORMATICA\",", "")))
            .andExpect(status().isBadRequest());
        verify(commandBus, never()).dispatch(any());
    }

    @Test
    void anAdminCannotSelfRegister() throws Exception {
        mvc.perform(post("/api/v1/registration").contentType(MediaType.APPLICATION_JSON)
                .content(BODY.replace("\"STUDENT\"", "\"ADMIN\"")))
            .andExpect(status().isForbidden());
        verify(commandBus, never()).dispatch(any());
    }

    @Test
    void theLinkCreatesTheAccountWithThePendingDataAndTheChosenPassword() throws Exception {
        when(queryBus.dispatch(any(GetPendingRegistrationQuery.class))).thenReturn(data(RoleType.STUDENT, null));
        when(commandBus.dispatch(any())).thenReturn(new RegistrationResult("id", "mario.rossi@example.com", "STUDENT", "ok", "100001"));

        mvc.perform(post("/api/v1/registration/activation").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"t0k3n\",\"password\":\"Secret!Passw0rd\",\"confirm\":\"Secret!Passw0rd\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.referenceCode").value("100001"));

        ArgumentCaptor<ActivateRegistrationCommand> sent = ArgumentCaptor.forClass(ActivateRegistrationCommand.class);
        verify(commandBus).dispatch(sent.capture());
        assertThat(sent.getValue().token()).isEqualTo("t0k3n");
        Command<RegistrationResult> registration = sent.getValue().registration();
        assertThat(registration).isInstanceOf(RegisterStudentCommand.class);
        RegisterStudentCommand student = (RegisterStudentCommand) registration;
        assertThat(student.username()).isEqualTo("mario.rossi@example.com");
        assertThat(student.password()).isEqualTo("Secret!Passw0rd");
        assertThat(student.degreeCourse()).isEqualTo("INGEGNERIA INFORMATICA");
        assertThat(student.curriculum()).isEqualTo("Automazione");
    }

    @Test
    void aProfessorLinkGoesThroughTheInvitation() throws Exception {
        when(queryBus.dispatch(any(GetPendingRegistrationQuery.class))).thenReturn(data(RoleType.PROFESSOR, "ABC123"));
        when(commandBus.dispatch(any())).thenReturn(new RegistrationResult("id", "mario.rossi@example.com", "PROFESSOR", "ok", "P1"));

        mvc.perform(post("/api/v1/registration/activation").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"t0k3n\",\"password\":\"Secret!Passw0rd\",\"confirm\":\"Secret!Passw0rd\"}"))
            .andExpect(status().isCreated());

        ArgumentCaptor<ActivateRegistrationCommand> sent = ArgumentCaptor.forClass(ActivateRegistrationCommand.class);
        verify(commandBus).dispatch(sent.capture());
        assertThat(sent.getValue().registration()).isInstanceOfSatisfying(RegisterInvitedProfessorCommand.class,
            professor -> assertThat(professor.invitationCode()).isEqualTo("ABC123"));
    }

    private static RegistrationData data(RoleType role, String invitationCode) {
        return new RegistrationData("mario.rossi@example.com", "Mario", "Rossi", LocalDate.of(1980, 5, 15),
            "RSSMRA80E15H501Z", "Via Roma 1", "Milano", "IT", "20121", "+39021234567", role,
            role == RoleType.STUDENT ? "INGEGNERIA INFORMATICA" : null, role == RoleType.STUDENT ? "Automazione" : null, role == RoleType.STUDENT ? "ORD270" : null, invitationCode, null);
    }
}
