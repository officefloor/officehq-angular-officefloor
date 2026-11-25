package net.officefloor.hq.app.sheet;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Persists sheets. A sheet is created (empty) the first time its id is loaded, with its today set
 * to the real date. After that the sheet's today is the only date the sheet uses: read it with
 * {@link #today(String)} — never the real clock — for every date-dependent decision or default.
 */
@Repository
public class SheetStore {

    private final JdbcTemplate jdbc;

    public SheetStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Ensure the sheet exists, creating it empty when it was never loaded before. */
    public synchronized Sheet open(String id, String user) {
        LocalDate today = today(id);
        if (today == null) {
            today = LocalDate.now();
            jdbc.update("INSERT INTO sheet (id, created_by, today) VALUES (?, ?, ?)", id, user,
                    Date.valueOf(today));
        }
        return new Sheet(id, today.toString(), archived(id));
    }

    /** The sheet's today, or null when the sheet was never loaded. */
    public LocalDate today(String id) {
        List<Date> found = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, id);
        return found.isEmpty() ? null : net.officefloor.hq.app.preview.PreviewDate.or(found.get(0).toLocalDate());
    }

    /** Change the sheet's today; null when the sheet was never loaded. */
    public synchronized Sheet setToday(String id, LocalDate today) {
        int n = jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), id);
        return n == 0 ? null : new Sheet(id, today.toString(), archived(id));
    }

    /** Whether the sheet is archived. */
    public boolean archived(String id) {
        List<Boolean> found = jdbc.queryForList("SELECT archived FROM sheet WHERE id = ?", Boolean.class, id);
        return !found.isEmpty() && Boolean.TRUE.equals(found.get(0));
    }

    /** Archive the sheet; false when it was never loaded or is archived already. */
    public synchronized boolean archive(String id) {
        return jdbc.update("UPDATE sheet SET archived = TRUE WHERE id = ? AND archived = FALSE", id) == 1;
    }
}
