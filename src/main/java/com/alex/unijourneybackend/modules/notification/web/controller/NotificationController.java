package com.alex.unijourneybackend.modules.notification.web.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.web.Paging;
import com.alex.unijourneybackend.modules.notification.application.command.markread.MarkNotificationAsReadCommand;
import com.alex.unijourneybackend.modules.notification.application.query.active.GetActiveNotificationsQuery;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.notification.web.dto.NotificationDto;
import com.alex.unijourneybackend.modules.notification.web.mapper.NotificationDtoMapper;


@RestController
@RequestMapping(path = "/api/v1/notification")
public class NotificationController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final NotificationDtoMapper mapper;

    public NotificationController(CommandBus commandBus, QueryBus queryBus, NotificationDtoMapper mapper) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.mapper = mapper;
    }


    /**
     * Unread, non-expired notifications of the caller, newest first. The body stays a plain list;
     * the total is in the {@value Paging#TOTAL_COUNT_HEADER} header.
     */
    @GetMapping("/read/all")
    public ResponseEntity<List<NotificationDto>> getAllUserNotifications(
        Principal principal,
        @RequestParam(defaultValue = Paging.DEFAULT_PAGE) int page,
        @RequestParam(defaultValue = Paging.DEFAULT_SIZE) int size
    ) {
        PageResult<Notification> result = queryBus
            .dispatch(new GetActiveNotificationsQuery(principal.getName(), Paging.of(page, size)));
        return ResponseEntity.ok()
            .header(Paging.TOTAL_COUNT_HEADER, String.valueOf(result.totalElements()))
            .body(result.content().stream().map(mapper::toDto).toList());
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
