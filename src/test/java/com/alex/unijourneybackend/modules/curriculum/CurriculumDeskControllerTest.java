package com.alex.unijourneybackend.modules.curriculum;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.application.command.savedraft.SaveCurriculumDraftCommand;
import com.alex.unijourneybackend.modules.curriculum.application.query.getdesk.GetCurriculumDeskQuery;
import com.alex.unijourneybackend.modules.curriculum.application.query.getdraft.GetCurriculumDraftQuery;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView.Published;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;
import com.alex.unijourneybackend.modules.curriculum.web.controller.CurriculumDeskController;
import com.alex.unijourneybackend.modules.curriculum.web.model.CurriculumDeskModelAssembler;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;

class CurriculumDeskControllerTest {

    private static final Principal ADA = () -> "ada@unijourney.test";
    private static final UUID ID = UUID.randomUUID();
    private static final String DRAFT = "/api/v1/teaching/curricula/" + ID + "/draft";

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
        new CurriculumDeskController(commandBus, queryBus, new CurriculumDeskModelAssembler())).build();

    @Test
    void eachCurriculumOffersOnlyWhatIsPossible() throws Exception {
        when(queryBus.dispatch(new GetCurriculumDeskQuery(ADA.getName(), "INGEGNERIA"))).thenReturn(new CurriculumDeskView(
            "INGEGNERIA", DegreeType.BACHELOR, 3, List.of(),
            List.of(new Published(ID.toString(), "Uno", null, 180, true, true, false),
                new Published(ID.toString(), "Ultimo", null, 180, true, false, false),
                new Published(ID.toString(), "Ritirato", null, 180, false, false, false)),
            List.of()));

        mvc.perform(get("/api/v1/teaching/curricula").param("degreeCourse", "INGEGNERIA").principal(ADA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.links[*].rel").value(containsInAnyOrder("self", "create-draft")))
            .andExpect(jsonPath("$.curricula[0].links[*].rel").value(containsInAnyOrder("revise", "retire")))
            .andExpect(jsonPath("$.curricula[1].links[*].rel").value(containsInAnyOrder("revise")))
            .andExpect(jsonPath("$.curricula[2].links[*].rel").value(containsInAnyOrder("revise", "offer")));
    }

    @Test
    void onlyAReadyDraftCanBePublished() throws Exception {
        when(queryBus.dispatch(any(GetCurriculumDraftQuery.class))).thenReturn(draft(false), draft(true));

        mvc.perform(get(DRAFT).principal(ADA)).andExpect(jsonPath("$.links[*].rel").value(not(hasItem("publish"))));
        mvc.perform(get(DRAFT).principal(ADA)).andExpect(jsonPath("$.links[*].rel").value(hasItem("publish")));
    }

    @Test
    void theWholeDraftIsSaved() throws Exception {
        UUID course = UUID.randomUUID();
        UUID option = UUID.randomUUID();
        when(commandBus.dispatch(any())).thenReturn(draft(false));

        mvc.perform(put(DRAFT).principal(ADA).contentType(MediaType.APPLICATION_JSON).content("""
            {"version": 4, "name": "Reti", "courses": ["%s"], "slots": [{"yearOfStudy": 3, "semester": 2, "cfu": 6, "options": ["%s"]}]}
            """.formatted(course, option))).andExpect(status().isOk());

        verify(commandBus).dispatch(new SaveCurriculumDraftCommand(ADA.getName(), new CurriculumId(ID), 4, "Reti", null,
            List.of(new CourseId(course)), List.of(new ElectiveSlot(3, 2, 6, Set.of(new CourseId(option))))));
    }

    @Test
    void aDraftWithoutItsVersionOrWithAnImpossibleSlotIsABadRequest() throws Exception {
        for (String body : List.of(
            "{\"name\": \"Reti\", \"courses\": [], \"slots\": []}",
            "{\"version\": 1, \"name\": \"Reti\", \"courses\": [], \"slots\": [{\"yearOfStudy\": 1, \"semester\": 3, \"cfu\": 6, \"options\": []}]}",
            "{\"version\": 1, \"name\": \"Reti\", \"courses\": [null], \"slots\": []}"))
            mvc.perform(put(DRAFT).principal(ADA).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());

        verifyNoInteractions(commandBus);
    }

    private static CurriculumDraftView draft(boolean publishable) {
        return new CurriculumDraftView(ID.toString(), "INGEGNERIA", "Reti", null, false, 4, Instant.EPOCH, List.of(), List.of(), List.of(), publishable);
    }
}
