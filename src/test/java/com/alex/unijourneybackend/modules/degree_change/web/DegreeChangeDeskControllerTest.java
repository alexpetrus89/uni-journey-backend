package com.alex.unijourneybackend.modules.degree_change.web;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_change.application.command.accept.AcceptDegreeChangeCommand;
import com.alex.unijourneybackend.modules.degree_change.application.query.getdesk.GetRequestsToEvaluateQuery;
import com.alex.unijourneybackend.modules.degree_change.application.query.getfiletoevaluate.GetFileToEvaluateQuery;
import com.alex.unijourneybackend.modules.degree_change.application.query.getsheet.GetEvaluationSheetQuery;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.AttachmentFile;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.EvaluationSheet;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.RequestToEvaluate;
import com.alex.unijourneybackend.modules.degree_change.domain.enums.DegreeChangeStatus;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Action;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.degree_change.web.controller.DegreeChangeDeskController;
import com.alex.unijourneybackend.modules.degree_change.web.model.DegreeChangeDeskAssembler;

class DegreeChangeDeskControllerTest {

    private static final String ADDRESS = "/api/v1/teaching/degree-changes";
    private static final UUID ID = UUID.randomUUID();
    private static final UUID FILE = UUID.randomUUID();
    private static final UUID COURSE = UUID.randomUUID();
    private static final UUID EXAM = UUID.randomUUID();
    private static final Principal PROFESSOR = () -> "professor@unijourney.test";

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new DegreeChangeDeskController(commandBus, queryBus, new DegreeChangeDeskAssembler())).build();
    }

    @Test
    void aRowLeadsToItsRequestAndOffersNothingOfTheStudents() throws Exception {
        when(queryBus.dispatch(new GetRequestsToEvaluateQuery("professor@unijourney.test"))).thenReturn(List.of(row()));
        mvc.perform(get(ADDRESS).principal(PROFESSOR))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].lastName").value("Moretti"))
            .andExpect(jsonPath("$.content[0].links[*].rel").value(contains("self")))
            .andExpect(jsonPath("$.content[0].links[0].href").value(endsWith(ADDRESS + "/" + ID)))
            .andExpect(jsonPath("$.content[0].attachments[0].links[0].href").value(endsWith(ADDRESS + "/" + ID + "/attachments/" + FILE)));
    }

    @Test
    void theLinksSayWhichAnswersArePossible() throws Exception {
        for (Map.Entry<Boolean, String[]> expected : Map.of(true, new String[] {"approve", "reject"}, false, new String[] {"reject"}).entrySet()) {
            when(queryBus.dispatch(new GetEvaluationSheetQuery("professor@unijourney.test", ID))).thenReturn(sheet(expected.getKey()));
            mvc.perform(get(ADDRESS + "/" + ID).principal(PROFESSOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.request.firstName").value("Luca"))
                .andExpect(jsonPath("$.plan[0].proposed[0]").value(EXAM.toString()))
                .andExpect(jsonPath("$.entryThresholds.2").value(18))
                .andExpect(jsonPath("$.links[*].rel").value(contains(expected.getValue())));
        }
    }

    @Test
    void anAcceptanceReachesItsCommand() throws Exception {
        when(commandBus.dispatch(any())).thenReturn(sheet(false));
        mvc.perform(post(ADDRESS + "/" + ID + "/acceptance").principal(PROFESSOR).contentType(MediaType.APPLICATION_JSON).content(
                "{\"entryYear\":2,\"note\":\"Welcome\",\"recognitions\":[{\"courseId\":\"%s\",\"examIds\":[\"%s\"]}]}".formatted(COURSE, EXAM)))
            .andExpect(status().isOk());

        ArgumentCaptor<AcceptDegreeChangeCommand> sent = ArgumentCaptor.captor();
        verify(commandBus).dispatch(sent.capture());
        assertThat(sent.getValue()).isEqualTo(new AcceptDegreeChangeCommand("professor@unijourney.test", ID, 2, "Welcome",
            List.of(new Recognition(new CourseId(COURSE), Set.of(EXAM)))));
    }

    @Test
    void anIncompleteAnswerIsABadRequest() throws Exception {
        for (String body : List.of("{\"recognitions\":[]}", "{\"entryYear\":1}",
            "{\"entryYear\":1,\"recognitions\":[{\"courseId\":\"" + COURSE + "\",\"examIds\":[]}]}"))
            mvc.perform(post(ADDRESS + "/" + ID + "/acceptance").principal(PROFESSOR).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(post(ADDRESS + "/" + ID + "/rejection").principal(PROFESSOR).contentType(MediaType.APPLICATION_JSON).content("{\"reasons\":\" \"}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(commandBus);
    }

    @Test
    void aFileIsSavedAndNeverOpenedOrKept() throws Exception {
        when(queryBus.dispatch(new GetFileToEvaluateQuery("professor@unijourney.test", ID, FILE)))
            .thenReturn(new AttachmentFile("transcript.pdf", "application/pdf", new byte[] { 1 }));
        mvc.perform(get(ADDRESS + "/" + ID + "/attachments/" + FILE).principal(PROFESSOR))
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(result -> assertThat(result.getResponse().getHeader("Content-Disposition")).startsWith("attachment;"));
    }

    private static EvaluationSheet sheet(boolean mayAccept) {
        return new EvaluationSheet(row(), List.of(new EvaluationSheet.Exam(EXAM, "fisica", "FISICA", 6, 28, false, LocalDate.of(2026, 6, 1))),
            List.of(new EvaluationSheet.Course(COURSE, "fisica", "FISICA", 6, 1, Set.of(EXAM))), 3, Map.of(2, 18, 3, 42), mayAccept, true);
    }

    private static RequestToEvaluate row() {
        Instant now = Instant.parse("2026-12-30T10:00:00Z");
        return new RequestToEvaluate(new DegreeChangeView(ID, DegreeChangeStatus.SUBMITTED, "100003", "INGEGNERIA INFORMATICA", UUID.randomUUID(),
            "INGEGNERIA GESTIONALE", null, "Because", null, now, now, null,
            List.of(new DegreeChangeView.File(FILE, "transcript.pdf", "application/pdf", 3, now)), null, Set.of(Action.WITHDRAW)), "Luca", "Moretti");
    }
}
