package net.officefloor.hq.app.grade;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the grades retired on each sheet. */
@Repository
public class GradeRepository {
    /** Every grade a person may hold. */
    public static final List<String> GRADES = List.of("A", "B", "C");

    private final JdbcTemplate jdbc;

    public GradeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's retired grades. */
    public Set<String> retired(String sheetId) {
        return new TreeSet<>(jdbc.queryForList("SELECT grade FROM retired_grade WHERE sheet_id = ?", String.class,
                sheetId));
    }

    /** Whether the grade is retired on the sheet. */
    public boolean isRetired(String sheetId, String grade) {
        return grade != null && retired(sheetId).contains(grade.trim());
    }

    /** Retire the grade on the sheet. */
    public void retire(String sheetId, String grade) {
        jdbc.update("INSERT INTO retired_grade (sheet_id, grade) VALUES (?, ?)", sheetId, grade);
    }

    /** The message refusing a choice of a retired grade. */
    public static String refusal(String grade) {
        return "The grade " + grade + " is retired and cannot be chosen.";
    }

    /** The grades, each with whether it is retired on the sheet. */
    public GradesResponse list(String sheetId) {
        Set<String> retired = retired(sheetId);
        return new GradesResponse(GRADES.stream().map(g -> new GradeResponse(g, retired.contains(g))).toList());
    }
}
