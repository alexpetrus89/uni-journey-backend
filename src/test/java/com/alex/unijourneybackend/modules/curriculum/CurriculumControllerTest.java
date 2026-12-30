package com.alex.unijourneybackend.modules.curriculum;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.curriculum.application.query.getcurricula.GetCurriculaQuery;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumView;
import com.alex.unijourneybackend.modules.curriculum.web.controller.CurriculumController;

class CurriculumControllerTest {

    @Test
    void whoIsAboutToEnrollSeesCoursesAndChoices() throws Exception {
        QueryBus queryBus = mock(QueryBus.class);
        when(queryBus.dispatch(new GetCurriculaQuery("INGEGNERIA GESTIONALE"))).thenReturn(List.of(new CurriculumView("Informazione", "...", 180,
            List.of(new CurriculumView.Course("basi di dati", 6, 2, 1, List.of())),
            List.of(new CurriculumView.Slot(3, 2, 6, List.of())))));

        MockMvcBuilders.standaloneSetup(new CurriculumController(queryBus)).build()
            .perform(get("/api/v1/curricula").param("degreeCourse", "INGEGNERIA GESTIONALE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("Informazione"))
            .andExpect(jsonPath("$[0].cfu").value(180))
            .andExpect(jsonPath("$[0].courses[0].semester").value(1))
            .andExpect(jsonPath("$[0].slots[0].yearOfStudy").value(3))
            .andExpect(jsonPath("$[0].slots[0].options").isEmpty());
    }
}
