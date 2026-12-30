package com.alex.unijourneybackend.modules.professor_duty.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor_duty.application.command.entrust.EntrustDutyCommand;
import com.alex.unijourneybackend.modules.professor_duty.application.command.withdraw.WithdrawDutyCommand;
import com.alex.unijourneybackend.modules.professor_duty.application.query.getduties.GetDutiesQuery;
import com.alex.unijourneybackend.modules.professor_duty.application.query.getmyduties.GetMyDutiesQuery;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView.Holder;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.MyDutyView;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.professor_duty.web.controller.MyDutiesController;
import com.alex.unijourneybackend.modules.professor_duty.web.controller.ProfessorDutyController;
import com.alex.unijourneybackend.modules.professor_duty.web.model.DutyModelAssembler;

class ProfessorDutyControllerTest {

    private static final DegreeCourseId DEGREE = DegreeCourseId.newId();
    private static final String ADDRESS = "/api/v1/professor-duties/" + DEGREE + "/CURRICULA/professors";

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
            new ProfessorDutyController(commandBus, queryBus, new DutyModelAssembler()), new MyDutiesController(queryBus)).build();
        List<DutyView> duties = List.of(new DutyView(DEGREE.toString(), Duty.CURRICULA, List.of(new Holder("GF31KL07", "Ada", "Neri"))));
        when(queryBus.dispatch(any(GetDutiesQuery.class))).thenReturn(duties);
        when(commandBus.dispatch(any())).thenReturn(duties);
    }

    @Test
    void aDutyCanBeEntrustedAndEachHolderLosesIt() throws Exception {
        mvc.perform(get("/api/v1/professor-duties").param("degreeCourse", "INGEGNERIA"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].duty").value("CURRICULA"))
            .andExpect(jsonPath("$.content[0].links[*].rel").value(contains("entrust")))
            .andExpect(jsonPath("$.content[0].links[0].href").value(endsWith(ADDRESS)))
            .andExpect(jsonPath("$.content[0].professors[0].lastName").value("Neri"))
            .andExpect(jsonPath("$.content[0].professors[0].links[*].rel").value(contains("withdraw")))
            .andExpect(jsonPath("$.content[0].professors[0].links[0].href").value(endsWith(ADDRESS + "/GF31KL07")));
    }

    @Test
    void theChangesReachTheirCommands() throws Exception {
        mvc.perform(post(ADDRESS).contentType(MediaType.APPLICATION_JSON).content("{\"professorCode\":\"GF31KL07\"}")).andExpect(status().isOk());
        mvc.perform(delete(ADDRESS + "/GF31KL07")).andExpect(status().isOk());

        verify(commandBus).dispatch(new EntrustDutyCommand(DEGREE, Duty.CURRICULA, new ProfessorCode("GF31KL07")));
        verify(commandBus).dispatch(new WithdrawDutyCommand(DEGREE, Duty.CURRICULA, new ProfessorCode("GF31KL07")));
    }

    @Test
    void aMalformedCodeOrAnUnknownDutyIsABadRequest() throws Exception {
        mvc.perform(post(ADDRESS).contentType(MediaType.APPLICATION_JSON).content("{\"professorCode\":\"x\"}")).andExpect(status().isBadRequest());
        mvc.perform(post(ADDRESS.replace("CURRICULA", "COFFEE")).contentType(MediaType.APPLICATION_JSON).content("{\"professorCode\":\"GF31KL07\"}"))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(commandBus);
    }

    @Test
    void aProfessorReadsTheirOwn() throws Exception {
        when(queryBus.dispatch(new GetMyDutiesQuery("ada@unijourney.test")))
            .thenReturn(List.of(new MyDutyView(Duty.CURRICULA, DEGREE.toString(), "INGEGNERIA", DegreeType.BACHELOR)));

        mvc.perform(get("/api/v1/teaching/duties").principal(() -> "ada@unijourney.test"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].duty").value("CURRICULA"))
            .andExpect(jsonPath("$.content[0].degreeCourse").value("INGEGNERIA"));
    }
}
