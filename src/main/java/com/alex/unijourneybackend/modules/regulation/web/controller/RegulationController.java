package com.alex.unijourneybackend.modules.regulation.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.List;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.regulation.application.command.delete.DeleteRegulationCommand;
import com.alex.unijourneybackend.modules.regulation.application.command.save.AddRegulationCommand;
import com.alex.unijourneybackend.modules.regulation.application.command.save.ChangeRegulationCommand;
import com.alex.unijourneybackend.modules.regulation.application.query.list.GetRegulationsQuery;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView;
import com.alex.unijourneybackend.modules.regulation.web.dto.RegulationRequest;
import com.alex.unijourneybackend.modules.regulation.web.model.RegulationModel;

import jakarta.validation.Valid;

/** The regulations, for administrators with the REGULATIONS panel (HAL). Every change answers with all of them. */
@RestController
@RequestMapping("/api/v1/regulations")
@PreAuthorize("hasRole('ADMIN')")  // second line of defence besides paths-by-role-mappings.json
public class RegulationController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public RegulationController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<CollectionModel<RegulationModel>> list() {
        return ResponseEntity.ok(toModel(queryBus.dispatch(new GetRegulationsQuery())));
    }

    @PostMapping
    public ResponseEntity<CollectionModel<RegulationModel>> add(@Valid @RequestBody RegulationRequest request) {
        int year = Guard.notNull(request.firstYear(), "The first academic year is mandatory.");
        return ResponseEntity.status(HttpStatus.CREATED).body(toModel(commandBus.dispatch(new AddRegulationCommand(request.toRegulation(year)))));
    }

    @PutMapping("/{firstYear}")
    public ResponseEntity<CollectionModel<RegulationModel>> change(@PathVariable int firstYear, @Valid @RequestBody RegulationRequest request) {
        long version = Guard.notNull(request.version(), "The version is mandatory.");
        return ResponseEntity.ok(toModel(commandBus.dispatch(new ChangeRegulationCommand(request.toRegulation(firstYear), version))));
    }

    @DeleteMapping("/{firstYear}")
    public ResponseEntity<CollectionModel<RegulationModel>> delete(@PathVariable int firstYear) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new DeleteRegulationCommand(new AcademicYear(firstYear)))));
    }

    private static CollectionModel<RegulationModel> toModel(List<RegulationView> regulations) {
        CollectionModel<RegulationModel> model = CollectionModel.of(regulations.stream().map(view -> {
            RegulationModel item = new RegulationModel(view);
            if (view.canChange()) {
                item.add(linkTo(methodOn(RegulationController.class).change(item.getFirstYear(), null)).withRel(Rels.EDIT));
                item.add(linkTo(methodOn(RegulationController.class).delete(item.getFirstYear())).withRel(Rels.DELETE));
            }
            return item;
        }).toList());
        model.add(linkTo(methodOn(RegulationController.class).list()).withSelfRel());
        model.add(linkTo(methodOn(RegulationController.class).add(null)).withRel(Rels.ADD_REGULATION));
        return model;
    }
}
