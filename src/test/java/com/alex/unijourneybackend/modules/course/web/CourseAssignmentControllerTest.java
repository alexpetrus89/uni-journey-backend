package com.alex.unijourneybackend.modules.course.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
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
import com.alex.unijourneybackend.modules.course.application.command.assignprofessor.AssignProfessorCommand;
import com.alex.unijourneybackend.modules.course.application.command.unassignprofessor.UnassignProfessorCommand;
import com.alex.unijourneybackend.modules.course.application.query.getassignments.GetCourseAssignmentsQuery;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentView;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.course.web.controller.CourseAssignmentController;
import com.alex.unijourneybackend.modules.course.web.model.CourseAssignmentModelAssembler;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

/** Bodies, commands and links of /api/v1/courses (HAL rendering itself is Spring HATEOAS'). */
class CourseAssignmentControllerTest {

    private static final CourseId COURSE = CourseId.newId();
    private static final CourseModuleId MODULE = CourseModuleId.newId();
    private static final ProfessorCode PROFESSOR = new ProfessorCode("PROF0001");
    private static final String BODY = "{\"professorCode\":\"PROF0001\"}";

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new CourseAssignmentController(commandBus, queryBus, new CourseAssignmentModelAssembler()))
            .setControllerAdvice(new GlobalExceptionHandler(new ProblemDetailFactory(Clock.systemUTC()), new ErrorLogger()))
            .build();
        // taught by a professor whose profile was removed; its only module has nobody
        CourseAssignmentView view = new CourseAssignmentView(COURSE.toString(), "TECNOLOGIA", "ING_MECCANICA", 12, 2,
            new CourseAssignmentView.Professor("PROF0009", null, null, false),
            List.of(new CourseAssignmentView.Module(MODULE.toString(), "MATERIALI", 6, null)));
        when(queryBus.dispatch(any(GetCourseAssignmentsQuery.class))).thenReturn(List.of(view));
        when(commandBus.dispatch(any())).thenReturn(view);
    }

    @Test
    void courseAndModulesLinkToTheirOwnProfessorAndOnlyAnAssignedOneCanBeRemoved() throws Exception {
        mvc.perform(get("/api/v1/courses").param("degreeCourse", "INGEGNERIA GESTIONALE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].professor.active").value(false))
            .andExpect(jsonPath("$.content[0].links[*].rel").value(contains("assign-professor", "unassign-professor")))
            .andExpect(jsonPath("$.content[0].links[0].href").value(endsWith("/api/v1/courses/" + COURSE + "/professor")))
            .andExpect(jsonPath("$.content[0].modules[0].links[*].rel").value(contains("assign-professor")))
            .andExpect(jsonPath("$.content[0].modules[0].links[0].href").value(
                endsWith("/api/v1/courses/" + COURSE + "/modules/" + MODULE + "/professor")));

        verify(queryBus).dispatch(new GetCourseAssignmentsQuery("INGEGNERIA GESTIONALE"));
    }

    @Test
    void theProfessorOfTheCourseAndOfAModuleReachTheirCommands() throws Exception {
        mvc.perform(put("/api/v1/courses/{id}/professor", COURSE).contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isOk());
        mvc.perform(put("/api/v1/courses/{id}/modules/{m}/professor", COURSE, MODULE).contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isOk());
        mvc.perform(delete("/api/v1/courses/{id}/professor", COURSE)).andExpect(status().isOk());
        mvc.perform(delete("/api/v1/courses/{id}/modules/{m}/professor", COURSE, MODULE)).andExpect(status().isOk());

        verify(commandBus).dispatch(new AssignProfessorCommand(COURSE, null, PROFESSOR));
        verify(commandBus).dispatch(new AssignProfessorCommand(COURSE, MODULE, PROFESSOR));
        verify(commandBus).dispatch(new UnassignProfessorCommand(COURSE, null));
        verify(commandBus).dispatch(new UnassignProfessorCommand(COURSE, MODULE));
    }

    @Test
    void aMissingOrMalformedCodeIsABadRequest() throws Exception {
        for (String body : List.of("{}", "{\"professorCode\":\"nope\"}"))
            mvc.perform(put("/api/v1/courses/{id}/professor", COURSE).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(commandBus);
    }
}
