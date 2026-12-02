package com.alex.unijourneybackend.modules.notification.web.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.notification.application.command.markread.MarkNotificationAsReadCommand;
import com.alex.unijourneybackend.modules.notification.application.query.active.GetActiveNotificationsQuery;
import com.alex.unijourneybackend.modules.notification.web.dto.NotificationDto;
import com.alex.unijourneybackend.modules.notification.web.mapper.NotificationDtoMapper;


@RestController
@RequestMapping(path = "/api/v1/notification")
public class NotificationController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public NotificationController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }


    /**
     * This method is used to get the notifications of a student
     * @param student
     * @return a list of OutcomeNotificationDto
     */
    @GetMapping("/read/all")
    public List<NotificationDto> getAllUserNotifications(Principal principal) {
        return queryBus
            .dispatch(new GetActiveNotificationsQuery(principal.getName()))
            .stream()
            .map(NotificationDtoMapper::toDto)
            .toList();
    }


    /**
     * This method is used to mark a notification as read.
     * Only the owner of the notification can mark it as read.
     * @param id the notification id
     * @param principal the authenticated caller
     * @return a ResponseEntity
     */
    @PostMapping("/{id}/read")
    public ResponseEntity<Void> markAsRead(@PathVariable Long id, Principal principal) {
        commandBus.dispatch(new MarkNotificationAsReadCommand(principal.getName(), id));
        return ResponseEntity.ok().build();
    }


}
