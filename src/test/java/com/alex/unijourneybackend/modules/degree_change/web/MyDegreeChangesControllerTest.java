package com.alex.unijourneybackend.modules.degree_change.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.degree_change.application.command.attach.AttachDegreeChangeFileCommand;
import com.alex.unijourneybackend.modules.degree_change.application.query.getattachment.GetDegreeChangeFileQuery;
import com.alex.unijourneybackend.modules.degree_change.application.query.getmyrequests.GetMyDegreeChangesQuery;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.AttachmentFile;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.MyDegreeChanges;
import com.alex.unijourneybackend.modules.degree_change.domain.enums.DegreeChangeStatus;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Action;
import com.alex.unijourneybackend.modules.degree_change.web.controller.MyDegreeChangesController;
import com.alex.unijourneybackend.modules.degree_change.web.model.DegreeChangeModelAssembler;

class MyDegreeChangesControllerTest {

    private static final String ADDRESS = "/api/v1/student/degree-changes";
    private static final UUID ID = UUID.randomUUID();
    private static final UUID FILE = UUID.randomUUID();
    private static final Principal LUCA = () -> "luca@unijourney.test";

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
            new MyDegreeChangesController(commandBus, queryBus, new DegreeChangeModelAssembler())).build();
    }

    @Test
    void theLinksSayWhatCanBeDoneNow() throws Exception {
        answer(false, DegreeChangeStatus.DRAFT, Set.of(Action.EDIT, Action.DELETE, Action.SUBMIT, Action.ATTACH));
        mvc.perform(get(ADDRESS).principal(LUCA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.links[*].rel").value(contains("self")))
            .andExpect(jsonPath("$.content[0].destination").value("INGEGNERIA GESTIONALE"))
            .andExpect(jsonPath("$.content[0].actions").doesNotExist())
            .andExpect(jsonPath("$.content[0].links[*].rel").value(containsInAnyOrder("edit", "delete", "submit", "attach")))
            .andExpect(jsonPath("$.content[0].attachments[0].fileName").value("transcript.pdf"))
            .andExpect(jsonPath("$.content[0].attachments[0].links[*].rel").value(contains("self", "delete")))
            .andExpect(jsonPath("$.content[0].attachments[0].links[0].href").value(endsWith(ADDRESS + "/" + ID + "/attachments/" + FILE)));

        answer(true, DegreeChangeStatus.WITHDRAWN, Set.of());
        mvc.perform(get(ADDRESS).principal(LUCA))
            .andExpect(jsonPath("$.links[*].rel").value(contains("self", "request-change")))
            .andExpect(jsonPath("$.content[0].links").isEmpty())
            .andExpect(jsonPath("$.content[0].attachments[0].links[*].rel").value(contains("self")));
    }

    @Test
    void aFileReachesItsCommand() throws Exception {
        when(commandBus.dispatch(any())).thenReturn(view(DegreeChangeStatus.DRAFT, Set.of()));
        mvc.perform(multipart(ADDRESS + "/" + ID + "/attachments")
                .file(new MockMultipartFile("file", "transcript.pdf", "text/html", new byte[] { 1, 2 })).principal(LUCA))
            .andExpect(status().isCreated());

        ArgumentCaptor<AttachDegreeChangeFileCommand> sent = ArgumentCaptor.captor();
        verify(commandBus).dispatch(sent.capture());
        assertThat(sent.getValue().username()).isEqualTo("luca@unijourney.test");
        assertThat(sent.getValue().fileName()).isEqualTo("transcript.pdf");
        assertThat(sent.getValue().content()).containsExactly(1, 2);
    }

    @Test
    void aFileIsSavedAndNeverOpenedOrKept() throws Exception {
        when(queryBus.dispatch(new GetDegreeChangeFileQuery("luca@unijourney.test", ID, FILE)))
            .thenReturn(new AttachmentFile("piano \"città\".pdf", "application/pdf", new byte[] { 1, 2, 3 }));
        mvc.perform(get(ADDRESS + "/" + ID + "/attachments/" + FILE).principal(LUCA))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_PDF))
            .andExpect(content().bytes(new byte[] { 1, 2, 3 }))
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(result -> assertThat(result.getResponse().getHeader("Content-Disposition"))
                .startsWith("attachment;").contains("filename*=UTF-8''piano%20%22citt%C3%A0%22.pdf"));
    }

    @Test
    void aFormWithoutADestinationOrTooLongIsABadRequest() throws Exception {
        for (String body : List.of("{\"motivation\":\"x\"}", "{\"destinationId\":\"x\"}",
            "{\"destinationId\":\"" + UUID.randomUUID() + "\",\"notes\":\"" + "x".repeat(2001) + "\"}"))
            mvc.perform(post(ADDRESS).principal(LUCA).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        verifyNoInteractions(commandBus);
    }

    private void answer(boolean mayAsk, DegreeChangeStatus status, Set<Action> actions) {
        when(queryBus.dispatch(any(GetMyDegreeChangesQuery.class))).thenReturn(new MyDegreeChanges(List.of(view(status, actions)), mayAsk));
    }

    private static DegreeChangeView view(DegreeChangeStatus status, Set<Action> actions) {
        Instant now = Instant.parse("2026-12-30T10:00:00Z");
        return new DegreeChangeView(ID, status, "100003", "INGEGNERIA INFORMATICA", UUID.randomUUID(), "INGEGNERIA GESTIONALE", null,
            "Because", null, now, null, null, List.of(new DegreeChangeView.File(FILE, "transcript.pdf", "application/pdf", 3, now)), null, actions);
    }
}
