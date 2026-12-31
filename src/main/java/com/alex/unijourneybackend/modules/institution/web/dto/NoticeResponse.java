package com.alex.unijourneybackend.modules.institution.web.dto;

import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

/** A notice as the pages show it: the frontend picks the language it is in. */
public record NoticeResponse(String id, String level, String italian, String english) {

    public static NoticeResponse of(Notice notice) {
        return new NoticeResponse(notice.id().toString(), notice.level().name(), notice.italian(), notice.english());
    }
}
