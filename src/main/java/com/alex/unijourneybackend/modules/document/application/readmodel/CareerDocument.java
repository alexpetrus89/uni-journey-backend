package com.alex.unijourneybackend.modules.document.application.readmodel;

import java.time.LocalDate;
import java.util.List;

import com.alex.unijourneybackend.modules.document.domain.enums.DocumentType;
import com.alex.unijourneybackend.modules.document.domain.model.GradeSummary;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ForeignDocument;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PersonalId;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;

/**
 * Everything a document of a career shows, collected once and handed to the renderer.
 *
 * @param documentId random identifier printed on every page, to quote the document
 * @param exams      the exams of the career, oldest first
 */
public record CareerDocument(
    DocumentType type,
    String documentId,
    LocalDate issuedOn,
    Holder holder,
    Career career,
    List<BookletEntryView> exams,
    GradeSummary grades
) {

    public CareerDocument {
        exams = List.copyOf(exams);
    }

    /** The person the document is about. */
    public record Holder(String firstName, String lastName, String taxCode, LocalDate dateOfBirth) {

        /** {@code TAX_CODE} or the kind of foreign document: the messages have a name for each. */
        public String idKind() {
            return switch (PersonalId.parse(taxCode)) {
                case TaxCode _ -> "TAX_CODE";
                case ForeignDocument document -> document.kind().name();
            };
        }

        /** As printed: a document with its country, without which the number says nothing. */
        public String idText() {
            return switch (PersonalId.parse(taxCode)) {
                case TaxCode code -> code.value();
                case ForeignDocument document -> document.number() + " (" + document.country() + ")";
            };
        }
    }

    /**
     * The career: degree course, state, year of course in the academic year of issue (past the
     * legal duration the student is "fuori corso") and, once graduated, the degree awarded or, once left
     * for another degree course, the day.
     *
     * @param degreeType BACHELOR, MASTER, ... (null if the degree course no longer exists)
     * @param planCfu    CFU of the whole study plan
     */
    public record Career(
        String register,
        String degreeCourseName,
        String degreeType,
        int duration,
        String status,
        LocalDate enrolledOn,
        String academicYear,
        int yearOfCourse,
        LocalDate graduatedOn,
        Integer finalGrade,
        boolean honors,
        LocalDate transferredOn,
        int planCfu
    ) {
        public boolean beyondDuration() { return duration > 0 && yearOfCourse > duration; }
    }
}
