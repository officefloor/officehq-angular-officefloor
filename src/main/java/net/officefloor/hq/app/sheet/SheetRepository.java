package net.officefloor.hq.app.sheet;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for sheets. */
@Repository
public class SheetRepository {

    private final JdbcTemplate jdbc;

    public SheetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Creates the sheet if it was never loaded before; returns true when it was created. */
    public boolean openOrCreate(String id, String user) {
        return jdbc.update(
                "MERGE INTO sheet s USING (VALUES (CAST(? AS VARCHAR(200)), CAST(? AS VARCHAR(200)))) v(id, created_by)"
                        + " ON s.id = v.id"
                        + " WHEN NOT MATCHED THEN INSERT (id, created_by) VALUES (v.id, v.created_by)",
                id, user) > 0;
    }
}
