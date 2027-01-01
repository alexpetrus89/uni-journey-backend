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

import com.alex.unijourneybackend.modules.document.application.readmodel.CareerDocument;
import com.alex.unijourneybackend.modules.document.domain.enums.DocumentType;
import com.alex.unijourneybackend.modules.institution.InstitutionFixtures;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionLogo;
import com.alex.unijourneybackend.modules.institution.domain.model.Language;

/**
 * Renders every document with the real templates and messages, in both languages, and reads the
 * text back from the PDF. The files are left in {@code target/documents-preview} to look at.
 */
class OpenHtmlToPdfDocumentRendererTest {

    private static final Path PREVIEW = Path.of("target", "documents-preview");

    private final OpenHtmlToPdfDocumentRenderer renderer = renderer();

    private static OpenHtmlToPdfDocumentRenderer renderer() {
        return renderer(null);
    }

    private static OpenHtmlToPdfDocumentRenderer renderer(InstitutionLogo logo) {
        DocumentTemplateConfig config = new DocumentTemplateConfig();
        return new OpenHtmlToPdfDocumentRenderer(config.documentTemplateEngine(config.documentMessageSource()),
            InstitutionFixtures.directory(Language.IT, logo));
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

        assertThat(text).contains("LIBRETTO UNIVERSITARIO", "Università del Levante", "+39 080 111 1111", "Programmazione", "30 e lode",
            "Fisica & laboratorio <base>", "Media ponderata", "27,64", "Pagina 1 di 1");
    }

    @Test
    void drawsTheLogoAndTheColourOfTheUniversity() throws IOException {
        OpenHtmlToPdfDocumentRenderer withLogo = renderer(new InstitutionLogo("image/png", InstitutionFixtures.image("png", 1000, 100)));

        byte[] pdf = withLogo.render(DocumentFixtures.document(DocumentType.TRANSCRIPT, false), Locale.ENGLISH);

        Files.createDirectories(PREVIEW);
        Files.write(PREVIEW.resolve("transcript-logo.pdf"), pdf);
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(document.getPage(0).getResources().getXObjectNames()).isNotEmpty();
        }
        assertThat(text(pdf)).contains("Levante University");
        assertThat(withLogo.html(DocumentFixtures.document(DocumentType.TRANSCRIPT, false), Locale.ENGLISH)).contains("color: #7a1f3d;");
    }

    @Test
    void writesTheDegreeCertificateWithTheFinalGrade() throws IOException {
        String text = text(renderer.render(DocumentFixtures.document(DocumentType.DEGREE_CERTIFICATE, true), Locale.ENGLISH));

        assertThat(text).contains("DEGREE CERTIFICATE", "Bachelor's Degree", "110/110 cum laude", "15 July 2026", "Presidential Decree");
    }

    @Test
    void namesTheDocumentOfWhoHasNoTaxCode() throws IOException {
        CareerDocument document = DocumentFixtures.document(DocumentType.ENROLLMENT_CERTIFICATE, false);
        CareerDocument foreign = new CareerDocument(document.type(), document.documentId(), document.issuedOn(),
            new CareerDocument.Holder("Sanne", "de Vries", "NATIONAL_ID NL NX4K7P2R1", document.holder().dateOfBirth()),
            document.career(), document.exams(), document.grades());

        assertThat(text(renderer.render(foreign, Locale.ITALIAN))).contains("Sanne de Vries, documento d'identità NX4K7P2R1 (NL), data di nascita")
            .doesNotContain("codice fiscale");
        assertThat(text(renderer.render(document, Locale.ITALIAN))).contains("codice fiscale RNLGLI98A41H501X");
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
