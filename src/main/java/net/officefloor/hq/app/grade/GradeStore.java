package net.officefloor.hq.app.grade;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The grades of each sheet (A, B and C) and which of them are retired. */
@Service
public class GradeStore {

    /** Every grade, in order. */
    public static final List<String> GRADES = List.of("A", "B", "C");

    private final JdbcTemplate jdbc;

    public GradeStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The grades retired on the sheet. */
    public Set<String> retired(String sheetId) {
        return Set.copyOf(jdbc.queryForList("SELECT grade FROM grade_retired WHERE sheet_id = ?", String.class, sheetId));
    }

    public boolean isRetired(String sheetId, String grade) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM grade_retired WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, grade);
        return n != null && n > 0;
    }

    /** Every grade with whether it is retired, in order. */
    public List<Grade> list(String sheetId) {
        Set<String> retired = retired(sheetId);
        List<Grade> out = new ArrayList<>();
        for (String g : GRADES) {
            out.add(new Grade(g, retired.contains(g)));
        }
        return out;
    }

    /** Retire a grade; refused (nothing written) when it is no grade or already retired. */
    public Grade retire(String sheetId, String raw) throws InvalidSheetRequestException {
        String grade = raw == null ? "" : raw.trim().toUpperCase();
        if (!GRADES.contains(grade)) {
            throw new InvalidSheetRequestException("Choose a grade of A, B or C.");
        }
        if (isRetired(sheetId, grade)) {
            throw new InvalidSheetRequestException("Grade " + grade + " is already retired.");
        }
        jdbc.update("INSERT INTO grade_retired (sheet_id, grade) VALUES (?, ?)", sheetId, grade);
        return new Grade(grade, true);
    }

    /** Refuse a retired grade as a choice for a person. */
    public void refuseIfRetired(String sheetId, String grade) throws InvalidSheetRequestException {
        if (grade != null && isRetired(sheetId, grade)) {
            throw new InvalidSheetRequestException("Grade " + grade + " is retired: choose another grade.");
        }
    }

    /** The grade a person added by default is given: the sheet's default grade, or A when that is retired. */
    public String defaultFor(String sheetId, String defaultGrade) {
        String g = defaultGrade == null ? "" : defaultGrade.trim().toUpperCase();
        return isRetired(sheetId, g) ? "A" : defaultGrade;
    }

    public void clear() {
        jdbc.update("DELETE FROM grade_retired");
    }
}
