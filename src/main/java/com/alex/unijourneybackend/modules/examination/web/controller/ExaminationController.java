package com.alex.unijourneybackend.modules.examination.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;
import java.util.List;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.examination.application.query.getpartialexams.GetPartialExamsQuery;
import com.alex.unijourneybackend.modules.examination.application.query.getstudentbooklet.GetStudentBookletQuery;
import com.alex.unijourneybackend.modules.examination.application.readmodel.PartialExamView;
import com.alex.unijourneybackend.modules.examination.web.model.PartialExamModel;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;
import com.alex.unijourneybackend.modules.examination.web.model.BookletEntryModel;

/** Student booklet (HAL). */
@RestController
@RequestMapping(path = "/api/v1/examination")
public class ExaminationController {

    private final QueryBus queryBus;

    public ExaminationController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping(path = "/booklet")
    public ResponseEntity<CollectionModel<BookletEntryModel>> getBooklet(
        @RequestParam(required = false) String register,
        Principal principal
    ) {
        List<BookletEntryView> entries = queryBus.dispatch(new GetStudentBookletQuery(principal.getName(), register));
        return ResponseEntity.ok(CollectionModel.of(
            entries.stream().map(BookletEntryModel::new).toList(),
            linkTo(methodOn(ExaminationController.class).getBooklet(register, null)).withSelfRel()));
    }

    /** The integrated courses in progress: modules passed, modules missing, deadline. */
    @GetMapping(path = "/booklet/partials")
    public ResponseEntity<CollectionModel<PartialExamModel>> getPartialExams(
        @RequestParam(required = false) String register,
        Principal principal
    ) {
        List<PartialExamView> partials = queryBus.dispatch(new GetPartialExamsQuery(principal.getName(), register));
        return ResponseEntity.ok(CollectionModel.of(
            partials.stream().map(PartialExamModel::new).toList(),
            linkTo(methodOn(ExaminationController.class).getPartialExams(register, null)).withSelfRel(),
            linkTo(methodOn(ExaminationController.class).getBooklet(register, null)).withRel(Rels.BOOKLET)));
    }
}
