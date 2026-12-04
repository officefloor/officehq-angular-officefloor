package net.officefloor.hq.app.sheet;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the sheets. */
@Repository
public class SheetRepository {

    private final JdbcTemplate jdbc;

    public SheetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet with this id, created empty when it was never loaded before. */
    public Sheet loadOrCreate(String id, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) {
            jdbc.update("MERGE INTO sheet (id, created_by) KEY (id) VALUES (?, ?)", id, user);
        }
        return new Sheet(id);
    }
}
