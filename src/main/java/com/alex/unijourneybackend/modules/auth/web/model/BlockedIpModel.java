package com.alex.unijourneybackend.modules.auth.web.model;

import java.time.Instant;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.auth.application.readmodel.BlockedIpView;

/** A blocked IP in the list; links {@code unblock}. */
@Relation(itemRelation = "blockedIp", collectionRelation = "blockedIps")
public class BlockedIpModel extends RepresentationModel<BlockedIpModel> {

    private final BlockedIpView view;

    public BlockedIpModel(BlockedIpView view) {
        this.view = view;
    }

    public String getIp() { return view.ip(); }
    public Instant getBlockedUntil() { return view.blockedUntil(); }
}
