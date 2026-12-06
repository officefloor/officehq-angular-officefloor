package net.officefloor.hq.app.grade;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the grades each sheet has (A, B and C, and any added) and which are retired. */
@Repository
public class GradeRepository {

    private final JdbcTemplate jdbc;

    public GradeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The grades every sheet has. */
    public static final List<String> BASE = List.of("A", "B", "C");

    /** The shape of a grade code: one to three capital letters. */
    public static final Pattern CODE = Pattern.compile("[A-Z]{1,3}");

    /** Every grade the sheet has, in order: A, B and C, then those added, by code. */
    public List<String> all(String sheetId) {
        List<String> all = new ArrayList<>(BASE);
        all.addAll(jdbc.queryForList("SELECT grade FROM sheet_grade WHERE sheet_id = ? ORDER BY grade", String.class,
                sheetId == null ? "" : sheetId.trim()));
        return all;
    }

    /** Whether the code is one of the sheet's grades. */
    public boolean isGrade(String sheetId, String grade) {
        if (grade == null) return false;
        if (BASE.contains(grade)) return true;
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_grade WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId == null ? "" : sheetId.trim(), grade);
        return found != null && found > 0;
    }

    /** Adds the grade to the sheet; false (writing nothing) when it is already one of its grades. */
    public boolean add(String sheetId, String grade) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
        if (isGrade(sheetId, grade)) return false;
        jdbc.update("INSERT INTO sheet_grade (sheet_id, grade) VALUES (?, ?)", sheetId, grade);
        return true;
    }

    /** The sheet's retired grades, in grade order (none for a sheet never used). */
    public List<String> retired(String sheetId) {
        return jdbc.queryForList("SELECT grade FROM retired_grade WHERE sheet_id = ? ORDER BY grade", String.class,
                sheetId);
    }

    /** Whether the grade is retired on the sheet. */
    public boolean isRetired(String sheetId, String grade) {
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM retired_grade WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, grade);
        return found != null && found > 0;
    }

    /** Retires the grade; false (writing nothing) when it is already retired. */
    public boolean retire(String sheetId, String grade) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
        if (isRetired(sheetId, grade)) return false;
        jdbc.update("INSERT INTO retired_grade (sheet_id, grade) VALUES (?, ?)", sheetId, grade);
        return true;
    }
}
