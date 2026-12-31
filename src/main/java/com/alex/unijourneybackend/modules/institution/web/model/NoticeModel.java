package com.alex.unijourneybackend.modules.institution.web.model;

import java.time.LocalDate;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

/** HAL representation of a notice for the administrator: {@code edit} and {@code delete}. */
@Relation(itemRelation = "notice", collectionRelation = "notices")
public class NoticeModel extends RepresentationModel<NoticeModel> {

    private final Notice notice;

    public NoticeModel(Notice notice) {
        this.notice = notice;
    }

    public String getId() { return notice.id().toString(); }
    public String getLevel() { return notice.level().name(); }
    public String getItalian() { return notice.italian(); }
    public String getEnglish() { return notice.english(); }
    public LocalDate getStartsOn() { return notice.startsOn(); }
    public LocalDate getEndsOn() { return notice.endsOn(); }
}
