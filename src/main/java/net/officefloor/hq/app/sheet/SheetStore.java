package net.officefloor.hq.app.sheet;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists sheets. A sheet is created (empty) the first time its id is loaded. */
@Repository
public class SheetStore {

    private final JdbcTemplate jdbc;

    public SheetStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Ensure the sheet exists, creating it empty when it was never loaded before. */
    public synchronized Sheet open(String id, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) {
            jdbc.update("INSERT INTO sheet (id, created_by) VALUES (?, ?)", id, user);
        }
        return new Sheet(id);
    }
}
