package com.alex.unijourneybackend.modules.credit_recognition.web.model;

import java.util.List;

import org.springframework.hateoas.RepresentationModel;

import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditSheet;

/** A file in front of the professor, with the links to answer while it is open. */
public class CreditSheetModel extends RepresentationModel<CreditSheetModel> {

    private final CreditSheet sheet;
    private final CreditsToEvaluateModel file;

    public CreditSheetModel(CreditSheet sheet, CreditsToEvaluateModel file) {
        this.sheet = sheet;
        this.file = file;
    }

    public CreditsToEvaluateModel getFile() { return file; }
    public List<CreditSheet.Exam> getExams() { return sheet.exams(); }
    public List<CreditSheet.PlannedCourse> getPlan() { return sheet.plan(); }
}
