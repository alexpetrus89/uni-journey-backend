package com.alex.unijourneybackend.modules.account;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.time.Clock;
import java.time.LocalDate;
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
import com.alex.unijourneybackend.modules.account.application.command.updatecontact.UpdateMyContactDetailsCommand;
import com.alex.unijourneybackend.modules.account.application.query.getmyaccount.GetMyAccountQuery;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.account.application.readmodel.MyAccountView;
import com.alex.unijourneybackend.modules.account.web.controller.MyAccountController;

/** /api/v1/me/account: what the holder sees and the only fields they can send. */
class MyAccountControllerTest {

    private static final Principal ME = () -> "mario.rossi@example.com";

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private MockMvc mvc;

    private static MyAccountView view() {
        return new MyAccountView("mario.rossi@example.com", "Mario", "Rossi", LocalDate.of(1980, 5, 15),
            "RSSMRA80E15H501Z", "+393331234567", "Via Roma 1", "20121", "Milano", "IT",
            List.of("ROLE_STUDENT"), new AccountView.StudentProfile("100001", "INGEGNERIA INFORMATICA"), null);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new MyAccountController(commandBus, queryBus))
            .setControllerAdvice(new GlobalExceptionHandler(new ProblemDetailFactory(Clock.systemUTC()), new ErrorLogger()))
            .build();
        when(queryBus.dispatch(any(GetMyAccountQuery.class))).thenReturn(view());
        when(commandBus.dispatch(any())).thenReturn(view());
    }

    @Test
    void theHolderSeesIdentityContactsAndProfileCodes() throws Exception {
        mvc.perform(get("/api/v1/me/account").principal(ME))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.taxCode").value("RSSMRA80E15H501Z"))
            .andExpect(jsonPath("$.dob").value("1980-05-15"))
            .andExpect(jsonPath("$.city").value("Milano"))
            .andExpect(jsonPath("$.student.register").value("100001"))
            .andExpect(jsonPath("$.professor").doesNotExist())
            .andExpect(jsonPath("$.links[*].rel").value(hasItem("update-contact")));

        verify(queryBus).dispatch(new GetMyAccountQuery("mario.rossi@example.com"));
    }

    @Test
    void onlyContactDetailsReachTheCommandWhateverTheBodyContains() throws Exception {
        mvc.perform(put("/api/v1/me/account/contact").principal(ME)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"street":"Via Po 2","zipCode":"10121","city":"Torino","country":"IT","phone":"+390111234567",
                     "firstName":"Hacker","taxCode":"XXXXXXXXXXXXXXXX","register":"999999"}"""))
            .andExpect(status().isOk());

        verify(commandBus).dispatch(new UpdateMyContactDetailsCommand(
            "mario.rossi@example.com", "Via Po 2", "10121", "Torino", "IT", "+390111234567"));
    }
}
