package com.alex.unijourneybackend.modules.institution.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.List;
import java.util.UUID;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.institution.application.command.changelogo.ChangeInstitutionLogoCommand;
import com.alex.unijourneybackend.modules.institution.application.command.changelogo.RemoveInstitutionLogoCommand;
import com.alex.unijourneybackend.modules.institution.application.command.deletenotice.DeleteNoticeCommand;
import com.alex.unijourneybackend.modules.institution.application.command.savenotice.AddNoticeCommand;
import com.alex.unijourneybackend.modules.institution.application.command.savenotice.ChangeNoticeCommand;
import com.alex.unijourneybackend.modules.institution.application.command.updateprofile.UpdateInstitutionCommand;
import com.alex.unijourneybackend.modules.institution.application.query.getnotices.GetNoticesQuery;
import com.alex.unijourneybackend.modules.institution.application.query.getsettings.GetInstitutionSettingsQuery;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;
import com.alex.unijourneybackend.modules.institution.web.dto.InstitutionRequest;
import com.alex.unijourneybackend.modules.institution.web.dto.NoticeRequest;
import com.alex.unijourneybackend.modules.institution.web.model.InstitutionSettingsModel;
import com.alex.unijourneybackend.modules.institution.web.model.NoticeModel;

import jakarta.validation.Valid;

/**
 * The profile of the university and its notices, for administrators with the INSTITUTION panel (HAL). Every change answers
 * with what is there now: the profile, or all the notices.
 */
@RestController
@RequestMapping("/api/v1/institution-settings")
@PreAuthorize("hasRole('ADMIN')")  // second line of defence besides paths-by-role-mappings.json
public class InstitutionSettingsController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public InstitutionSettingsController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<InstitutionSettingsModel> get() {
        return ResponseEntity.ok(toModel(queryBus.dispatch(new GetInstitutionSettingsQuery())));
    }

    @PutMapping
    public ResponseEntity<InstitutionSettingsModel> update(@Valid @RequestBody InstitutionRequest request) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new UpdateInstitutionCommand(request.toInstitution(), request.version()))));
    }

    /** The body is the image. What it is, is decided by its content. */
    @PutMapping(path = "/logo", consumes = { MediaType.IMAGE_PNG_VALUE, MediaType.IMAGE_JPEG_VALUE })
    public ResponseEntity<InstitutionSettingsModel> changeLogo(@RequestBody byte[] content) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new ChangeInstitutionLogoCommand(content))));
    }

    @DeleteMapping("/logo")
    public ResponseEntity<InstitutionSettingsModel> removeLogo() {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new RemoveInstitutionLogoCommand())));
    }

    @GetMapping("/notices")
    public ResponseEntity<CollectionModel<NoticeModel>> notices() {
        return ResponseEntity.ok(toModel(queryBus.dispatch(new GetNoticesQuery())));
    }

    @PostMapping("/notices")
    public ResponseEntity<CollectionModel<NoticeModel>> addNotice(@Valid @RequestBody NoticeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(toModel(commandBus.dispatch(new AddNoticeCommand(request.toNotice(UUID.randomUUID())))));
    }

    @PutMapping("/notices/{id}")
    public ResponseEntity<CollectionModel<NoticeModel>> changeNotice(@PathVariable UUID id, @Valid @RequestBody NoticeRequest request) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new ChangeNoticeCommand(request.toNotice(id)))));
    }

    @DeleteMapping("/notices/{id}")
    public ResponseEntity<CollectionModel<NoticeModel>> deleteNotice(@PathVariable UUID id) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new DeleteNoticeCommand(id))));
    }

    private static InstitutionSettingsModel toModel(InstitutionSettings settings) {
        InstitutionSettingsModel model = new InstitutionSettingsModel(settings);
        model.add(linkTo(methodOn(InstitutionSettingsController.class).get()).withSelfRel());
        model.add(linkTo(methodOn(InstitutionSettingsController.class).update(null)).withRel(Rels.EDIT));
        model.add(linkTo(methodOn(InstitutionSettingsController.class).changeLogo(null)).withRel(Rels.CHANGE_LOGO));
        if (settings.logoVersion() != null)
            model.add(linkTo(methodOn(InstitutionSettingsController.class).removeLogo()).withRel(Rels.REMOVE_LOGO));
        return model;
    }

    private static CollectionModel<NoticeModel> toModel(List<Notice> notices) {
        CollectionModel<NoticeModel> model = CollectionModel.of(notices.stream().map(notice -> {
            NoticeModel item = new NoticeModel(notice);
            item.add(linkTo(methodOn(InstitutionSettingsController.class).changeNotice(notice.id(), null)).withRel(Rels.EDIT));
            item.add(linkTo(methodOn(InstitutionSettingsController.class).deleteNotice(notice.id())).withRel(Rels.DELETE));
            return item;
        }).toList());
        model.add(linkTo(methodOn(InstitutionSettingsController.class).notices()).withSelfRel());
        model.add(linkTo(methodOn(InstitutionSettingsController.class).addNotice(null)).withRel(Rels.ADD_NOTICE));
        return model;
    }
}
