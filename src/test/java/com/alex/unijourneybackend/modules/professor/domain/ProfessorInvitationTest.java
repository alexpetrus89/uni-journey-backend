package com.alex.unijourneybackend.modules.professor.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.InvalidInvitationException;
import com.alex.unijourneybackend.modules.professor.domain.model.ProfessorInvitation;
import com.alex.unijourneybackend.modules.professor.domain.service.ProfessorInvitationCodes;

class ProfessorInvitationTest {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");

    private static ProfessorInvitation invitation() {
        return ProfessorInvitation.issue("hash", "Prof.Rossi@Uni.it", "admin@uni.it", NOW, Duration.ofDays(7));
    }

    @Test
    void redeemableOnceByTheInvitedEmailIgnoringCase() {
        ProfessorInvitation invitation = invitation();

        invitation.redeem(" prof.rossi@uni.it ", NOW.plusSeconds(60));

        assertThat(invitation.usedAt()).isEqualTo(NOW.plusSeconds(60));
        assertThatThrownBy(() -> invitation.redeem("prof.rossi@uni.it", NOW.plusSeconds(120)))
            .isInstanceOf(InvalidInvitationException.class);
    }

    @Test
    void notRedeemableByAnotherEmail() {
        assertThatThrownBy(() -> invitation().redeem("someone@uni.it", NOW))
            .isInstanceOf(InvalidInvitationException.class);
    }

    @Test
    void notRedeemableAfterExpiry() {
        assertThatThrownBy(() -> invitation().redeem("prof.rossi@uni.it", NOW.plus(Duration.ofDays(7))))
            .isInstanceOf(InvalidInvitationException.class);
    }

    @Test
    void codesHaveTheExpectedFormatAndHashIgnoresFormatting() {
        String code = ProfessorInvitationCodes.generate();

        assertThat(code).matches("[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}");
        assertThat(ProfessorInvitationCodes.hash(code.toLowerCase().replace("-", " ")))
            .isEqualTo(ProfessorInvitationCodes.hash(code))
            .hasSize(64);
    }
}
