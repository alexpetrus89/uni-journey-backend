package com.alex.unijourneybackend.modules.account;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.infrastructure.web.error.ErrorLogger;
import com.alex.unijourneybackend.infrastructure.web.error.GlobalExceptionHandler;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailFactory;
import com.alex.unijourneybackend.modules.account.application.command.addprofile.AddAccountProfileCommand;
import com.alex.unijourneybackend.modules.account.application.query.getaccount.GetAccountQuery;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.account.web.controller.AccountController;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** JSON shape, links and bodies of /api/v1/accounts (HAL rendering itself is Spring HATEOAS'). */
class AccountControllerTest {

    private static final UserId ID = UserId.newId();
    private static final Principal ADMIN = () -> "admin@example.com";

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private MockMvc mvc;

    private static AccountView view() {
        return new AccountView(ID.toString(), "x@example.com", "Mario", "Rossi", "RSSMRA80E15H501Z",
            List.of("ROLE_PROFESSOR", "ROLE_STUDENT"),
            new AccountView.StudentProfile("100001", "INGEGNERIA INFORMATICA"),
            new AccountView.ProfessorProfile("PROF0001"),
            EnumSet.of(RoleType.ADMIN),
            EnumSet.of(RoleType.STUDENT, RoleType.PROFESSOR));
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new AccountController(commandBus, queryBus))
            .setControllerAdvice(new GlobalExceptionHandler(new ProblemDetailFactory(Clock.systemUTC()), new ErrorLogger()))
            .build();
        when(queryBus.dispatch(any(GetAccountQuery.class))).thenReturn(view());
        when(commandBus.dispatch(any())).thenReturn(view());
    }

    @Test
    void theAccountCarriesRolesProfilesAndProfileLinks() throws Exception {
        mvc.perform(get("/api/v1/accounts/{id}", ID).principal(ADMIN))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(ID.toString()))
            .andExpect(jsonPath("$.taxCode").value("RSSMRA80E15H501Z"))
            .andExpect(jsonPath("$.roles[0]").value("ROLE_PROFESSOR"))
            .andExpect(jsonPath("$.student.register").value("100001"))
            .andExpect(jsonPath("$.student.degreeCourse").value("INGEGNERIA INFORMATICA"))
            .andExpect(jsonPath("$.professor.professorCode").value("PROF0001"))
            .andExpect(jsonPath("$.links[*].rel").value(hasItem("self")))
            .andExpect(jsonPath("$.links[*].rel").value(hasItem("add-profile-admin")))
            .andExpect(jsonPath("$.links[*].rel").value(hasItem("remove-profile-student")))
            .andExpect(jsonPath("$.links[*].rel").value(hasItem("remove-profile-professor")))
            .andExpect(jsonPath("$.links[*].rel").value(not(hasItem("add-profile-student"))));
    }

    @Test
    void professorAndAdminProfilesAcceptAnEmptyBodyOrNone() throws Exception {
        mvc.perform(post("/api/v1/accounts/{id}/profiles/PROFESSOR", ID).principal(ADMIN)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", endsWith("/api/v1/accounts/" + ID)));

        mvc.perform(post("/api/v1/accounts/{id}/profiles/ADMIN", ID).principal(ADMIN))
            .andExpect(status().isCreated());

        verify(commandBus).dispatch(new AddAccountProfileCommand("admin@example.com", ID, RoleType.PROFESSOR, null, null));
        verify(commandBus).dispatch(new AddAccountProfileCommand("admin@example.com", ID, RoleType.ADMIN, null, null));
    }

    @Test
    void aStudentProfileTakesDegreeCourseAndOrdering() throws Exception {
        mvc.perform(post("/api/v1/accounts/{id}/profiles/STUDENT", ID).principal(ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"degreeCourseName\":\"INGEGNERIA INFORMATICA\",\"ordering\":\"ORD270\"}"))
            .andExpect(status().isCreated());

        verify(commandBus).dispatch(new AddAccountProfileCommand(
            "admin@example.com", ID, RoleType.STUDENT, "INGEGNERIA INFORMATICA", "ORD270"));
    }

    @Test
    void anUnknownProfileIsNotFound() throws Exception {
        mvc.perform(delete("/api/v1/accounts/{id}/profiles/GUEST", ID).principal(ADMIN))
            .andExpect(status().isNotFound());
    }
}
