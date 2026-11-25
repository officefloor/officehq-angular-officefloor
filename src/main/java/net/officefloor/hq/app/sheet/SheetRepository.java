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
        return today == null ? null : new Sheet(id, today.toString());
    }

    public void setToday(String id, LocalDate today) {
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), id);
    }
}
