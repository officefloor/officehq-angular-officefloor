package net.officefloor.hq.app.sheet;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** The store of sheets. A sheet that was never loaded is created empty on first load. */
@Repository
public class SheetStore {

    private final JdbcTemplate jdbc;

    public SheetStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Make sure the sheet exists, creating it empty (today = the real date) when never loaded. */
    public synchronized void ensure(String id) {
        jdbc.update("INSERT INTO sheet (id, today) SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)",
                id, Date.valueOf(LocalDate.now()), id);
    }

    /** The sheet's today: the date every date decision and default date in the sheet uses. */
    public LocalDate today(String id) {
        return jdbc.queryForObject("SELECT today FROM sheet WHERE id = ?", Date.class, id).toLocalDate();
    }

    /** Change the sheet's today. */
    public synchronized void setToday(String id, LocalDate today) {
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), id);
    }

    /** The sheet's people, in the order they were added. */
    public List<PersonResponse> people(String id) {
        return jdbc.query("SELECT id, name, grade FROM person WHERE sheet_id = ? ORDER BY id",
                (rs, n) -> new PersonResponse(rs.getLong("id"), rs.getString("name"), rs.getString("grade")), id);
    }

    /** Whether another person on the sheet (not {@code exceptId}) has this name, ignoring case. */
    private boolean nameTaken(String id, String name, long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND LOWER(TRIM(name)) = LOWER(?) AND id <> ?",
                Integer.class, id, name.strip(), exceptId);
        return n != null && n > 0;
    }

    /** Add a person to the sheet; refused when the name is already in use on the sheet. */
    public synchronized void addPerson(String id, String name, String grade) throws InvalidSheetException {
        if (nameTaken(id, name, -1)) {
            throw new InvalidSheetException("The name is already in use on this sheet.");
        }
        jdbc.update("INSERT INTO person (sheet_id, name, grade) VALUES (?, ?, ?)", id, name, grade);
    }

    /**
     * Change a person on the sheet; false when the sheet has no such person. Refused when another
     * person on the sheet already has the name.
     */
    public synchronized boolean updatePerson(String id, long personId, String name, String grade)
            throws InvalidSheetException {
        if (nameTaken(id, name, personId)) {
            throw new InvalidSheetException("The name is already in use on this sheet.");
        }
        return jdbc.update("UPDATE person SET name = ?, grade = ? WHERE id = ? AND sheet_id = ?",
                name, grade, personId, id) == 1;
    }
}
