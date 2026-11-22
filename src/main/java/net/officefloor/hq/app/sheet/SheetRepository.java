package net.officefloor.hq.app.sheet;

import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for sheets. */
@Repository
public class SheetRepository {

    private final JdbcTemplate jdbc;

    public SheetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Sheet> find(String id) {
        return jdbc.query("SELECT id, created_by FROM sheet WHERE id = ?",
                (rs, n) -> new Sheet(rs.getString("id"), rs.getString("created_by")), id).stream().findFirst();
    }

    /** Insert the sheet if it does not exist yet (safe when two users load it at once). */
    public void createIfAbsent(String id, String user) {
        try {
            jdbc.update("INSERT INTO sheet (id, created_by) "
                    + "SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)", id, user, id);
        } catch (DuplicateKeyException alreadyCreated) {
            // another user created it at the same moment: it exists, which is all that is needed
        }
    }
}
