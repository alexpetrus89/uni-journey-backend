package com.alex.unijourneybackend.modules.student.application.factory;

import java.util.Set;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.student.application.command.register.RegisterStudentCommand;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.user.domain.factory.AbstractUserRegistrationFactory;
import com.alex.unijourneybackend.modules.user.domain.port.PasswordEncoderPort;

@Service
public class StudentFactory
    extends AbstractUserRegistrationFactory<Student> {

    private final PasswordEncoderPort encoder;
    private final PasswordRuleEngine ruleEngine;

    public StudentFactory(PasswordEncoderPort encoder, PasswordRuleEngine ruleEngine) {
        this.encoder = encoder;
        this.ruleEngine = ruleEngine;
    }

    public Student create(RegisterStudentCommand command, DegreeCourseId degreeCourseId, Set<CourseId> initialCourseIds, Register register) {

        Student student = new Student(
            command.username(),
            command.firstName(),
            command.lastName(),
            command.dob(),
            buildTaxCode(command.taxCode()),
            buildAddress(command.street(), command.city(), command.country(), command.zip()),
            register,
            degreeCourseId,
            new StudyPlan(command.ordering(), initialCourseIds)
        );

        return initializeCredentials(student, command.phone(), encoder, ruleEngine, command.password());
    }


}
