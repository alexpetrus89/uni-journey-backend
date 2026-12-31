package com.alex.unijourneybackend.modules.credit_recognition.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.credit_recognition.application.port.out.CreditRecognitionRepositoryPort;
import com.alex.unijourneybackend.modules.credit_recognition.domain.enums.CreditRecognitionStatus;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.CreditEvaluation;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.CreditRecognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Plain SQL: a file is written when it opens and when it is answered. */
@Repository
@Transactional(readOnly = true)
public class JdbcCreditRecognitionRepository implements CreditRecognitionRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching the credits already earned.";
    private static final String SAVE_ERROR = "Database error while saving the credits already earned.";
    private static final String ID = "id";

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcCreditRecognitionRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<CreditRecognition> findByAccount(UserId account) {
        return find("SELECT * FROM academic.credit_recognitions WHERE account_id = :account ORDER BY opened_at DESC, id", Map.of("account", account.id()));
    }

    @Override
    public List<CreditRecognition> findByDegreeCourses(Collection<DegreeCourseId> degreeCourses) {
        if (degreeCourses.isEmpty()) return List.of();
        return find("""
            SELECT * FROM academic.credit_recognitions WHERE degree_course_id IN (:degreeCourses)
            ORDER BY status <> 'OPEN', CASE WHEN status = 'OPEN' THEN opened_at END, evaluated_at DESC, id
            """, Map.of("degreeCourses", degreeCourses.stream().map(DegreeCourseId::id).toList()));
    }

    @Override
    public Optional<CreditRecognition> findById(UUID id) {
        return find("SELECT * FROM academic.credit_recognitions WHERE id = :id", Map.of(ID, id)).stream().findFirst();
    }

    @Override
    @Transactional
    public Optional<CreditRecognition> findForUpdate(UUID id) {
        return find("SELECT * FROM academic.credit_recognitions WHERE id = :id FOR UPDATE", Map.of(ID, id)).stream().findFirst();
    }

    @Override
    @Transactional
    public void create(CreditRecognition file) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update("""
            INSERT INTO academic.credit_recognitions (id, account_id, register, degree_course_id, status, opened_at)
            VALUES (:id, :account, :register, :degreeCourse, :status, :openedAt)
            """, new MapSqlParameterSource(ID, file.getId())
                .addValue("account", file.getAccount().id())
                .addValue("register", file.getRegister().value())
                .addValue("degreeCourse", file.getDegreeCourse().id())
                .addValue("status", file.getStatus().name())
                .addValue("openedAt", Timestamp.from(file.getOpenedAt()))));
    }

    @Override
    @Transactional
    public void saveAnswer(CreditRecognition file) {
        CreditEvaluation answer = file.getEvaluation().orElseThrow();
        DataAccessGuard.run(SAVE_ERROR, () -> {
            jdbc.update("""
                UPDATE academic.credit_recognitions
                SET status = :status, evaluated_at = :at, evaluated_by = :evaluator, evaluation_note = :note WHERE id = :id
                """, new MapSqlParameterSource(ID, file.getId())
                    .addValue("status", file.getStatus().name())
                    .addValue("at", Timestamp.from(answer.at()))
                    .addValue("evaluator", answer.evaluator().id())
                    .addValue("note", answer.note()));
            jdbc.batchUpdate("""
                INSERT INTO academic.credit_recognition_exams (recognition_id, examination_id, module_result_id, course_id)
                SELECT :id, coalesce(module.examination_id, chosen.id), module.id, :course
                FROM (SELECT CAST(:exam AS uuid) AS id) chosen LEFT JOIN academic.module_results module ON module.id = chosen.id
                """, answer.recognitions().stream()
                    .flatMap(decision -> decision.exams().stream().map(exam -> new MapSqlParameterSource(ID, file.getId())
                        .addValue("exam", exam)
                        .addValue("course", decision.course().id())))
                    .toArray(MapSqlParameterSource[]::new));
        });
    }

    private List<CreditRecognition> find(String sql, Map<String, ?> parameters) {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query(sql, parameters, (row, n) -> file(row)));
    }

    private CreditRecognition file(ResultSet row) throws SQLException {
        UUID id = row.getObject(ID, UUID.class);
        Timestamp at = row.getTimestamp("evaluated_at");
        return CreditRecognition.restore(
            id,
            new UserId(row.getObject("account_id", UUID.class)),
            new Register(row.getString("register")),
            new DegreeCourseId(row.getObject("degree_course_id", UUID.class)),
            row.getTimestamp("opened_at").toInstant(),
            CreditRecognitionStatus.valueOf(row.getString("status")),
            at == null ? null : new CreditEvaluation(new UserId(row.getObject("evaluated_by", UUID.class)), at.toInstant(),
                row.getString("evaluation_note"), recognitions(id)));
    }

    private List<Recognition> recognitions(UUID file) {
        Map<CourseId, Set<UUID>> exams = new LinkedHashMap<>();
        jdbc.query("SELECT course_id, coalesce(module_result_id, examination_id) AS exam FROM academic.credit_recognition_exams WHERE recognition_id = :id ORDER BY course_id",
            Map.of(ID, file), row -> {
                exams.computeIfAbsent(new CourseId(row.getObject("course_id", UUID.class)), course -> new HashSet<>())
                    .add(row.getObject("exam", UUID.class));
            });
        return exams.entrySet().stream().map(entry -> new Recognition(entry.getKey(), entry.getValue())).toList();
    }
}
