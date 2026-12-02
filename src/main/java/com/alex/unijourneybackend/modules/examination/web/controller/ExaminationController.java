package com.alex.unijourneybackend.modules.examination.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;
import java.util.List;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.examination.application.command.acceptgrade.AcceptGradeCommand;
import com.alex.unijourneybackend.modules.examination.application.query.getstudentbooklet.GetStudentBookletQuery;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;
import com.alex.unijourneybackend.modules.examination.web.model.BookletEntryModel;

/** Student booklet (HAL). */
@RestController
@RequestMapping(path = "/api/v1/examination")
public class ExaminationController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public ExaminationController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }

    @GetMapping(path = "/booklet")
    public ResponseEntity<CollectionModel<BookletEntryModel>> getBooklet(Principal principal) {
        List<BookletEntryView> entries = queryBus.dispatch(new GetStudentBookletQuery(principal.getName()));
        return ResponseEntity.ok(CollectionModel.of(
            entries.stream().map(BookletEntryModel::new).toList(),
            linkTo(methodOn(ExaminationController.class).getBooklet(null)).withSelfRel()));
    }

    /** Registers a passing outcome in the booklet; the response links back to the booklet. */
    @PostMapping(path = "/from-outcome/{outcomeId}")
    public ResponseEntity<BookletEntryModel> acceptGrade(Principal principal, @PathVariable Long outcomeId) {
        BookletEntryModel model = new BookletEntryModel(commandBus.dispatch(new AcceptGradeCommand(principal.getName(), outcomeId)));
        model.add(linkTo(methodOn(ExaminationController.class).getBooklet(null)).withRel(Rels.BOOKLET));
        return ResponseEntity.ok(model);
    }
}
