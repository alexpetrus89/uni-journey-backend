package com.alex.unijourneybackend.modules.regulation.application.readmodel;

import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

/** @param version to send back with a change */
public record VersionedRegulation(Regulation regulation, long version) {}
