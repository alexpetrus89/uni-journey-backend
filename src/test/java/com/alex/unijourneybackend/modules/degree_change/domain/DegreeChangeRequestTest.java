package com.alex.unijourneybackend.modules.degree_change.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.degree_change.domain.enums.AttachmentType;
import com.alex.unijourneybackend.modules.degree_change.domain.enums.DegreeChangeStatus;
import com.alex.unijourneybackend.modules.degree_change.domain.exception.AttachmentRejectedException;
import com.alex.unijourneybackend.modules.degree_change.domain.model.Attachment;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Action;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Form;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class DegreeChangeRequestTest {

    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");
    private static final byte[] PDF = "%PDF-1.7 ...".getBytes(StandardCharsets.US_ASCII);

    private final DegreeChangeRequest request = DegreeChangeRequest.draft(
        new UserId(UUID.randomUUID()), new Register("100003"), DegreeCourseId.newId(), form("I like it more"), NOW);

    @Test
    void aSubmittedRequestCanOnlyBeWithdrawn() {
        assertThat(request.actions()).containsExactlyInAnyOrder(Action.EDIT, Action.DELETE, Action.SUBMIT, Action.ATTACH);
        request.attach(file(), NOW);
        UUID attachment = request.getAttachments().getFirst().id();

        request.submit(NOW.plusSeconds(1));

        assertThat(request.getStatus()).isEqualTo(DegreeChangeStatus.SUBMITTED);
        assertThat(request.getSubmittedAt()).contains(NOW.plusSeconds(1));
        assertThat(request.actions()).containsExactly(Action.WITHDRAW);
        Form other = form("Something else");
        Attachment another = file();
        assertThatThrownBy(() -> request.edit(other, NOW)).isInstanceOf(StateConflictException.class);
        assertThatThrownBy(() -> request.attach(another, NOW)).isInstanceOf(StateConflictException.class);
        assertThatThrownBy(() -> request.detach(attachment, NOW)).isInstanceOf(StateConflictException.class);
        assertThatThrownBy(() -> request.submit(NOW)).isInstanceOf(StateConflictException.class);
        assertThatThrownBy(request::requireDeletable).isInstanceOf(StateConflictException.class);
    }

    @Test
    void aWithdrawnRequestIsClosedForGood() {
        assertThatThrownBy(() -> request.withdraw(NOW)).isInstanceOf(StateConflictException.class);
        request.submit(NOW);
        request.withdraw(NOW.plusSeconds(5));

        assertThat(request.getStatus().isOpen()).isFalse();
        assertThat(request.getClosedAt()).contains(NOW.plusSeconds(5));
        assertThat(request.actions()).isEmpty();
        assertThatThrownBy(() -> request.withdraw(NOW)).isInstanceOf(StateConflictException.class);
    }

    @Test
    void aDraftMayLackTheReasonsButARequestMayNot() {
        request.edit(form("  "), NOW);
        assertThatThrownBy(() -> request.submit(NOW)).isInstanceOf(DomainValidationException.class);
        assertThat(request.getStatus()).isEqualTo(DegreeChangeStatus.DRAFT);
    }

    @Test
    void atMostFiveAttachments() {
        for (int i = 0; i < DegreeChangeRequest.MAX_ATTACHMENTS; i++) request.attach(file(), NOW);
        Attachment sixth = file();
        assertThatThrownBy(() -> request.attach(sixth, NOW))
            .isInstanceOfSatisfying(AttachmentRejectedException.class, e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ATTACHMENT_REJECTED));

        request.detach(request.getAttachments().getFirst().id(), NOW);
        assertThat(request.getAttachments()).hasSize(4);
        UUID unknown = UUID.randomUUID();
        assertThatThrownBy(() -> request.detach(unknown, NOW)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void theContentDecidesTheKindOfAFile() {
        byte[] png = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0 };
        byte[] jpeg = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0 };
        assertThat(Attachment.received("a.PNG", png, NOW).type()).isEqualTo(AttachmentType.PNG);
        assertThat(Attachment.received("a.jpeg", jpeg, NOW).type()).isEqualTo(AttachmentType.JPEG);
        assertThat(Attachment.received("a.pdf", PDF, NOW)).satisfies(file -> {
            assertThat(file.type()).isEqualTo(AttachmentType.PDF);
            assertThat(file.size()).isEqualTo(PDF.length);
        });
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
        page.pdf,   <html>an HTML page</html>
        empty.pdf,  ''
        page.html,  %PDF-1.7 also a page
        photo.png,  %PDF-1.7 not a photo
        noextension, %PDF-1.7
        .pdf,       %PDF-1.7 only an extension
        """)
    void whatIsNotWhatItSaysIsRefused(String name, String content) {
        byte[] bytes = content.getBytes(StandardCharsets.US_ASCII);
        assertThatThrownBy(() -> Attachment.received(name, bytes, NOW)).isInstanceOf(AttachmentRejectedException.class);
    }

    @Test
    void theNameOfAFileIsOnlyItsNameWithoutTricks() {
        assertThat(Attachment.received("C:\\docs\\..\\transcript.pdf", PDF, NOW).fileName()).isEqualTo("transcript.pdf");
        assertThat(Attachment.received("../../etc/x\r\n.pdf", PDF, NOW).fileName()).isEqualTo("x.pdf");
        // U+202E shows what follows from right to left
        assertThat(Attachment.received("a\u202Efdp.pdf", PDF, NOW).fileName()).isEqualTo("afdp.pdf");
        String tooLong = "a".repeat(150) + ".pdf";
        assertThatThrownBy(() -> Attachment.received(tooLong, PDF, NOW)).isInstanceOf(AttachmentRejectedException.class);
        assertThatThrownBy(() -> Attachment.received(null, PDF, NOW)).isInstanceOf(AttachmentRejectedException.class);
    }

    @Test
    void aFileIsAtMostFiveMegabytes() {
        byte[] largest = new byte[Attachment.MAX_SIZE];
        System.arraycopy(PDF, 0, largest, 0, PDF.length);
        assertThat(Attachment.received("a.pdf", largest, NOW).size()).isEqualTo(Attachment.MAX_SIZE);
        byte[] larger = new byte[Attachment.MAX_SIZE + 1];
        assertThatThrownBy(() -> Attachment.received("a.pdf", larger, NOW)).isInstanceOf(AttachmentRejectedException.class);
    }

    private static Attachment file() {
        return Attachment.received("transcript.pdf", PDF, NOW);
    }

    private static Form form(String motivation) {
        return new Form(DegreeCourseId.newId(), null, motivation, null);
    }
}
