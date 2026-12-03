package net.officefloor.hq.app.grade;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the grades retired on each sheet. */
@Repository
public class GradeRepository {
    /** The built-in grades every sheet has. */
    public static final List<String> GRADES = List.of("A", "B", "C");
    /** The form of a grade's code: one to three capital letters. */
    public static final java.util.regex.Pattern CODE = java.util.regex.Pattern.compile("[A-Z]{1,3}");

    private final JdbcTemplate jdbc;

    public GradeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's grades: A, B and C, then those added to it in the order they were added. */
    public List<String> grades(String sheetId) {
        List<String> all = new java.util.ArrayList<>(GRADES);
        all.addAll(jdbc.queryForList("SELECT grade FROM sheet_grade WHERE sheet_id = ? ORDER BY id", String.class,
                sheetId == null ? "" : sheetId.trim()));
        return all;
    }

    /** Whether the grade (trimmed) is one of the sheet's grades. */
    public boolean isGrade(String sheetId, String grade) {
        return grade != null && grades(sheetId).contains(grade.trim());
    }

    /** Add a grade to the sheet. */
    public void add(String sheetId, String grade) {
        jdbc.update("INSERT INTO sheet_grade (sheet_id, grade) VALUES (?, ?)", sheetId, grade);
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
        return new GradesResponse(grades(sheetId).stream().map(g -> new GradeResponse(g, retired.contains(g))).toList());
    }
}
