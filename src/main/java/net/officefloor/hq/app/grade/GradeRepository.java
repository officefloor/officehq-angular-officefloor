package net.officefloor.hq.app.grade;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's added and retired grades. */
@Repository
public class GradeRepository {

    /** The grades every sheet has. */
    public static final List<String> GRADES = List.of("A", "B", "C");

    private final JdbcTemplate jdbc;

    public GradeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's grades: A, B and C, then those added, in the order they were added. */
    public List<String> all(String sheetId) {
        List<String> out = new java.util.ArrayList<>(GRADES);
        out.addAll(jdbc.queryForList("SELECT grade FROM grade WHERE sheet_id = ? ORDER BY id", String.class, sheetId));
        return out;
    }

    /** Add a grade to the sheet. */
    public void add(String sheetId, String grade) {
        jdbc.update("INSERT INTO grade (sheet_id, grade) VALUES (?, ?)", sheetId, grade);
    }

    /** The sheet's retired grades, in grade order. */
    public List<String> retired(String sheetId) {
        return jdbc.queryForList("SELECT grade FROM grade_retired WHERE sheet_id = ? ORDER BY grade", String.class, sheetId);
    }

    public boolean isRetired(String sheetId, String grade) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM grade_retired WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, grade);
        return n != null && n > 0;
    }

    public void retire(String sheetId, String grade) {
        jdbc.update("INSERT INTO grade_retired (sheet_id, grade) VALUES (?, ?)", sheetId, grade);
    }

    /** Refuses choosing a retired grade for a person. */
    public void requireChoosable(String sheetId, String grade) throws InvalidSheetException {
        if (grade != null && isRetired(sheetId, grade))
            throw new InvalidSheetException("Grade " + grade + " is retired; choose another grade.");
    }

    /** The grade a new person takes when none is given: the default grade, else A when it is retired. */
    public String defaultFor(String sheetId, String defaultGrade) {
        return defaultGrade != null && isRetired(sheetId, defaultGrade) ? "A" : defaultGrade;
    }
}
