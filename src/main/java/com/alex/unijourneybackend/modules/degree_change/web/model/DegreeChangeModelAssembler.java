package com.alex.unijourneybackend.modules.degree_change.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.List;

import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Action;
import com.alex.unijourneybackend.modules.degree_change.web.controller.MyDegreeChangesController;
import com.alex.unijourneybackend.modules.degree_change.web.model.DegreeChangeModel.AttachmentModel;

@Component
public class DegreeChangeModelAssembler implements RepresentationModelAssembler<DegreeChangeView, DegreeChangeModel> {

    @Override
    public DegreeChangeModel toModel(DegreeChangeView view) {
        List<AttachmentModel> attachments = view.attachments().stream().map(file -> toModel(view, file)).toList();
        DegreeChangeModel model = new DegreeChangeModel(view, attachments);
        view.actions().stream().sorted().forEach(action -> model.add(switch (action) {
            case EDIT -> linkTo(methodOn(MyDegreeChangesController.class).edit(view.id(), null, null)).withRel(Rels.EDIT);
            case DELETE -> linkTo(methodOn(MyDegreeChangesController.class).delete(view.id(), null)).withRel(Rels.DELETE);
            case SUBMIT -> linkTo(methodOn(MyDegreeChangesController.class).submit(view.id(), null)).withRel(Rels.SUBMIT);
            case ATTACH -> linkTo(methodOn(MyDegreeChangesController.class).attach(view.id(), null, null)).withRel(Rels.ATTACH);
            case CONFIRM -> linkTo(methodOn(MyDegreeChangesController.class).confirm(view.id(), null)).withRel(Rels.CONFIRM);
            case WITHDRAW -> linkTo(methodOn(MyDegreeChangesController.class).withdraw(view.id(), null)).withRel(Rels.WITHDRAW_REQUEST);
        }));
        return model;
    }

    private static AttachmentModel toModel(DegreeChangeView view, DegreeChangeView.File file) {
        AttachmentModel model = new AttachmentModel(file);
        model.add(linkTo(methodOn(MyDegreeChangesController.class).download(view.id(), file.id(), null)).withSelfRel());
        if (view.actions().contains(Action.ATTACH))
            model.add(linkTo(methodOn(MyDegreeChangesController.class).detach(view.id(), file.id(), null)).withRel(Rels.DELETE));
        return model;
    }
}
