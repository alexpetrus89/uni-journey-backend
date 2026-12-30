package com.alex.unijourneybackend.modules.document.infrastructure.pdf;

import java.time.LocalDate;
import java.util.List;

import com.alex.unijourneybackend.modules.document.application.readmodel.CareerDocument;
import com.alex.unijourneybackend.modules.document.domain.enums.DocumentType;
import com.alex.unijourneybackend.modules.document.domain.model.GradeSummary;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;

/** Sample documents for the renderer tests. */
final class DocumentFixtures {

    private DocumentFixtures() {}

    static final List<BookletEntryView> EXAMS = List.of(
        new BookletEntryView("Analisi matematica I", 12, 28, false, LocalDate.of(2024, 1, 20), "Informatica", "Analisi matematica (100009)", List.of()),
        new BookletEntryView("Programmazione", 12, 30, true, LocalDate.of(2024, 2, 14), "Informatica"),
        new BookletEntryView("Fisica & laboratorio <base>", 9, 24, false, LocalDate.of(2024, 6, 30), "Informatica"),
        new BookletEntryView("Corso non più attivo", null, 27, false, LocalDate.of(2025, 1, 10), null));

    static CareerDocument document(DocumentType type, boolean graduated) {
        return document(type, graduated ? "GRADUATED" : "ACTIVE");
    }

    static CareerDocument document(DocumentType type, String status) {
        boolean graduated = status.equals("GRADUATED");
        GradeSummary grades = GradeSummary.of(EXAMS.stream().map(e -> new GradeSummary.Grade(e.grade(), e.courseCfu())).toList());
        return new CareerDocument(
            type,
            "3f1c2a9e-0000-4000-8000-000000000001",
            LocalDate.of(2026, 12, 10),
            new CareerDocument.Holder("Giulia", "Rinaldi D'Amico", "RNLGLI98A41H501X", LocalDate.of(1998, 1, 1)),
            new CareerDocument.Career(
                "100011", "Informatica", "BACHELOR", 3,
                status,
                LocalDate.of(2023, 10, 2), "2026/2027", 4,
                graduated ? LocalDate.of(2026, 7, 15) : null,
                graduated ? 110 : null, graduated,
                status.equals("TRANSFERRED") ? LocalDate.of(2026, 11, 3) : null, 180),
            EXAMS,
            grades);
    }
}
