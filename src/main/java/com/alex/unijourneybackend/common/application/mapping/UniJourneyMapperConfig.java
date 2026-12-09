package com.alex.unijourneybackend.common.application.mapping;

import org.mapstruct.InjectionStrategy;
import org.mapstruct.MapperConfig;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * Shared MapStruct settings for the flat mappers (web request -> command, domain -> view/DTO).
 * Fields are matched by name and a target field nobody fills fails the build, so a new or
 * renamed field can't be forgotten or swapped silently. JPA <-> domain mappers that rebuild
 * aggregates through their factories stay hand-written.
 */
@MapperConfig(
    componentModel = MappingConstants.ComponentModel.SPRING,
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    unmappedTargetPolicy = ReportingPolicy.ERROR
)
public interface UniJourneyMapperConfig {}
