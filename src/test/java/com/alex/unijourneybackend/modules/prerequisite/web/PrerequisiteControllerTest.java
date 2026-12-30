package com.alex.unijourneybackend.modules.prerequisite.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.prerequisite.application.command.add.AddPrerequisiteCommand;
import com.alex.unijourneybackend.modules.prerequisite.application.command.remove.RemovePrerequisiteCommand;
import com.alex.unijourneybackend.modules.prerequisite.application.query.getprerequisites.GetPrerequisitesQuery;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView.Item;
import com.alex.unijourneybackend.modules.prerequisite.web.controller.PrerequisiteController;
import com.alex.unijourneybackend.modules.prerequisite.web.model.CoursePrerequisitesModelAssembler;

class PrerequisiteControllerTest {

    private static final CourseId COURSE = CourseId.newId();
    private static final CourseId BEFORE = CourseId.newId();
    private static final CourseId CANDIDATE = CourseId.newId();

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
            new PrerequisiteController(commandBus, queryBus, new CoursePrerequisitesModelAssembler())).build();
        List<CoursePrerequisitesView> courses = List.of(new CoursePrerequisitesView(COURSE.toString(), "IMPIANTI", 12, 3, 2,
            List.of(new Item(BEFORE.toString(), "ANALISI", 1, 1)), List.of(new Item(CANDIDATE.toString(), "CHIMICA", 1, 2))));
        when(queryBus.dispatch(any(GetPrerequisitesQuery.class))).thenReturn(courses);
        when(commandBus.dispatch(any())).thenReturn(courses);
    }

    @Test
    void aPrerequisiteCanBeRemovedAndACandidateAdded() throws Exception {
        String address = "/api/v1/prerequisites/" + COURSE + "/";

        mvc.perform(get("/api/v1/prerequisites").param("degreeCourse", "INGEGNERIA GESTIONALE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].prerequisites[0].links[*].rel").value(contains("remove-prerequisite")))
            .andExpect(jsonPath("$.content[0].prerequisites[0].links[0].href").value(endsWith(address + BEFORE)))
            .andExpect(jsonPath("$.content[0].candidates[0].links[*].rel").value(contains("add-prerequisite")))
            .andExpect(jsonPath("$.content[0].candidates[0].links[0].href").value(endsWith(address + CANDIDATE)));

        verify(queryBus).dispatch(new GetPrerequisitesQuery("INGEGNERIA GESTIONALE"));
    }

    @Test
    void putAndDeleteReachTheirCommands() throws Exception {
        mvc.perform(put("/api/v1/prerequisites/{c}/{p}", COURSE, CANDIDATE)).andExpect(status().isOk());
        mvc.perform(delete("/api/v1/prerequisites/{c}/{p}", COURSE, BEFORE)).andExpect(status().isOk());

        verify(commandBus).dispatch(new AddPrerequisiteCommand(COURSE, CANDIDATE));
        verify(commandBus).dispatch(new RemovePrerequisiteCommand(COURSE, BEFORE));
    }
}
