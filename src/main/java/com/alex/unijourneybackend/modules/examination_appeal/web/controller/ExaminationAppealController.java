package com.alex.unijourneybackend.modules.examination_appeal.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;
import java.util.List;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.book.BookAppealCommand;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.cancelbooking.CancelAppealBookingCommand;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getavailable.GetAvailableAppealsQuery;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getbooked.GetBookedAppealsQuery;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.web.model.AppealModel;
import com.alex.unijourneybackend.modules.examination_appeal.web.model.AppealModelAssembler;

/**
 * Student-facing examination appeal endpoints (HAL). Each appeal carries a {@code book} or
 * {@code cancel-booking} link only when that action is allowed now.
 */
@RestController
@RequestMapping(path = "/api/v1/examination-appeal")
public class ExaminationAppealController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final AppealModelAssembler assembler;

    public ExaminationAppealController(CommandBus commandBus, QueryBus queryBus, AppealModelAssembler assembler) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.assembler = assembler;
    }

    /** Appeals the student can still book: courses in the study plan not yet passed, future date, not booked. */
    @GetMapping(path = "/available")
    public ResponseEntity<CollectionModel<AppealModel>> getAvailableAppeals(Principal principal) {
        List<AppealView> appeals = queryBus.dispatch(new GetAvailableAppealsQuery(principal.getName()));
        return ResponseEntity.ok(CollectionModel.of(
            appeals.stream().map(assembler::toStudentModel).toList(),
            linkTo(methodOn(ExaminationAppealController.class).getAvailableAppeals(null)).withSelfRel()));
    }

    /** Appeals the student has booked. */
    @GetMapping(path = "/booked")
    public ResponseEntity<CollectionModel<AppealModel>> getBookedAppeals(Principal principal) {
        List<AppealView> appeals = queryBus.dispatch(new GetBookedAppealsQuery(principal.getName()));
        return ResponseEntity.ok(CollectionModel.of(
            appeals.stream().map(assembler::toStudentModel).toList(),
            linkTo(methodOn(ExaminationAppealController.class).getBookedAppeals(null)).withSelfRel()));
    }

    /** Books an appeal; the response carries the {@code cancel-booking} link if cancelling is allowed. */
    @PostMapping(path = "/{id}/booking")
    public ResponseEntity<AppealModel> bookAppeal(Principal principal, @PathVariable Long id) {
        AppealView booked = commandBus.dispatch(new BookAppealCommand(principal.getName(), id));
        return ResponseEntity.ok(assembler.toStudentModel(booked));
    }

    /** Cancels the student's booking. */
    @DeleteMapping(path = "/{id}/booking")
    public ResponseEntity<Void> cancelBooking(Principal principal, @PathVariable Long id) {
        commandBus.dispatch(new CancelAppealBookingCommand(principal.getName(), id));
        return ResponseEntity.noContent().build();
    }
}
