package net.officefloor.hq.app.grade;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for the grades retired on a sheet. */
@Repository
public class GradeRepository {

    /** The grades a person may have. */
    public static final List<String> GRADES = List.of("A", "B", "C");

    private final JdbcTemplate jdbc;

    public GradeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** The grades retired on the sheet. */
    public Set<String> retired(String sheetId) {
        return new HashSet<>(jdbc.queryForList("SELECT grade FROM grade_retired WHERE sheet_id = ?", String.class, sheetId));
    }

    public boolean isRetired(String sheetId, String grade) {
        return isRetired(jdbc, sheetId, grade);
    }

    /** Whether the grade is retired on the sheet. */
    public static boolean isRetired(JdbcTemplate jdbc, String sheetId, String grade) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM grade_retired WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, grade);
        return n != null && n > 0;
    }

    /** Retires the grade, made on the sheet's today. */
    public void retire(String sheetId, String grade, String by) {
        jdbc.update("INSERT INTO grade_retired (sheet_id, grade, retired_by, retired_on)"
                + " SELECT ?, ?, ?, today FROM sheet WHERE id = ?", sheetId, grade, by, sheetId);
    }

    /** Each grade and whether it is retired on the sheet. */
    public List<GradeResponse> list(String sheetId) {
        Set<String> retired = retired(sheetId);
        return GRADES.stream().map(g -> new GradeResponse(g, retired.contains(g))).toList();
    }
}
