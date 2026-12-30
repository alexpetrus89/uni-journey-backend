package com.alex.unijourneybackend.modules.document.web.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.hateoas.Link;

import com.alex.unijourneybackend.modules.student.application.readmodel.CareerView;
import com.alex.unijourneybackend.modules.student.web.model.CareerModel;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class CareerDocumentLinkProcessorTest {

    private final CareerDocumentLinkProcessor processor = new CareerDocumentLinkProcessor();

    private static CareerView career(String status) {
        return new CareerView("c1", "100011", null, status, true, LocalDate.of(2023, 10, 2),
            null, null, null, false, null, null);
    }

    @Test
    void anOpenCareerOffersBookletTranscriptAndEnrollmentCertificate() {
        CareerModel model = processor.process(new CareerModel(career("ACTIVE"), true));

        assertThat(model.getLinks()).extracting(link -> link.getRel().value())
            .containsExactlyInAnyOrder("document-booklet", "document-transcript", "document-enrollment-certificate");
        Link booklet = model.getRequiredLink("document-booklet");
        assertThat(booklet.getHref()).endsWith("/api/v1/student/careers/100011/documents/booklet");
        assertThat(booklet.getType()).isEqualTo("application/pdf");
    }

    @Test
    void aClosedCareerOffersTheDegreeCertificateToTheAdministrator() {
        UserId account = new UserId(UUID.fromString("99999999-0000-4000-8000-000000000012"));

        CareerModel model = processor.process(new CareerModel(career("GRADUATED"), account));

        assertThat(model.getLinks()).extracting(link -> link.getRel().value())
            .containsExactlyInAnyOrder("document-booklet", "document-transcript", "document-degree-certificate");
        assertThat(model.getRequiredLink("document-degree-certificate").getHref())
            .endsWith("/api/v1/students/" + account + "/careers/100011/documents/degree-certificate");
    }

    @Test
    void noLinksWithoutAStudentOrAnAccount() {
        assertThat(processor.process(new CareerModel(career("ACTIVE"), false)).getLinks()).isEmpty();
    }
}
