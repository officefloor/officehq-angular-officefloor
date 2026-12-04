package net.officefloor.hq.app.grade;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The grades of each sheet (A, B and C, then any added to it) and which of them are retired. */
@Service
public class GradeStore {

    /** The grades every sheet has, in order. */
    public static final List<String> GRADES = List.of("A", "B", "C");

    /** The form of a grade code: one to three capital letters. */
    private static final java.util.regex.Pattern CODE = java.util.regex.Pattern.compile("[A-Z]{1,3}");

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

    /** Every grade of the sheet, in order: A, B and C, then those added, in the order added. */
    public List<String> codes(String sheetId) {
        List<String> out = new ArrayList<>(GRADES);
        out.addAll(jdbc.queryForList("SELECT grade FROM grade_added WHERE sheet_id = ? ORDER BY seq", String.class,
                sheetId));
        return out;
    }

    /** Whether the grade is one of the sheet's. */
    public boolean exists(String sheetId, String grade) {
        if (GRADES.contains(grade)) {
            return true;
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM grade_added WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, grade);
        return n != null && n > 0;
    }

    /** Refuse, writing nothing, a grade that is not one of the sheet's. */
    public void refuseUnknown(String sheetId, String grade) throws InvalidSheetRequestException {
        if (grade == null || !exists(sheetId, grade)) {
            throw new InvalidSheetRequestException("Choose one of the sheet's grades.");
        }
    }

    /**
     * Add a grade: one to three capital letters (surrounding spaces dropped) not yet a grade of the sheet;
     * anything else is refused, writing nothing.
     */
    public Grade add(String sheetId, String raw) throws InvalidSheetRequestException {
        String grade = raw == null ? "" : raw.trim();
        if (!CODE.matcher(grade).matches()) {
            throw new InvalidSheetRequestException("Enter a grade of one to three capital letters.");
        }
        if (exists(sheetId, grade)) {
            throw new InvalidSheetRequestException("Grade " + grade + " already exists.");
        }
        jdbc.update("INSERT INTO grade_added (sheet_id, grade) VALUES (?, ?)", sheetId, grade);
        return new Grade(grade, false);
    }

    /** Every grade with whether it is retired, in order. */
    public List<Grade> list(String sheetId) {
        Set<String> retired = retired(sheetId);
        List<Grade> out = new ArrayList<>();
        for (String g : codes(sheetId)) {
            out.add(new Grade(g, retired.contains(g)));
        }
        return out;
    }

    /** Retire a grade; refused (nothing written) when it is no grade or already retired. */
    public Grade retire(String sheetId, String raw) throws InvalidSheetRequestException {
        String grade = raw == null ? "" : raw.trim().toUpperCase();
        if (!exists(sheetId, grade)) {
            throw new InvalidSheetRequestException("Choose one of the sheet's grades.");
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
        jdbc.update("DELETE FROM grade_added");
    }
}
