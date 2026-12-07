package com.alex.unijourneybackend.modules.audit.application.query.actions;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;

public record GetAuditActionsQuery() implements Query<List<String>> {}
