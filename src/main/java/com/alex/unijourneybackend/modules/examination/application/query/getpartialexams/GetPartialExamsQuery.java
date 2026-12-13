package com.alex.unijourneybackend.modules.examination.application.query.getpartialexams;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.examination.application.readmodel.PartialExamView;

/**
 * The integrated courses the student has started but not completed (some modules passed).
 *
 * @param username the authenticated student's username
 * @param register one of their careers' registers; null for the current career
 */
public record GetPartialExamsQuery(String username, String register) implements Query<List<PartialExamView>> {}
