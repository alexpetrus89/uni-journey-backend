package com.alex.unijourneybackend.modules.admin.web.controller;

import java.security.Principal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccessView;
import com.alex.unijourneybackend.modules.admin.application.query.myaccess.GetMyAdminAccessQuery;

/**
 * {@code GET /api/v1/me/admin-access}: the panels the signed-in admin may use, for the frontend's
 * menu and routes. Only a hint for the UI: the backend checks every request on its own.
 */
@RestController
@RequestMapping("/api/v1/me/admin-access")
public class MyAdminAccessController {

    private final QueryBus queryBus;

    public MyAdminAccessController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<AdminAccessView> get(Principal principal) {
        return ResponseEntity.ok(queryBus.dispatch(new GetMyAdminAccessQuery(principal.getName())));
    }
}
