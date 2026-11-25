package net.officefloor.hq.app.sheet;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the sheets that have been loaded. */
@Repository
public class SheetRepository {

    private final JdbcTemplate jdbc;

    public SheetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Ensure the sheet exists, creating it empty (today = the real date) when never loaded before. */
    public void ensure(String id) {
        jdbc.update("INSERT INTO sheet (id, today) SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)",
                id, Date.valueOf(LocalDate.now()), id);
    }

    /** The sheet's today, or null when the sheet does not exist. */
    public LocalDate today(String id) {
        List<Date> dates = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, id);
        return dates.isEmpty() ? null : dates.get(0).toLocalDate();
    }

    /** Load the sheet as stored, or null when it does not exist. */
    public Sheet find(String id) {
        LocalDate today = today(id);
        return today == null ? null : new Sheet(id, today.toString(), people(id));
    }

    public void setToday(String id, LocalDate today) {
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), id);
    }

    /** The people of the sheet in the order they were added. */
    public List<Person> people(String sheetId) {
        return jdbc.query("SELECT id, name, grade FROM person WHERE sheet_id = ? ORDER BY id",
                (rs, n) -> new Person(rs.getLong("id"), rs.getString("name"), rs.getString("grade")), sheetId);
    }

    /** Whether another person of the sheet (not {@code exceptId}) already has this name, ignoring case. */
    public boolean nameInUse(String sheetId, String name, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(?) AND (? IS NULL OR id <> ?)",
                Integer.class, sheetId, name, exceptId, exceptId);
        return n != null && n > 0;
    }

    public void addPerson(String sheetId, String name, String grade) {
        jdbc.update("INSERT INTO person (sheet_id, name, grade) VALUES (?, ?, ?)", sheetId, name, grade);
    }

    /** Change a person of the sheet; false when the sheet has no such person. */
    public boolean updatePerson(String sheetId, long personId, String name, String grade) {
        return jdbc.update("UPDATE person SET name = ?, grade = ? WHERE id = ? AND sheet_id = ?",
                name, grade, personId, sheetId) == 1;
    }
}
