package net.officefloor.hq.app.sheet;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the sheets that have been loaded. */
@Repository
public class SheetRepository {

    private final JdbcTemplate jdbc;

    public SheetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Create the sheet if this is the first time its id is loaded. */
    public void ensure(String id, String user) {
        try {
            jdbc.update("INSERT INTO sheet (id, created_by) "
                    + "SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)", id, user, id);
        } catch (DuplicateKeyException alreadyCreated) {
            // another user loaded the same new sheet at the same moment
        }
    }
}
