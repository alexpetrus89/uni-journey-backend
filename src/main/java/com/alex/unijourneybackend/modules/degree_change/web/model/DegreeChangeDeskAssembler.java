package com.alex.unijourneybackend.modules.degree_change.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.EvaluationSheet;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.RequestToEvaluate;
import com.alex.unijourneybackend.modules.degree_change.web.controller.DegreeChangeDeskController;
import com.alex.unijourneybackend.modules.degree_change.web.model.DegreeChangeModel.AttachmentModel;

@Component
public class DegreeChangeDeskAssembler {

    public RequestToEvaluateModel toModel(RequestToEvaluate row) {
        UUID id = row.request().id();
        List<AttachmentModel> attachments = row.request().attachments().stream().map(file -> {
            AttachmentModel model = new AttachmentModel(file);
            model.add(linkTo(methodOn(DegreeChangeDeskController.class).download(id, file.id(), null)).withSelfRel());
            return model;
        }).toList();
        RequestToEvaluateModel model = new RequestToEvaluateModel(row, attachments);
        model.add(linkTo(methodOn(DegreeChangeDeskController.class).getSheet(id, null)).withSelfRel());
        return model;
    }

    public EvaluationSheetModel toModel(EvaluationSheet sheet) {
        UUID id = sheet.request().request().id();
        EvaluationSheetModel model = new EvaluationSheetModel(sheet, toModel(sheet.request()));
        if (sheet.mayAccept())
            model.add(linkTo(methodOn(DegreeChangeDeskController.class).accept(id, null, null)).withRel(Rels.APPROVE));
        if (sheet.mayReject())
            model.add(linkTo(methodOn(DegreeChangeDeskController.class).reject(id, null, null)).withRel(Rels.REJECT));
        return model;
    }
}
