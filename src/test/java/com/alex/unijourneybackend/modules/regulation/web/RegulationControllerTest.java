package com.alex.unijourneybackend.modules.regulation.web;

import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.regulation.RegulationFixtures;
import com.alex.unijourneybackend.modules.regulation.application.command.delete.DeleteRegulationCommand;
import com.alex.unijourneybackend.modules.regulation.application.command.save.AddRegulationCommand;
import com.alex.unijourneybackend.modules.regulation.application.command.save.ChangeRegulationCommand;
import com.alex.unijourneybackend.modules.regulation.application.query.list.GetRegulationsQuery;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView.State;
import com.alex.unijourneybackend.modules.regulation.web.controller.RegulationController;

class RegulationControllerTest {

    private static final String PATH = "/api/v1/regulations";
    private static final String ANOTHER = """
        {"firstYear": 2028, "firstSemesterEnd": "12-18", "secondSemesterEnd": "05-28", "secondYearEntryCfu": 30, "thirdYearEntryCfu": 75,
         "yearCfuTolerance": 12, "bachelorFreeChoiceCfu": 18, "masterFreeChoiceCfu": 12, "bachelorMaxExams": 18, "masterMaxExams": 11, "singleCycleFreeChoiceCfu": 10, "singleCycleMaxExams": 28,
         "internshipRequired": false, "moduleValidityYears": 2, "version": 4}""";

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new RegulationController(commandBus, queryBus)).build();

    private final List<RegulationView> both = List.of(
        new RegulationView(RegulationFixtures.another(2028), 4, State.TO_COME), new RegulationView(RegulationFixtures.initial(), 0, State.IN_FORCE));

    @Test
    void onlyOneStillToBeginCanBeChanged() throws Exception {
        when(queryBus.dispatch(any(GetRegulationsQuery.class))).thenReturn(both);

        mvc.perform(get(PATH)).andExpect(status().isOk())
            .andExpect(jsonPath("$.links[*].rel").value(contains("self", "add-regulation")))
            .andExpect(jsonPath("$.content[0].academicYear").value("2028/2029"))
            .andExpect(jsonPath("$.content[0].firstSemesterEnd").value("12-18"))
            .andExpect(jsonPath("$.content[0].links[*].rel").value(contains("edit", "delete")))
            .andExpect(jsonPath("$.content[1].state").value("IN_FORCE"))
            .andExpect(jsonPath("$.content[1].links").isEmpty());
    }

    @Test
    void theYearOfAChangeIsInTheAddress() throws Exception {
        when(commandBus.dispatch(any())).thenReturn(both);

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(ANOTHER)).andExpect(status().isCreated());
        mvc.perform(put(PATH + "/2029").contentType(MediaType.APPLICATION_JSON).content(ANOTHER)).andExpect(status().isOk());
        mvc.perform(delete(PATH + "/2029")).andExpect(status().isOk());

        verify(commandBus).dispatch(new AddRegulationCommand(RegulationFixtures.another(2028)));
        verify(commandBus).dispatch(new ChangeRegulationCommand(RegulationFixtures.another(2029), 4));
        verify(commandBus).dispatch(new DeleteRegulationCommand(new AcademicYear(2029)));
    }

    @Test
    void anIncompleteOneIsRefused() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"firstYear\": 2028}")).andExpect(status().isBadRequest());
        verifyNoInteractions(commandBus);
    }
}
