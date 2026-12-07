package com.alex.unijourneybackend.modules.auth.application.query.getblockedips;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.auth.application.readmodel.BlockedIpView;

/** {@code GET /api/v1/auth/blocked-ips}: the IPs blocked now by failed sign-ins. */
public record GetBlockedIpsQuery() implements Query<List<BlockedIpView>> {}
