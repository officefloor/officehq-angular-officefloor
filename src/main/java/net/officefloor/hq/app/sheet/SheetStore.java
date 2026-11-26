package net.officefloor.hq.app.sheet;

import java.sql.Date;
import java.time.LocalDate;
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
}
