package com.alex.unijourneybackend.modules.notification.application.query.active;

import java.util.Objects;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;

/** Unread, non-expired notifications of the authenticated user, newest first, one page at a time. */
public record GetActiveNotificationsQuery(String username, PageQuery page) implements Query<PageResult<Notification>> {

    public GetActiveNotificationsQuery {
        Objects.requireNonNull(username, "username cannot be null");
        Objects.requireNonNull(page, "page cannot be null");
    }
}
