package net.officefloor.hq.app.settings;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists the grades added to and retired on each sheet. */
@Repository
public class GradeStore {

    /** The grades every sheet has, in order; a sheet's added grades follow them. */
    public static final List<String> GRADES = List.of("A", "B", "C");

    /** The form of a grade code: one to three capital letters. */
    public static final Pattern CODE = Pattern.compile("[A-Z]{1,3}");

    /** The grade quick-add and an import fall back to when the default grade is retired. */
    public static final String FALLBACK = "A";

    private final JdbcTemplate jdbc;

    public GradeStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's grade codes: A, B and C, then those added on the sheet in the order they were added. */
    public List<String> codes(String sheetId) {
        List<String> out = new ArrayList<>(GRADES);
        out.addAll(jdbc.queryForList("SELECT grade FROM sheet_grade WHERE sheet_id = ? ORDER BY id", String.class, sheetId));
        return out;
    }

    /** True when the grade is one of the sheet's grades. */
    public boolean exists(String sheetId, String grade) {
        if (grade == null) return false;
        if (GRADES.contains(grade)) return true;
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_grade WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, grade);
        return n != null && n > 0;
    }

    /** Add a grade to the sheet; false when it is already one of the sheet's grades. */
    public synchronized boolean add(String sheetId, String grade, String user) {
        if (exists(sheetId, grade)) return false;
        jdbc.update("INSERT INTO sheet_grade (sheet_id, grade, added_by) VALUES (?, ?, ?)", sheetId, grade, user);
        return true;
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
        return codes(sheetId).stream().map(g -> new Grade(g, retired.contains(g))).toList();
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
