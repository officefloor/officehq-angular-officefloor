package net.officefloor.hq.app.sheet;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the sheets that have been loaded. */
@Repository
public class SheetRepository {

    private final JdbcTemplate jdbc;

    public SheetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Ensure the sheet exists, creating it empty when it was never loaded before. */
    public void ensure(String id) {
        jdbc.update("MERGE INTO sheet (id) KEY (id) VALUES (?)", id);
    }
}
