package com.alex.unijourneybackend.modules.degree_change.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartException;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.degree_change.application.command.attach.AttachDegreeChangeFileCommand;
import com.alex.unijourneybackend.modules.degree_change.application.command.delete.DeleteDegreeChangeCommand;
import com.alex.unijourneybackend.modules.degree_change.application.command.detach.DetachDegreeChangeFileCommand;
import com.alex.unijourneybackend.modules.degree_change.application.command.draft.DraftDegreeChangeCommand;
import com.alex.unijourneybackend.modules.degree_change.application.command.edit.EditDegreeChangeCommand;
import com.alex.unijourneybackend.modules.degree_change.application.command.submit.SubmitDegreeChangeCommand;
import com.alex.unijourneybackend.modules.degree_change.application.command.withdraw.WithdrawDegreeChangeCommand;
import com.alex.unijourneybackend.modules.degree_change.application.query.getattachment.GetDegreeChangeFileQuery;
import com.alex.unijourneybackend.modules.degree_change.application.query.getdestinations.GetDestinationsQuery;
import com.alex.unijourneybackend.modules.degree_change.application.query.getmyrequests.GetMyDegreeChangesQuery;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.AttachmentFile;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DestinationView;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.MyDegreeChanges;
import com.alex.unijourneybackend.modules.degree_change.web.dto.DegreeChangeForm;
import com.alex.unijourneybackend.modules.degree_change.web.model.DegreeChangeModel;
import com.alex.unijourneybackend.modules.degree_change.web.model.DegreeChangeModelAssembler;

import jakarta.validation.Valid;

/** The signed-in student's requests to change degree course (HAL), with their attachments. */
@RestController
@RequestMapping("/api/v1/student/degree-changes")
public class MyDegreeChangesController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final DegreeChangeModelAssembler assembler;

    public MyDegreeChangesController(CommandBus commandBus, QueryBus queryBus, DegreeChangeModelAssembler assembler) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.assembler = assembler;
    }

    /** All of them, closed ones too. {@code request-change} is there when a new one can be written. */
    @GetMapping
    public ResponseEntity<CollectionModel<DegreeChangeModel>> getMine(Principal principal) {
        MyDegreeChanges mine = queryBus.dispatch(new GetMyDegreeChangesQuery(principal.getName()));
        CollectionModel<DegreeChangeModel> body = CollectionModel.of(
            mine.requests().stream().map(assembler::toModel).toList(),
            linkTo(methodOn(MyDegreeChangesController.class).getMine(null)).withSelfRel());
        if (mine.mayAsk())
            // POST on this same collection
            body.add(linkTo(methodOn(MyDegreeChangesController.class).getMine(null)).withRel(Rels.REQUEST_CHANGE));
        return ResponseEntity.ok(body);
    }

    @GetMapping("/destinations")
    public ResponseEntity<List<DestinationView>> getDestinations(Principal principal) {
        return ResponseEntity.ok(queryBus.dispatch(new GetDestinationsQuery(principal.getName())));
    }

    @PostMapping
    public ResponseEntity<DegreeChangeModel> draft(@Valid @RequestBody DegreeChangeForm form, Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assembler.toModel(
            commandBus.dispatch(new DraftDegreeChangeCommand(principal.getName(), form.toForm()))));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DegreeChangeModel> edit(@PathVariable UUID id, @Valid @RequestBody DegreeChangeForm form, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(
            commandBus.dispatch(new EditDegreeChangeCommand(principal.getName(), id, form.toForm()))));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id, Principal principal) {
        commandBus.dispatch(new DeleteDegreeChangeCommand(principal.getName(), id));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/submission")
    public ResponseEntity<DegreeChangeModel> submit(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(new SubmitDegreeChangeCommand(principal.getName(), id))));
    }

    @PostMapping("/{id}/withdrawal")
    public ResponseEntity<DegreeChangeModel> withdraw(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(new WithdrawDegreeChangeCommand(principal.getName(), id))));
    }

    /** One file at a time. Limits: {@code spring.servlet.multipart.*}, and nginx before them. */
    @PostMapping(path = "/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DegreeChangeModel> attach(@PathVariable UUID id, @RequestPart("file") MultipartFile file, Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assembler.toModel(commandBus.dispatch(
            new AttachDegreeChangeFileCommand(principal.getName(), id, file.getOriginalFilename(), contentOf(file)))));
    }

    @DeleteMapping("/{id}/attachments/{attachmentId}")
    public ResponseEntity<DegreeChangeModel> detach(@PathVariable UUID id, @PathVariable UUID attachmentId, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(
            commandBus.dispatch(new DetachDegreeChangeFileCommand(principal.getName(), id, attachmentId))));
    }

    /** Always saved, never opened in the page: a file from outside must not run under our address. */
    @GetMapping("/{id}/attachments/{attachmentId}")
    public ResponseEntity<byte[]> download(@PathVariable UUID id, @PathVariable UUID attachmentId, Principal principal) {
        AttachmentFile file = queryBus.dispatch(new GetDegreeChangeFileQuery(principal.getName(), id, attachmentId));
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(file.mediaType()))
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
            // personal data: never kept by the browser or a proxy
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(file.content());
    }

    private static byte[] contentOf(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new MultipartException("The file could not be read", exception);
        }
    }
}
