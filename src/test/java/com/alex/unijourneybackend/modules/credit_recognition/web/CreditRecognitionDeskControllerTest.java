package com.alex.unijourneybackend.modules.credit_recognition.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.credit_recognition.application.command.recognize.RecognizeCreditsCommand;
import com.alex.unijourneybackend.modules.credit_recognition.application.query.getdesk.GetCreditDeskQuery;
import com.alex.unijourneybackend.modules.credit_recognition.application.query.getmine.GetMyCreditRecognitionsQuery;
import com.alex.unijourneybackend.modules.credit_recognition.application.query.getsheet.GetCreditSheetQuery;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditRecognitionView;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditSheet;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditsToEvaluate;
import com.alex.unijourneybackend.modules.credit_recognition.domain.enums.CreditRecognitionStatus;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.credit_recognition.web.controller.CreditRecognitionDeskController;
import com.alex.unijourneybackend.modules.credit_recognition.web.controller.MyCreditRecognitionsController;
import com.alex.unijourneybackend.modules.credit_recognition.web.model.CreditDeskAssembler;

class CreditRecognitionDeskControllerTest {

    private static final String ADDRESS = "/api/v1/teaching/credit-recognitions";
    private static final UUID ID = UUID.randomUUID();
    private static final UUID COURSE = UUID.randomUUID();
    private static final UUID EXAM = UUID.randomUUID();
    private static final String USERNAME = "somebody@unijourney.test";
    private static final Principal SOMEBODY = () -> USERNAME;

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
        new CreditRecognitionDeskController(commandBus, queryBus, new CreditDeskAssembler()), new MyCreditRecognitionsController(queryBus)).build();

    @Test
    void aRowLeadsToItsFile() throws Exception {
        when(queryBus.dispatch(new GetCreditDeskQuery(USERNAME))).thenReturn(List.of(row()));
        mvc.perform(get(ADDRESS).principal(SOMEBODY))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].lastName").value("Leone"))
            .andExpect(jsonPath("$.content[0].status").value("OPEN"))
            .andExpect(jsonPath("$.content[0].links[0].href").value(endsWith(ADDRESS + "/" + ID)));
    }

    @Test
    void theLinksSayWhichAnswersArePossible() throws Exception {
        for (Map.Entry<Boolean, String[]> expected : Map.of(true, new String[] {"approve", "reject"}, false, new String[] {"reject"}).entrySet()) {
            when(queryBus.dispatch(new GetCreditSheetQuery(USERNAME, ID))).thenReturn(sheet(expected.getKey()));
            mvc.perform(get(ADDRESS + "/" + ID).principal(SOMEBODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.file.firstName").value("Marta"))
                .andExpect(jsonPath("$.plan[0].proposed[0]").value(EXAM.toString()))
                .andExpect(jsonPath("$.links[*].rel").value(contains(expected.getValue())));
        }
    }

    @Test
    void anAnswerReachesItsCommand() throws Exception {
        when(commandBus.dispatch(any())).thenReturn(sheet(false));
        mvc.perform(post(ADDRESS + "/" + ID + "/recognition").principal(SOMEBODY).contentType(MediaType.APPLICATION_JSON).content(
                "{\"note\":\"Welcome\",\"recognitions\":[{\"courseId\":\"%s\",\"examIds\":[\"%s\"]}]}".formatted(COURSE, EXAM)))
            .andExpect(status().isOk());

        ArgumentCaptor<RecognizeCreditsCommand> sent = ArgumentCaptor.captor();
        verify(commandBus).dispatch(sent.capture());
        assertThat(sent.getValue()).isEqualTo(
            new RecognizeCreditsCommand(USERNAME, ID, "Welcome", List.of(new Recognition(new CourseId(COURSE), Set.of(EXAM)))));
    }

    @Test
    void anIncompleteAnswerIsABadRequest() throws Exception {
        for (String body : List.of("{}", "{\"recognitions\":[]}", "{\"recognitions\":[{\"courseId\":\"" + COURSE + "\",\"examIds\":[]}]}"))
            mvc.perform(post(ADDRESS + "/" + ID + "/recognition").principal(SOMEBODY).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(post(ADDRESS + "/" + ID + "/rejection").principal(SOMEBODY).contentType(MediaType.APPLICATION_JSON).content("{\"reasons\":\" \"}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(commandBus);
    }

    @Test
    void theStudentReadsTheirOwn() throws Exception {
        when(queryBus.dispatch(new GetMyCreditRecognitionsQuery(USERNAME))).thenReturn(List.of(row().file()));
        mvc.perform(get("/api/v1/student/credit-recognitions").principal(SOMEBODY))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].degreeCourse").value("INGEGNERIA ELETTRONICA MAGISTRALE"))
            .andExpect(jsonPath("$[0].hasEvaluator").value(true));
    }

    private static CreditSheet sheet(boolean mayRecognize) {
        return new CreditSheet(row(),
            List.of(new CreditSheet.Exam(EXAM, "fisica", "INGEGNERIA CIVILE MAGISTRALE", "FISICA", 6, 28, false, LocalDate.of(2026, 6, 1))),
            List.of(new CreditSheet.PlannedCourse(COURSE, "fisica", "FISICA", 6, 1, false, Set.of(EXAM))), mayRecognize, true);
    }

    private static CreditsToEvaluate row() {
        return new CreditsToEvaluate(new CreditRecognitionView(ID, CreditRecognitionStatus.OPEN, "100020", "INGEGNERIA ELETTRONICA MAGISTRALE",
            Instant.parse("2026-12-31T10:00:00Z"), true, null), "Marta", "Leone");
    }
}
