package com.alex.unijourneybackend.modules.auth.application.query.getblockedips;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.auth.application.readmodel.BlockedIpView;
import com.alex.unijourneybackend.modules.auth.application.service.LoginAttemptService;

@Service
public class GetBlockedIpsHandler implements QueryHandler<GetBlockedIpsQuery, List<BlockedIpView>> {

    private final LoginAttemptService attempts;

    public GetBlockedIpsHandler(LoginAttemptService attempts) {
        this.attempts = attempts;
    }

    @Override
    public List<BlockedIpView> handle(GetBlockedIpsQuery query) {
        return attempts.blockedIps();
    }
}
