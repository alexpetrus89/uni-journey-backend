package com.alex.unijourneybackend.modules.professor_duty.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.professor_duty.application.query.getmyduties.GetMyDutiesQuery;
import com.alex.unijourneybackend.modules.professor_duty.web.model.MyDutyModel;

/** The duties of the authenticated professor (HAL): the frontend shows a panel for each. */
@RestController
@RequestMapping("/api/v1/teaching/duties")
public class MyDutiesController {

    private final QueryBus queryBus;

    public MyDutiesController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<CollectionModel<MyDutyModel>> getMyDuties(Principal principal) {
        return ResponseEntity.ok(CollectionModel.of(
            queryBus.dispatch(new GetMyDutiesQuery(principal.getName())).stream().map(MyDutyModel::new).toList(),
            linkTo(methodOn(MyDutiesController.class).getMyDuties(null)).withSelfRel()));
    }
}
