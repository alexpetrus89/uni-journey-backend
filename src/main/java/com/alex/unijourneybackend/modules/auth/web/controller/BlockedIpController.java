package com.alex.unijourneybackend.modules.auth.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.List;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.auth.application.command.unblockip.UnblockIpCommand;
import com.alex.unijourneybackend.modules.auth.application.query.getblockedips.GetBlockedIpsQuery;
import com.alex.unijourneybackend.modules.auth.web.model.BlockedIpModel;

/** Administrators: IPs blocked by too many failed sign-ins, and lifting a block early. */
@RestController
@RequestMapping(path = "/api/v1/auth/blocked-ips")
@PreAuthorize("hasRole('ADMIN')")  // second line of defence besides paths-by-role-mappings.json
public class BlockedIpController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public BlockedIpController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }

    /** The IPs blocked now, the ones whose block ends last first. */
    @GetMapping
    public ResponseEntity<CollectionModel<BlockedIpModel>> getBlockedIps() {
        List<BlockedIpModel> items = queryBus.dispatch(new GetBlockedIpsQuery()).stream()
            .map(view -> {
                BlockedIpModel model = new BlockedIpModel(view);
                model.add(linkTo(methodOn(BlockedIpController.class).unblock(view.ip())).withRel(Rels.UNBLOCK));
                return model;
            })
            .toList();
        return ResponseEntity.ok(CollectionModel.of(items,
            linkTo(methodOn(BlockedIpController.class).getBlockedIps()).withSelfRel()));
    }

    /** Lifts the block (and the failure count); 404 if the IP is not blocked any more. */
    @PostMapping("/{ip}/unblock")
    public ResponseEntity<Void> unblock(@PathVariable String ip) {
        commandBus.dispatch(new UnblockIpCommand(ip));
        return ResponseEntity.noContent().build();
    }
}
