package com.alex.unijourneybackend.modules.student.application.query.getbyid;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.student.web.dto.response.StudentResponse;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public record GetStudentByIdQuery(UserId id) implements Query<StudentResponse> {}
