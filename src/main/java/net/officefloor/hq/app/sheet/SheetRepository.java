package net.officefloor.hq.app.sheet;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the sheets: one row per sheet id ever loaded, with the sheet's today. */
@Repository
public class SheetRepository {

    private final JdbcTemplate jdbc;

    public SheetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Create the sheet if it has never been loaded (its today starts as the real date); a no-op otherwise. */
    public void ensure(String id, String user) {
        jdbc.update("MERGE INTO sheet (id, created_by, today) KEY (id) "
                + "SELECT ?, ?, ? FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)",
                id, user, Date.valueOf(LocalDate.now()), id);
    }

    /**
     * The sheet's today. Every date-dependent decision and every default date in a sheet must use
     * this, never the real clock. Empty when the sheet was never loaded.
     */
    public LocalDate today(String id) {
        List<LocalDate> found = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, n) -> rs.getDate(1).toLocalDate(), id);
        return net.officefloor.hq.app.preview.Preview.apply(found.isEmpty() ? null : found.get(0));
    }

    /** Change the sheet's today; returns whether the sheet exists. */
    public boolean setToday(String id, LocalDate today) {
        return jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), id) > 0;
    }

    /** Whether the sheet is archived (every change refused). False when it was never loaded. */
    public boolean archived(String id) {
        List<Boolean> found = jdbc.query("SELECT archived FROM sheet WHERE id = ?", (rs, n) -> rs.getBoolean(1), id);
        return !found.isEmpty() && found.get(0);
    }

    /** Archive the sheet. */
    public void archive(String id) {
        jdbc.update("UPDATE sheet SET archived = TRUE WHERE id = ?", id);
    }
}
