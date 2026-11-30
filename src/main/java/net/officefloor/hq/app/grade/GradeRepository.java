package net.officefloor.hq.app.grade;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for a sheet's grades: those added to it and those retired. */
@Repository
public class GradeRepository {

    /** The grades every sheet has; a sheet may add more. */
    public static final List<String> GRADES = List.of("A", "B", "C");

    /** The form of a grade's code: one to three capital letters. */
    public static final java.util.regex.Pattern CODE = java.util.regex.Pattern.compile("[A-Z]{1,3}");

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

    /** The sheet's grades: A, B and C, then those added to it, in the order they were added. */
    public static List<String> grades(JdbcTemplate jdbc, String sheetId) {
        List<String> out = new ArrayList<>(GRADES);
        out.addAll(jdbc.queryForList("SELECT grade FROM grade WHERE sheet_id = ? ORDER BY position", String.class, sheetId));
        return out;
    }

    /** Whether the grade is one of the sheet's grades. */
    public static boolean exists(JdbcTemplate jdbc, String sheetId, String grade) {
        if (GRADES.contains(grade)) return true;
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM grade WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, grade);
        return n != null && n > 0;
    }

    public List<String> grades(String sheetId) {
        return grades(jdbc, sheetId);
    }

    public boolean exists(String sheetId, String grade) {
        return exists(jdbc, sheetId, grade);
    }

    /** Adds the grade to the sheet, after the grades it has, made on the sheet's today. */
    public void add(String sheetId, String grade, String by) {
        jdbc.update("INSERT INTO grade (sheet_id, grade, position, added_by, added_on)"
                + " SELECT ?, ?, (SELECT COALESCE(MAX(position), 0) + 1 FROM grade WHERE sheet_id = ?), ?, today"
                + " FROM sheet WHERE id = ?", sheetId, grade, sheetId, by, sheetId);
    }

    /** Each grade and whether it is retired on the sheet. */
    public List<GradeResponse> list(String sheetId) {
        Set<String> retired = retired(sheetId);
        return grades(sheetId).stream().map(g -> new GradeResponse(g, retired.contains(g))).toList();
    }
}
