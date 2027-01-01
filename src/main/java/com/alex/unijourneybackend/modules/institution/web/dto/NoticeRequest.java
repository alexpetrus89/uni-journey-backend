package com.alex.unijourneybackend.modules.institution.web.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.alex.unijourneybackend.modules.institution.domain.model.Notice;
import com.alex.unijourneybackend.modules.institution.domain.model.NoticeLevel;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A notice to add or to change. The days are both included. */
public record NoticeRequest(
    @NotNull NoticeLevel level,
    @NotBlank @Size(max = Notice.TEXT_MAX_LENGTH) String italian,
    @NotBlank @Size(max = Notice.TEXT_MAX_LENGTH) String english,
    @NotNull LocalDate startsOn,
    @NotNull LocalDate endsOn
) {

    public Notice toNotice(UUID id) {
        return new Notice(id, level, italian, english, startsOn, endsOn);
    }
}
