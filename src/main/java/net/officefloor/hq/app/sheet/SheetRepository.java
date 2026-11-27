package net.officefloor.hq.app.sheet;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the sheets: one row per sheet id ever loaded. */
@Repository
public class SheetRepository {

    private final JdbcTemplate jdbc;

    public SheetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Create the sheet if it has never been loaded; a no-op otherwise. */
    public void ensure(String id, String user) {
        jdbc.update("MERGE INTO sheet (id, created_by) KEY (id) "
                + "SELECT ?, ? FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)", id, user, id);
    }
}
