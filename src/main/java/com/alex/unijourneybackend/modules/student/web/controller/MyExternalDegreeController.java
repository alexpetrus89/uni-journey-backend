package com.alex.unijourneybackend.modules.student.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

import java.security.Principal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.student.application.command.externaldegree.CorrectExternalDegreeCommand;
import com.alex.unijourneybackend.modules.student.application.query.externaldegree.GetMyExternalDegreeQuery;
import com.alex.unijourneybackend.modules.student.application.readmodel.MyExternalDegree;
import com.alex.unijourneybackend.modules.student.domain.enums.DeclarationStatus;
import com.alex.unijourneybackend.modules.student.web.model.MyExternalDegreeModel;
import com.alex.unijourneybackend.modules.user.web.dto.request.ExternalDegreeRequest;

import jakarta.validation.Valid;

/** The bachelor's degree of another university the logged-in student declared at the enrollment in a master's degree course (HAL). */
@RestController
@RequestMapping("/api/v1/student/external-degree")
public class MyExternalDegreeController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public MyExternalDegreeController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<MyExternalDegreeModel> get(Principal principal) {
        return ResponseEntity.ok(toModel(queryBus.dispatch(new GetMyExternalDegreeQuery(principal.getName()))));
    }

    @PutMapping
    public ResponseEntity<MyExternalDegreeModel> correct(@Valid @RequestBody ExternalDegreeRequest request, Principal principal) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new CorrectExternalDegreeCommand(principal.getName(), request.toDomain()))));
    }

    /** Links built from the base path: reading never invokes the command handler. */
    private static MyExternalDegreeModel toModel(MyExternalDegree mine) {
        MyExternalDegreeModel model = new MyExternalDegreeModel(mine);
        model.add(linkTo(MyExternalDegreeController.class).withSelfRel());
        if (mine.declaration() != null && mine.declaration().status() != DeclarationStatus.VERIFIED)
            model.add(linkTo(MyExternalDegreeController.class).withRel(Rels.EDIT));
        return model;
    }
}
