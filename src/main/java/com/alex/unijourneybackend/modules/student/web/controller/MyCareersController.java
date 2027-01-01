package com.alex.unijourneybackend.modules.student.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.student.application.command.enroll.EnrollInDegreeCourseCommand;
import com.alex.unijourneybackend.modules.student.application.query.getcareers.GetCareersQuery;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerAction;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerView;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareersView;
import com.alex.unijourneybackend.modules.student.web.dto.EnrollRequest;
import com.alex.unijourneybackend.modules.student.web.model.CareerModel;
import com.alex.unijourneybackend.modules.user.web.dto.request.ExternalDegreeRequest;

import jakarta.validation.Valid;

/**
 * The logged-in student's careers (HAL): bachelor, master, ... newest first. {@code enroll} is
 * there when a new career can be started.
 */
@RestController
@RequestMapping("/api/v1/student/careers")
public class MyCareersController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public MyCareersController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<CollectionModel<CareerModel>> getMyCareers(Principal principal) {
        CareersView view = queryBus.dispatch(GetCareersQuery.mine(principal.getName()));
        CollectionModel<CareerModel> model = CollectionModel.of(
            view.careers().stream().map(career -> new CareerModel(career, true)).toList(),
            linkTo(methodOn(MyCareersController.class).getMyCareers(null)).withSelfRel());
        if (view.actions().contains(CareerAction.ENROLL))
            // POST on this same collection; built from the GET link so that reading never invokes the command handler
            model.add(linkTo(methodOn(MyCareersController.class).getMyCareers(null)).withRel(Rels.ENROLL));
        return ResponseEntity.ok(model);
    }

    @PostMapping
    public ResponseEntity<CareerModel> enroll(@Valid @RequestBody EnrollRequest request, Principal principal) {
        CareerView career = commandBus.dispatch(new EnrollInDegreeCourseCommand(principal.getName(), request.degreeCourseName(), request.curriculum(), request.ordering(),
            ExternalDegreeRequest.toDomain(request.externalDegree())));
        CareerModel model = new CareerModel(career, true);
        model.add(linkTo(methodOn(MyCareersController.class).getMyCareers(null)).withRel(Rels.CAREERS));
        return ResponseEntity.status(HttpStatus.CREATED).body(model);
    }
}
