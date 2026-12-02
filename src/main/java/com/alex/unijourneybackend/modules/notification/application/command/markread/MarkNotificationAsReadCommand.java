package com.alex.unijourneybackend.modules.notification.application.command.markread;

import com.alex.unijourneybackend.common.application.bus.command.Command;

/** Marks a notification as read, only if it belongs to the authenticated user. */
public record MarkNotificationAsReadCommand(String username, Long notificationId) implements Command<Void> {}
