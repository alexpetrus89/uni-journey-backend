package com.alex.unijourneybackend.modules.curriculum.web.controller;

import java.security.Principal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.application.command.createdraft.CreateCurriculumDraftCommand;
import com.alex.unijourneybackend.modules.curriculum.application.command.discarddraft.DiscardCurriculumDraftCommand;
import com.alex.unijourneybackend.modules.curriculum.application.command.offeragain.OfferCurriculumAgainCommand;
import com.alex.unijourneybackend.modules.curriculum.application.command.publish.PublishCurriculumCommand;
import com.alex.unijourneybackend.modules.curriculum.application.command.revise.ReviseCurriculumCommand;
import com.alex.unijourneybackend.modules.curriculum.application.command.savedraft.SaveCurriculumDraftCommand;
import com.alex.unijourneybackend.modules.curriculum.application.command.withdraw.WithdrawCurriculumCommand;
import com.alex.unijourneybackend.modules.curriculum.application.query.getdesk.GetCurriculumDeskQuery;
import com.alex.unijourneybackend.modules.curriculum.application.query.getdraft.GetCurriculumDraftQuery;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;
import com.alex.unijourneybackend.modules.curriculum.web.dto.CreateDraftRequest;
import com.alex.unijourneybackend.modules.curriculum.web.dto.PublishDraftRequest;
import com.alex.unijourneybackend.modules.curriculum.web.dto.SaveDraftRequest;
import com.alex.unijourneybackend.modules.curriculum.web.model.CurriculumDeskModel;
import com.alex.unijourneybackend.modules.curriculum.web.model.CurriculumDeskModelAssembler;
import com.alex.unijourneybackend.modules.curriculum.web.model.CurriculumDraftModel;

import jakarta.validation.Valid;

/**
 * Writing the curricula, for the professor who holds that duty for the degree course (HAL). The address only asks for a
 * professor: the duty is checked by the handlers, 403 without it.
 */
@RestController
@RequestMapping("/api/v1/teaching/curricula")
public class CurriculumDeskController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final CurriculumDeskModelAssembler assembler;

    public CurriculumDeskController(CommandBus commandBus, QueryBus queryBus, CurriculumDeskModelAssembler assembler) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.assembler = assembler;
    }

    @GetMapping
    public ResponseEntity<CurriculumDeskModel> getDesk(@RequestParam String degreeCourse, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(queryBus.dispatch(new GetCurriculumDeskQuery(principal.getName(), degreeCourse))));
    }

    @PostMapping("/drafts")
    public ResponseEntity<CurriculumDraftModel> createDraft(@Valid @RequestBody CreateDraftRequest request, Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assembler.toModel(commandBus.dispatch(new CreateCurriculumDraftCommand(
            principal.getName(), request.degreeCourse(), request.name(), request.description(),
            request.copyOf() == null ? null : new CurriculumId(request.copyOf())))));
    }

    /** The draft that changes a published curriculum: safe to repeat, there is one at most. */
    @PostMapping("/{id}/draft")
    public ResponseEntity<CurriculumDraftModel> revise(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(new ReviseCurriculumCommand(principal.getName(), new CurriculumId(id)))));
    }

    @GetMapping("/{id}/draft")
    public ResponseEntity<CurriculumDraftModel> getDraft(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(queryBus.dispatch(new GetCurriculumDraftQuery(principal.getName(), new CurriculumId(id)))));
    }

    @PutMapping("/{id}/draft")
    public ResponseEntity<CurriculumDraftModel> saveDraft(
        @PathVariable UUID id,
        @Valid @RequestBody SaveDraftRequest request,
        Principal principal
    ) {
        List<ElectiveSlot> slots = request.slots().stream()
            .map(slot -> new ElectiveSlot(slot.yearOfStudy(), slot.semester(), slot.cfu(),
                slot.options().stream().map(CourseId::new).collect(Collectors.toSet())))
            .toList();
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(new SaveCurriculumDraftCommand(
            principal.getName(), new CurriculumId(id), request.version(), request.name(), request.description(),
            request.courses().stream().map(CourseId::new).toList(), slots))));
    }

    @DeleteMapping("/{id}/draft")
    public ResponseEntity<Void> discardDraft(@PathVariable UUID id, Principal principal) {
        commandBus.dispatch(new DiscardCurriculumDraftCommand(principal.getName(), new CurriculumId(id)));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/draft/publication")
    public ResponseEntity<CurriculumDeskModel> publish(@PathVariable UUID id, @Valid @RequestBody PublishDraftRequest request, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(
            new PublishCurriculumCommand(principal.getName(), new CurriculumId(id), request.version()))));
    }

    @PutMapping("/{id}/withdrawal")
    public ResponseEntity<CurriculumDeskModel> withdraw(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(new WithdrawCurriculumCommand(principal.getName(), new CurriculumId(id)))));
    }

    @DeleteMapping("/{id}/withdrawal")
    public ResponseEntity<CurriculumDeskModel> offerAgain(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(new OfferCurriculumAgainCommand(principal.getName(), new CurriculumId(id)))));
    }
}
