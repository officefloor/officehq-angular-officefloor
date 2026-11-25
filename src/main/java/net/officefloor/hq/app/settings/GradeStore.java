package net.officefloor.hq.app.settings;

import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists the grades retired on each sheet. */
@Repository
public class GradeStore {

    /** The grades a sheet has, in order. */
    public static final List<String> GRADES = List.of("A", "B", "C");

    /** The grade quick-add and an import fall back to when the default grade is retired. */
    public static final String FALLBACK = "A";

    private final JdbcTemplate jdbc;

    public GradeStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's retired grades. */
    public Set<String> retired(String sheetId) {
        return new java.util.HashSet<>(jdbc.queryForList(
                "SELECT grade FROM sheet_grade_retired WHERE sheet_id = ?", String.class, sheetId));
    }

    /** True when the grade is retired on the sheet. */
    public boolean isRetired(String sheetId, String grade) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_grade_retired WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, grade);
        return n != null && n > 0;
    }

    /** The sheet's grades, in order, each with whether it is retired. */
    public List<Grade> list(String sheetId) {
        Set<String> retired = retired(sheetId);
        return GRADES.stream().map(g -> new Grade(g, retired.contains(g))).toList();
    }

    /** Retire a grade; false when it is already retired on the sheet. */
    public synchronized boolean retire(String sheetId, String grade, String user) {
        if (isRetired(sheetId, grade)) return false;
        jdbc.update("INSERT INTO sheet_grade_retired (sheet_id, grade, retired_by) VALUES (?, ?, ?)", sheetId, grade, user);
        return true;
    }

    /** The default grade to give a new person: {@code grade}, or A when it is retired. */
    public String usable(String sheetId, String grade) {
        return grade != null && isRetired(sheetId, grade.trim()) ? FALLBACK : grade;
    }
}
