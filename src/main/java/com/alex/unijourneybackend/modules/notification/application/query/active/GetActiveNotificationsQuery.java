package com.alex.unijourneybackend.modules.notification.application.query.active;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;

/** Unread, non-expired notifications of the authenticated user. */
public record GetActiveNotificationsQuery(String username) implements Query<List<Notification>> {}
