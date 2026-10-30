package com.alex.unijourneybackend.modules.examination.application.query.getstudentbooklet;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.examination.web.dto.response.ExaminationResponse;

/**
 * @param username il principal name (username di login) dello studente autenticato
 */
public record GetStudentBookletQuery(String username) implements Query<List<ExaminationResponse>> {}
