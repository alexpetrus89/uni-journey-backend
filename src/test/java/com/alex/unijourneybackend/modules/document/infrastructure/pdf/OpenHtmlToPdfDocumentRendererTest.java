package com.alex.unijourneybackend.modules.document.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.alex.unijourneybackend.modules.document.domain.enums.DocumentType;

/**
 * Renders every document with the real templates and messages, in both languages, and reads the
 * text back from the PDF. The files are left in {@code target/documents-preview} to look at.
 */
class OpenHtmlToPdfDocumentRendererTest {

    private static final Path PREVIEW = Path.of("target", "documents-preview");

    private final OpenHtmlToPdfDocumentRenderer renderer = renderer();

    private static OpenHtmlToPdfDocumentRenderer renderer() {
        DocumentTemplateConfig config = new DocumentTemplateConfig();
        return new OpenHtmlToPdfDocumentRenderer(config.documentTemplateEngine(config.documentMessageSource()));
    }

    @ParameterizedTest
    @EnumSource(DocumentType.class)
    void rendersEveryDocumentInItalianAndEnglish(DocumentType type) throws IOException {
        boolean graduated = type == DocumentType.DEGREE_CERTIFICATE;
        for (Locale locale : new Locale[] { Locale.ITALIAN, Locale.ENGLISH }) {
            byte[] pdf = renderer.render(DocumentFixtures.document(type, graduated), locale);

            Files.createDirectories(PREVIEW);
            Files.write(PREVIEW.resolve(type.slug() + "-" + locale.getLanguage() + ".pdf"), pdf);

            String text = text(pdf);
            assertThat(text).contains("Rinaldi D'Amico", "100011", "RNLGLI98A41H501X");
            assertThat(text).doesNotContain("??");   // a missing message renders as ??key_locale??
        }
    }

    @Test
    void writesTheBookletInItalianWithGradesAndAverages() throws IOException {
        String text = text(renderer.render(DocumentFixtures.document(DocumentType.BOOKLET, false), Locale.ITALIAN));

        assertThat(text).contains("LIBRETTO UNIVERSITARIO", "Università UniJourney", "Programmazione", "30 e lode",
            "Fisica & laboratorio <base>", "Media ponderata", "27,64", "Pagina 1 di 1");
    }

    @Test
    void writesTheDegreeCertificateWithTheFinalGrade() throws IOException {
        String text = text(renderer.render(DocumentFixtures.document(DocumentType.DEGREE_CERTIFICATE, true), Locale.ENGLISH));

        assertThat(text).contains("DEGREE CERTIFICATE", "Bachelor's Degree", "110/110 cum laude", "15 July 2026", "Presidential Decree");
    }

    @Test
    void writesTheEnrollmentCertificateBeyondTheLegalDuration() throws IOException {
        String text = text(renderer.render(DocumentFixtures.document(DocumentType.ENROLLMENT_CERTIFICATE, false), Locale.ITALIAN));

        assertThat(text).contains("2026/2027", "fuori corso", "durata legale di 3 anni", "4° anno");
    }

    @Test
    void writesWhereARecognisedExamComesFrom() throws IOException {
        String text = text(renderer.render(DocumentFixtures.document(DocumentType.BOOKLET, false), Locale.ITALIAN));

        assertThat(text).containsOnlyOnce("Convalidato da").contains("Convalidato da Analisi matematica (100009)");
    }

    @Test
    void writesThatTheCareerEndedWithAChangeOfDegreeCourse() throws IOException {
        assertThat(text(renderer.render(DocumentFixtures.document(DocumentType.TRANSCRIPT, "TRANSFERRED"), Locale.ITALIAN)))
            .contains("La carriera si è chiusa il 03/11/2026 per cambio di corso di studio");
        assertThat(text(renderer.render(DocumentFixtures.document(DocumentType.BOOKLET, "TRANSFERRED"), Locale.ENGLISH)))
            .contains("Closed by a change of degree course");
    }

    private static String text(byte[] pdf) throws IOException {
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document).replaceAll("\\s+", " ");
        }
    }
}
