package net.officefloor.hq.app.sheet;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * The stored sheets. A sheet is created the first time it is loaded, its today starting as the
 * real date; from then on its today is whatever is stored. This is the ONLY place the real clock
 * is read — everything else asks for the sheet's today.
 */
@Service
public class SheetStore {

    private final JdbcTemplate jdbc;

    public SheetStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's today, creating the sheet (today = the real date) if it was never used. */
    public synchronized LocalDate today(String sheetId) {
        List<LocalDate> found = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), sheetId);
        if (!found.isEmpty()) {
            return found.get(0);
        }
        LocalDate today = LocalDate.now();
        jdbc.update("INSERT INTO sheet (id, today) VALUES (?, ?)", sheetId, Date.valueOf(today));
        return today;
    }

    /** The data layer. */
    public JdbcTemplate jdbc() {
        return jdbc;
    }

    /** Whether the sheet exists (has been loaded); never creates it. */
    public synchronized boolean exists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** Change the sheet's today. */
    public synchronized void setToday(String sheetId, LocalDate today) {
        today(sheetId);
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), sheetId);
    }

    /** Whether the sheet is archived (creating the sheet if it was never used). */
    public synchronized boolean archived(String sheetId) {
        today(sheetId);
        Boolean found = jdbc.queryForObject("SELECT archived FROM sheet WHERE id = ?", Boolean.class, sheetId);
        return Boolean.TRUE.equals(found);
    }

    /** Archive the sheet: true when it was not archived before. */
    public synchronized boolean archive(String sheetId) {
        today(sheetId);
        return jdbc.update("UPDATE sheet SET archived = TRUE WHERE id = ? AND archived = FALSE", sheetId) == 1;
    }

    /** The number of the sheet's last settle batch; 0 when there has been none. */
    public synchronized int lastBatch(String sheetId) {
        today(sheetId);
        Integer found = jdbc.queryForObject("SELECT last_batch FROM sheet WHERE id = ?", Integer.class, sheetId);
        return found == null ? 0 : found;
    }

    /** Start the sheet's next settle batch: its number (1, 2, ... per sheet). */
    public synchronized int nextBatch(String sheetId) {
        int next = lastBatch(sheetId) + 1;
        jdbc.update("UPDATE sheet SET last_batch = ? WHERE id = ?", next, sheetId);
        return next;
    }

    /** Remove every sheet (test reset). */
    public synchronized void clear() {
        jdbc.update("DELETE FROM sheet");
    }
}
