package com.alex.unijourneybackend.modules.credit_recognition.application.api;

import java.util.List;

import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.RecognizedCourse;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

/** The exams of a career that can count in another, and their way into its booklet. */
public interface ExamRecognition {

    /** The exams of a career that can count elsewhere: not an internship or a final exam, nor one whose course no longer exists. */
    List<PassedExam> passedExams(Register register);

    /**
     * The courses that count as passed, by name, with the grades the booklet has now. A decision about a course or an exam that no longer
     * exists is left out.
     */
    List<RecognizedCourse> recognized(List<PassedExam> exams, List<Recognition> decisions);

    /** Writes them in the booklet of a career. */
    void record(List<RecognizedCourse> recognized, Register career, AccountSummary student);
}
