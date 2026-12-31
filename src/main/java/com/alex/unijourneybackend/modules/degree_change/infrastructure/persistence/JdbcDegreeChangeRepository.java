package com.alex.unijourneybackend.modules.degree_change.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_change.application.port.out.DegreeChangeRepositoryPort;
import com.alex.unijourneybackend.modules.degree_change.domain.enums.AttachmentType;
import com.alex.unijourneybackend.modules.degree_change.domain.enums.DegreeChangeStatus;
import com.alex.unijourneybackend.modules.degree_change.domain.model.Attachment;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Form;
import com.alex.unijourneybackend.modules.degree_change.domain.model.Evaluation;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Plain SQL, so that no query loads the content of a file unless it is the one that downloads it. */
@Repository
@Transactional(readOnly = true)
public class JdbcDegreeChangeRepository implements DegreeChangeRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching the requests to change degree course.";
    private static final String SAVE_ERROR = "Database error while saving a request to change degree course.";
    private static final String REQUEST = "request";
    private static final String CUTOFF = "cutoff";

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcDegreeChangeRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<DegreeChangeRequest> findByAccount(UserId account) {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query(
            "SELECT * FROM academic.degree_change_requests WHERE account_id = :account ORDER BY created_at DESC, id",
            Map.of("account", account.id()), (row, n) -> request(row)));
    }

    @Override
    public List<DegreeChangeRequest> findToEvaluate(Collection<DegreeCourseId> destinations) {
        if (destinations.isEmpty()) return List.of();
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query("""
            SELECT * FROM academic.degree_change_requests
            WHERE destination_id IN (:destinations) AND status IN ('SUBMITTED', 'ACCEPTED', 'REJECTED', 'CONFIRMED', 'EXPIRED')
            ORDER BY status <> 'SUBMITTED', CASE WHEN status = 'SUBMITTED' THEN submitted_at END, submitted_at DESC, id
            """, Map.of("destinations", destinations.stream().map(DegreeCourseId::id).toList()), (row, n) -> request(row)));
    }

    @Override
    public Optional<DegreeChangeRequest> findById(UUID id) {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query(
            "SELECT * FROM academic.degree_change_requests WHERE id = :request",
            Map.of(REQUEST, id), (row, n) -> request(row)).stream().findFirst());
    }

    @Override
    @Transactional
    public Optional<DegreeChangeRequest> findForUpdate(UUID id) {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query(
            "SELECT * FROM academic.degree_change_requests WHERE id = :request FOR UPDATE",
            Map.of(REQUEST, id), (row, n) -> request(row)).stream().findFirst());
    }

    @Override
    @Transactional
    public void create(DegreeChangeRequest request) {
        DataAccessGuard.run(SAVE_ERROR, () -> {
            try {
                jdbc.update("""
                    INSERT INTO academic.degree_change_requests
                        (id, account_id, register, origin_id, destination_id, curriculum, motivation, notes, status,
                         created_at, updated_at, submitted_at, closed_at)
                    VALUES (:request, :account, :register, :origin, :destination, :curriculum, :motivation, :notes, :status,
                            :createdAt, :updatedAt, :submittedAt, :closedAt)
                    """, parameters(request));
            } catch (DuplicateKeyException alreadyOpen) {
                throw new StateConflictException("There is already an open request to change degree course.");
            }
        });
    }

    @Override
    @Transactional
    public void update(DegreeChangeRequest request) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update("""
            UPDATE academic.degree_change_requests
            SET destination_id = :destination, curriculum = :curriculum, motivation = :motivation, notes = :notes,
                status = :status, updated_at = :updatedAt, submitted_at = :submittedAt, closed_at = :closedAt,
                evaluated_at = :evaluatedAt, evaluated_by = :evaluatedBy, evaluation_note = :evaluationNote, entry_year = :entryYear
            WHERE id = :request
            """, parameters(request)));
    }

    @Override
    @Transactional
    public void addRecognitions(UUID request, List<Recognition> recognitions) {
        MapSqlParameterSource[] rows = recognitions.stream()
            .flatMap(recognition -> recognition.exams().stream().map(exam -> new MapSqlParameterSource(REQUEST, request)
                .addValue("exam", exam)
                .addValue("course", recognition.course().id())))
            .toArray(MapSqlParameterSource[]::new);
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.batchUpdate("""
            INSERT INTO academic.degree_change_recognitions (request_id, examination_id, module_result_id, course_id)
            SELECT :request, coalesce(module.examination_id, chosen.id), module.id, :course
            FROM (SELECT CAST(:exam AS uuid) AS id) chosen LEFT JOIN academic.module_results module ON module.id = chosen.id
            """, rows));
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update(
            "DELETE FROM academic.degree_change_requests WHERE id = :request", Map.of(REQUEST, id)));
    }

    @Override
    @Transactional
    public void addAttachment(UUID request, Attachment attachment, byte[] content) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update("""
            INSERT INTO academic.degree_change_attachments (id, request_id, file_name, type, size, uploaded_at, content)
            VALUES (:id, :request, :fileName, :type, :size, :uploadedAt, :content)
            """, new MapSqlParameterSource("id", attachment.id())
                .addValue(REQUEST, request)
                .addValue("fileName", attachment.fileName())
                .addValue("type", attachment.type().name())
                .addValue("size", attachment.size())
                .addValue("uploadedAt", timestamp(attachment.uploadedAt()))
                .addValue("content", content)));
    }

    @Override
    @Transactional
    public void removeAttachment(UUID attachment) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update(
            "DELETE FROM academic.degree_change_attachments WHERE id = :id", Map.of("id", attachment)));
    }

    @Override
    public byte[] contentOf(UUID attachment) {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query(
            "SELECT content FROM academic.degree_change_attachments WHERE id = :id",
            Map.of("id", attachment), (row, n) -> row.getBytes("content")).stream().findFirst())
            .orElseThrow(() -> new NoSuchElementException("Attachment not found."));
    }

    @Override
    @Transactional
    public int expireAcceptedBefore(Instant cutoff, Instant now) {
        return DataAccessGuard.call(SAVE_ERROR, () -> jdbc.update("""
            UPDATE academic.degree_change_requests SET status = 'EXPIRED', closed_at = :now, updated_at = :now
            WHERE status = 'ACCEPTED' AND evaluated_at <= :cutoff
            """, Map.of(CUTOFF, timestamp(cutoff), "now", timestamp(now))));
    }

    @Override
    @Transactional
    public int deleteAttachmentsClosedBefore(Instant cutoff) {
        return DataAccessGuard.call(SAVE_ERROR, () -> jdbc.update("""
            DELETE FROM academic.degree_change_attachments a USING academic.degree_change_requests r
            WHERE r.id = a.request_id AND r.closed_at < :cutoff
            """, Map.of(CUTOFF, timestamp(cutoff))));
    }

    @Override
    @Transactional
    public int deleteDraftsUntouchedSince(Instant cutoff) {
        return DataAccessGuard.call(SAVE_ERROR, () -> jdbc.update(
            "DELETE FROM academic.degree_change_requests WHERE status = 'DRAFT' AND updated_at < :cutoff",
            Map.of(CUTOFF, timestamp(cutoff))));
    }

    private DegreeChangeRequest request(ResultSet row) throws SQLException {
        UUID id = row.getObject("id", UUID.class);
        return DegreeChangeRequest.restore(
            id,
            new UserId(row.getObject("account_id", UUID.class)),
            new Register(row.getString("register")),
            new DegreeCourseId(row.getObject("origin_id", UUID.class)),
            new Form(new DegreeCourseId(row.getObject("destination_id", UUID.class)),
                row.getString("curriculum"), row.getString("motivation"), row.getString("notes")),
            DegreeChangeStatus.valueOf(row.getString("status")),
            instant(row, "created_at"), instant(row, "updated_at"), instant(row, "submitted_at"), instant(row, "closed_at"),
            evaluation(id, row),
            attachments(id));
    }

    private Evaluation evaluation(UUID request, ResultSet row) throws SQLException {
        Instant at = instant(row, "evaluated_at");
        if (at == null) return null;
        return new Evaluation(new UserId(row.getObject("evaluated_by", UUID.class)), at, row.getString("evaluation_note"),
            row.getObject("entry_year", Integer.class), recognitions(request));
    }

    private List<Recognition> recognitions(UUID request) {
        Map<CourseId, Set<UUID>> exams = new LinkedHashMap<>();
        jdbc.query("SELECT course_id, coalesce(module_result_id, examination_id) AS exam FROM academic.degree_change_recognitions WHERE request_id = :request ORDER BY course_id",
            Map.of(REQUEST, request), row -> {
                exams.computeIfAbsent(new CourseId(row.getObject("course_id", UUID.class)), course -> new HashSet<>())
                    .add(row.getObject("exam", UUID.class));
            });
        return exams.entrySet().stream().map(entry -> new Recognition(entry.getKey(), entry.getValue())).toList();
    }

    private List<Attachment> attachments(UUID request) {
        return jdbc.query("""
            SELECT id, file_name, type, size, uploaded_at FROM academic.degree_change_attachments
            WHERE request_id = :request ORDER BY uploaded_at, id
            """, Map.of(REQUEST, request), (row, n) -> new Attachment(row.getObject("id", UUID.class), row.getString("file_name"),
                AttachmentType.valueOf(row.getString("type")), row.getInt("size"), instant(row, "uploaded_at")));
    }

    private static MapSqlParameterSource parameters(DegreeChangeRequest request) {
        Form form = request.getForm();
        Evaluation evaluation = request.getEvaluation().orElse(null);
        return new MapSqlParameterSource(REQUEST, request.getId())
            .addValue("account", request.getAccount().id())
            .addValue("register", request.getRegister().value())
            .addValue("origin", request.getOrigin().id())
            .addValue("destination", form.destination().id())
            .addValue("curriculum", form.curriculum())
            .addValue("motivation", form.motivation())
            .addValue("notes", form.notes())
            .addValue("status", request.getStatus().name())
            .addValue("createdAt", timestamp(request.getCreatedAt()))
            .addValue("updatedAt", timestamp(request.getUpdatedAt()))
            .addValue("submittedAt", request.getSubmittedAt().map(JdbcDegreeChangeRepository::timestamp).orElse(null))
            .addValue("closedAt", request.getClosedAt().map(JdbcDegreeChangeRepository::timestamp).orElse(null))
            .addValue("evaluatedAt", evaluation == null ? null : timestamp(evaluation.at()))
            .addValue("evaluatedBy", evaluation == null ? null : evaluation.evaluator().id())
            .addValue("evaluationNote", evaluation == null ? null : evaluation.note())
            .addValue("entryYear", evaluation == null ? null : evaluation.entryYear());
    }

    private static Timestamp timestamp(Instant instant) {
        return Timestamp.from(instant);
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        Timestamp value = row.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }
}
