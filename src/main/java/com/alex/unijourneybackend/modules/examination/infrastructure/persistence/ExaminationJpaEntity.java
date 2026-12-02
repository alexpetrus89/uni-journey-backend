package com.alex.unijourneybackend.modules.examination.infrastructure.persistence;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.embeddable.ExaminationIdEmbeddable;
import com.alex.unijourneybackend.modules.user.domain.model.User;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "EXAMINATIONS", schema = "academic")
public class ExaminationJpaEntity extends VersionedJpaEntity {

    @EmbeddedId
    private ExaminationIdEmbeddable id;

    @Embedded
    @AttributeOverride(name = "id", column = @Column(name = "course_id"))
    private CourseIdEmbeddable courseId;

    @Column(name = "course_name_snapshot", nullable = false, length = Examination.COURSE_NAME_SNAPSHOT_MAX_LENGTH)
    private String courseNameSnapshot;

    @Column(name = "register", nullable = false, length = 20)
    private String register;

    @Column(name = "student_first_name", nullable = false, length = User.NAME_MAX_LENGTH)
    private String studentFirstName;

    @Column(name = "student_last_name", nullable = false, length = User.NAME_MAX_LENGTH)
    private String studentLastName;

    @Column(name = "grade")
    private int grade;

    @Column(name = "with_honors")
    private boolean withHonors;

    @Column(name = "examination_date", nullable = false)
    private LocalDate date;

    protected ExaminationJpaEntity() { }

    public ExaminationIdEmbeddable getId() { return id; }
    public void setId(ExaminationIdEmbeddable id) { this.id = id; }
    public CourseIdEmbeddable getCourseId() { return courseId; }
    public void setCourseId(CourseIdEmbeddable courseId) { this.courseId = courseId; }
    public String getCourseNameSnapshot() { return courseNameSnapshot; }
    public void setCourseNameSnapshot(String v) { this.courseNameSnapshot = v; }
    public String getRegister() { return register; }
    public void setRegister(String register) { this.register = register; }
    public String getStudentFirstName() { return studentFirstName; }
    public void setStudentFirstName(String v) { this.studentFirstName = v; }
    public String getStudentLastName() { return studentLastName; }
    public void setStudentLastName(String v) { this.studentLastName = v; }
    public int getGrade() { return grade; }
    public void setGrade(int grade) { this.grade = grade; }
    public boolean isWithHonors() { return withHonors; }
    public void setWithHonors(boolean withHonors) { this.withHonors = withHonors; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }


}

