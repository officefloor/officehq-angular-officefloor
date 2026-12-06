package net.officefloor.hq.app.grade;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the grades retired on each sheet. */
@Repository
public class GradeRepository {

    private final JdbcTemplate jdbc;

    public GradeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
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
