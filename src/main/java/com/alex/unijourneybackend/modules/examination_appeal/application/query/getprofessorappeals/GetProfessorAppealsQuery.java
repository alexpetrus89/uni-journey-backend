package com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeals;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;

/** Tutti gli appelli gestiti dal docente autenticato, con l'elenco dei prenotati. */
public record GetProfessorAppealsQuery(String username) implements Query<List<ExaminationAppealDto>> {}
