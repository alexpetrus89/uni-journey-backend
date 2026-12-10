package com.alex.unijourneybackend.modules.student.web.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.student.application.query.getcareers.GetCareersQuery;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerAction;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareersView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** The action links are built without methodOn on the command endpoints, so their URIs are checked here. */
class CareerActionLinksTest {

    private final QueryBus queryBus = mock(QueryBus.class);

    @Test
    void graduateLinkPointsToTheGraduationEndpoint() {
        UserId id = new UserId(UUID.fromString("99999999-0000-4000-8000-000000000012"));
        when(queryBus.dispatch(any(GetCareersQuery.class))).thenReturn(new CareersView(List.of(), Set.of(CareerAction.GRADUATE)));
        StudentController controller = new StudentController(mock(CommandBus.class), queryBus, null);

        var body = controller.getCareers(id).getBody();

        assertThat(body.getRequiredLink(Rels.GRADUATE).getHref()).endsWith("/api/v1/students/" + id + "/graduation");
    }

    @Test
    void enrollLinkPointsToTheCareersCollection() {
        when(queryBus.dispatch(any(GetCareersQuery.class))).thenReturn(new CareersView(List.of(), Set.of(CareerAction.ENROLL)));
        MyCareersController controller = new MyCareersController(mock(CommandBus.class), queryBus);

        var body = controller.getMyCareers(() -> "giulia").getBody();

        assertThat(body.getRequiredLink(Rels.ENROLL).getHref()).endsWith("/api/v1/student/careers");
    }
}
