package com.alex.unijourneybackend.modules.audit.application.api;

import java.util.List;

import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditEntryView;

public interface AuditHistory {

    /** Records done by the account or about it, newest first, at most {@code limit}. */
    List<AuditEntryView> concerning(String username, String accountId, int limit);
}
