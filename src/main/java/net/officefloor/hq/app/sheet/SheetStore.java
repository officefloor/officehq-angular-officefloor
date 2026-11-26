package net.officefloor.hq.app.sheet;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** The store of sheets. A sheet that was never loaded is created empty on first load. */
@Repository
public class SheetStore {

    private final JdbcTemplate jdbc;

    public SheetStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Make sure the sheet exists, creating it empty when it was never loaded before. */
    public synchronized void ensure(String id) {
        jdbc.update("MERGE INTO sheet (id) KEY (id) VALUES (?)", id);
    }
}
