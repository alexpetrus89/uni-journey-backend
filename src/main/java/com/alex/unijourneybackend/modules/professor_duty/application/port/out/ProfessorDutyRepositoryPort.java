package com.alex.unijourneybackend.modules.professor_duty.application.port.out;

import java.util.List;
import java.util.Map;

import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.MyDutyView;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** The queries leave out the professors whose profile was removed. */
public interface ProfessorDutyRepositoryPort {

    /** No effect if the professor already holds it. */
    void add(DegreeCourseId degreeCourse, Duty duty, UserId professor);

    void remove(DegreeCourseId degreeCourse, Duty duty, UserId professor);

    void removeAll(UserId professor);

    boolean exists(UserId professor, Duty duty, DegreeCourseId degreeCourse);

    /** Duties without a professor are absent from the map. */
    Map<Duty, List<UserId>> findByDegreeCourse(DegreeCourseId degreeCourse);

    /** By name of the degree course. */
    List<MyDutyView> findByProfessor(UserId professor);
}
