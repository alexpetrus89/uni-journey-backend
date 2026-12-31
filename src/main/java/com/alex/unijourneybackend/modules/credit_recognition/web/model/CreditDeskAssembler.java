package com.alex.unijourneybackend.modules.credit_recognition.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditSheet;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditsToEvaluate;
import com.alex.unijourneybackend.modules.credit_recognition.web.controller.CreditRecognitionDeskController;

@Component
public class CreditDeskAssembler {

    public CreditsToEvaluateModel toModel(CreditsToEvaluate row) {
        CreditsToEvaluateModel model = new CreditsToEvaluateModel(row);
        model.add(linkTo(methodOn(CreditRecognitionDeskController.class).getSheet(row.file().id(), null)).withSelfRel());
        return model;
    }

    public CreditSheetModel toModel(CreditSheet sheet) {
        UUID id = sheet.file().file().id();
        CreditSheetModel model = new CreditSheetModel(sheet, toModel(sheet.file()));
        if (sheet.mayRecognize())
            model.add(linkTo(methodOn(CreditRecognitionDeskController.class).recognize(id, null, null)).withRel(Rels.APPROVE));
        if (sheet.mayReject())
            model.add(linkTo(methodOn(CreditRecognitionDeskController.class).reject(id, null, null)).withRel(Rels.REJECT));
        return model;
    }
}
