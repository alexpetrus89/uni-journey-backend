package com.alex.unijourneybackend.modules.document.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.document.domain.enums.DocumentType;
import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;

class DocumentTypeTest {

    @Test
    void certificatesFollowTheStateOfTheCareer() {
        assertThat(DocumentType.ENROLLMENT_CERTIFICATE.isAvailableFor(CareerStatus.ACTIVE)).isTrue();
        assertThat(DocumentType.ENROLLMENT_CERTIFICATE.isAvailableFor(CareerStatus.GRADUATED)).isFalse();
        assertThat(DocumentType.DEGREE_CERTIFICATE.isAvailableFor(CareerStatus.ACTIVE)).isFalse();
        assertThat(DocumentType.DEGREE_CERTIFICATE.isAvailableFor(CareerStatus.GRADUATED)).isTrue();
        assertThat(DocumentType.BOOKLET.isAvailableFor(CareerStatus.GRADUATED)).isTrue();
        assertThat(DocumentType.TRANSCRIPT.isAvailableFor(CareerStatus.ACTIVE)).isTrue();
    }

    @Test
    void isFoundBySlug() {
        for (DocumentType type : DocumentType.values())
            assertThat(DocumentType.fromSlug(type.slug())).contains(type);
        assertThat(DocumentType.fromSlug("diploma")).isEmpty();
    }
}
