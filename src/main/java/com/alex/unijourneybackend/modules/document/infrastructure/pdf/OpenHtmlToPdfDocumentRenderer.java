package com.alex.unijourneybackend.modules.document.infrastructure.pdf;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.jsoup.Jsoup;
import org.jsoup.helper.W3CDom;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import com.alex.unijourneybackend.modules.document.application.port.out.DocumentRendererPort;
import com.alex.unijourneybackend.modules.document.application.readmodel.CareerDocument;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;

/**
 * HTML to PDF: the Thymeleaf template of the document type is rendered to HTML, parsed by jsoup
 * into a W3C DOM (openhtmltopdf wants well-formed XML) and laid out by openhtmltopdf (CSS 2.1 +
 * paged media: page size, running header/footer, page counters) on PDFBox.
 */
@Component
public class OpenHtmlToPdfDocumentRenderer implements DocumentRendererPort {

    private final ITemplateEngine engine;

    public OpenHtmlToPdfDocumentRenderer(@Qualifier("documentTemplateEngine") ITemplateEngine engine) {
        this.engine = engine;
    }

    @Override
    public byte[] render(CareerDocument document, Locale locale) {
        return toPdf(html(document, locale));
    }

    /** The HTML of the document (also handy to look at a template in a test). */
    public String html(CareerDocument document, Locale locale) {
        Objects.requireNonNull(document, "document must not be null");
        Context context = new Context(Objects.requireNonNull(locale, "locale must not be null"),
            Map.of("doc", document, "career", document.career(), "holder", document.holder(), "grades", document.grades()));
        return engine.process(document.type().slug(), context);
    }

    private static byte[] toPdf(String html) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.withW3cDocument(new W3CDom().fromJsoup(Jsoup.parse(html)), "/");
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not render the PDF document", ex);
        }
    }
}
