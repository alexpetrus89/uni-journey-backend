package com.alex.unijourneybackend.modules.student.web.controller;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.student.application.command.chooseelective.ChooseElectiveCommand;
import com.alex.unijourneybackend.modules.student.application.query.getelectives.GetElectivesQuery;
import com.alex.unijourneybackend.modules.student.application.query.getstudyplan.GetStudyPlanQuery;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanAction;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanCourseView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;
import com.alex.unijourneybackend.modules.student.web.model.StudyPlanModelAssembler;

/** Elective slots: the links say which can be filled and with what. */
class StudyPlanControllerTest {

    private static final UUID OPEN = UUID.randomUUID();
    private static final UUID PASSED = UUID.randomUUID();
    private static final Principal SOFIA = () -> "sofia";

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new StudyPlanController(commandBus, queryBus, new StudyPlanModelAssembler())).build();
    private final StudyPlanView plan = new StudyPlanView("ORD270", "Gestione delle operations", List.of(), List.of(
        new StudyPlanView.Slot(OPEN, 1, 2, 6, List.of("lean production"), null, true),
        new StudyPlanView.Slot(PASSED, 1, 2, 6, List.of(), "logistica", false)));

    @Test
    void onlyASlotThatCanStillChangeLeadsToItsCourses() throws Exception {
        when(queryBus.dispatch(new GetStudyPlanQuery("sofia"))).thenReturn(plan);

        mvc.perform(get("/api/v1/study-plan").principal(SOFIA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.curriculum").value("Gestione delle operations"))
            .andExpect(jsonPath("$.slots[0].links[0].rel").value("choose"))
            .andExpect(jsonPath("$.slots[0].links[0].href").value(endsWith("/api/v1/study-plan/slots/" + OPEN + "/courses{?degreeCourse}")))
            .andExpect(jsonPath("$.slots[1].course").value("logistica"))
            .andExpect(jsonPath("$.slots[1].links").isEmpty());
    }

    @Test
    void aCandidateLeadsToTheChoice() throws Exception {
        when(queryBus.dispatch(new GetElectivesQuery("sofia", OPEN, null))).thenReturn(List.of(new StudyPlanCourseView(
            "lean production", "GESTIONALE", 6, 1, false, "ING_GESTIONALE", Set.of(StudyPlanAction.CHOOSE), List.of())));
        when(commandBus.dispatch(any())).thenReturn(plan);

        mvc.perform(get("/api/v1/study-plan/slots/{id}/courses", OPEN).principal(SOFIA))
            .andExpect(jsonPath("$.content[0].links[0].rel").value("choose"))
            .andExpect(jsonPath("$.content[0].links[0].href").value(endsWith("/api/v1/study-plan/slots/" + OPEN)));
        mvc.perform(put("/api/v1/study-plan/slots/{id}", OPEN).principal(SOFIA)
                .contentType(MediaType.APPLICATION_JSON).content("{\"course\":\"lean production\"}"))
            .andExpect(status().isOk());

        verify(commandBus).dispatch(new ChooseElectiveCommand("sofia", OPEN, "lean production", null));
    }
}
