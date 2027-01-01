package com.alex.unijourneybackend.modules.student.application.readmodel;

import com.alex.unijourneybackend.modules.student.application.api.ExternalDegreeView;

/**
 * @param declaration      null when the student declared nothing
 * @param neededForMaster  a master's degree course asks for a declaration: no bachelor's degree here, nor one declared and not rejected
 */
public record MyExternalDegree(ExternalDegreeView declaration, boolean neededForMaster) {}
