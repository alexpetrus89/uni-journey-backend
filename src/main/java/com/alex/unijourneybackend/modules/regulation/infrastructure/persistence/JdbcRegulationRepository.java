package com.alex.unijourneybackend.modules.regulation.infrastructure.persistence;

import java.time.MonthDay;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.regulation.application.port.out.RegulationRepositoryPort;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.VersionedRegulation;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

/** Plain SQL: a few rows, one for each regulation. */
@Repository
@Transactional(readOnly = true)
public class JdbcRegulationRepository implements RegulationRepositoryPort {

    private static final String FIND_ERROR = "Database error while reading the regulations.";
    private static final String SAVE_ERROR = "Database error while changing the regulations.";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");
    private static final RowMapper<VersionedRegulation> REGULATION = (row, index) -> new VersionedRegulation(
        new Regulation(
            new AcademicYear(row.getInt("first_year")),
            MonthDay.parse(row.getString("first_semester_end"), DAY),
            MonthDay.parse(row.getString("second_semester_end"), DAY),
            row.getInt("second_year_entry_cfu"),
            row.getInt("third_year_entry_cfu"),
            row.getInt("year_cfu_tolerance"),
            row.getInt("bachelor_free_choice_cfu"),
            row.getInt("master_free_choice_cfu"),
            row.getInt("bachelor_max_exams"),
            row.getInt("master_max_exams"),
            row.getInt("single_cycle_free_choice_cfu"),
            row.getInt("single_cycle_max_exams"),
            row.getBoolean("internship_required"),
            row.getInt("module_validity_years")),
        row.getLong("version"));

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcRegulationRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<VersionedRegulation> findAll() {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query("SELECT * FROM academic.regulations ORDER BY first_year DESC", REGULATION));
    }

    @Override
    @Transactional
    public boolean add(Regulation regulation) {
        return DataAccessGuard.call(SAVE_ERROR, () -> jdbc.update("""
            INSERT INTO academic.regulations (first_year, first_semester_end, second_semester_end, second_year_entry_cfu, third_year_entry_cfu,
                year_cfu_tolerance, bachelor_free_choice_cfu, master_free_choice_cfu, bachelor_max_exams, master_max_exams,
                single_cycle_free_choice_cfu, single_cycle_max_exams, internship_required, module_validity_years)
            VALUES (:firstYear, :firstSemesterEnd, :secondSemesterEnd, :secondYearEntryCfu, :thirdYearEntryCfu,
                :yearCfuTolerance, :bachelorFreeChoiceCfu, :masterFreeChoiceCfu, :bachelorMaxExams, :masterMaxExams,
                :singleCycleFreeChoiceCfu, :singleCycleMaxExams, :internshipRequired, :moduleValidityYears)
            ON CONFLICT (first_year) DO NOTHING
            """, parameters(regulation))) == 1;
    }

    @Override
    @Transactional
    public void update(Regulation regulation, long version) {
        int updated = DataAccessGuard.call(SAVE_ERROR, () -> jdbc.update("""
            UPDATE academic.regulations
            SET first_semester_end = :firstSemesterEnd, second_semester_end = :secondSemesterEnd,
                second_year_entry_cfu = :secondYearEntryCfu, third_year_entry_cfu = :thirdYearEntryCfu, year_cfu_tolerance = :yearCfuTolerance,
                bachelor_free_choice_cfu = :bachelorFreeChoiceCfu, master_free_choice_cfu = :masterFreeChoiceCfu,
                bachelor_max_exams = :bachelorMaxExams, master_max_exams = :masterMaxExams,
                single_cycle_free_choice_cfu = :singleCycleFreeChoiceCfu, single_cycle_max_exams = :singleCycleMaxExams,
                internship_required = :internshipRequired, module_validity_years = :moduleValidityYears, version = version + 1
            WHERE first_year = :firstYear AND version = :version
            """, parameters(regulation).addValue("version", version)));
        if (updated == 0) throw new ConcurrentUpdateException(null);
    }

    @Override
    @Transactional
    public void delete(AcademicYear firstYear) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update(
            "DELETE FROM academic.regulations WHERE first_year = :year", Map.of("year", firstYear.startYear())));
    }

    private static MapSqlParameterSource parameters(Regulation regulation) {
        return new MapSqlParameterSource()
            .addValue("firstYear", regulation.firstYear().startYear())
            .addValue("firstSemesterEnd", DAY.format(regulation.firstSemesterEnd()))
            .addValue("secondSemesterEnd", DAY.format(regulation.secondSemesterEnd()))
            .addValue("secondYearEntryCfu", regulation.secondYearEntryCfu())
            .addValue("thirdYearEntryCfu", regulation.thirdYearEntryCfu())
            .addValue("yearCfuTolerance", regulation.yearCfuTolerance())
            .addValue("bachelorFreeChoiceCfu", regulation.bachelorFreeChoiceCfu())
            .addValue("masterFreeChoiceCfu", regulation.masterFreeChoiceCfu())
            .addValue("bachelorMaxExams", regulation.bachelorMaxExams())
            .addValue("masterMaxExams", regulation.masterMaxExams())
            .addValue("singleCycleFreeChoiceCfu", regulation.singleCycleFreeChoiceCfu())
            .addValue("singleCycleMaxExams", regulation.singleCycleMaxExams())
            .addValue("internshipRequired", regulation.internshipRequired())
            .addValue("moduleValidityYears", regulation.moduleValidityYears());
    }
}
