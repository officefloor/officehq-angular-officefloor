package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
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
        return jdbc.query("SELECT id, created_by, today, archived FROM sheet WHERE id = ?",
                (rs, n) -> new Sheet(rs.getString("id"), rs.getString("created_by"),
                        rs.getObject("today", LocalDate.class), rs.getBoolean("archived")),
                id).stream().findFirst();
    }

    /**
     * Insert the sheet if it does not exist yet (safe when two users load it at once). A new sheet's
     * today starts as the real date — the only place the real clock is read.
     */
    public void createIfAbsent(String id, String user) {
        try {
            jdbc.update("INSERT INTO sheet (id, created_by, today) "
                    + "SELECT ?, ?, ? WHERE NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)",
                    id, user, LocalDate.now(), id);
        } catch (DuplicateKeyException alreadyCreated) {
            // another user created it at the same moment: it exists, which is all that is needed
        }
    }

    /** Set the sheet's today. */
    public void setToday(String id, LocalDate today) {
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", today, id);
    }

    /** The number of the sheet's last settle batch, "" when there has been none. */
    public String lastSettleBatch(String id) {
        Integer n = jdbc.queryForList("SELECT last_settle_batch FROM sheet WHERE id = ?", Integer.class, id)
                .stream().findFirst().orElse(0);
        return n == null || n == 0 ? "" : n.toString();
    }

    /** Archive the sheet; false when it was already archived (nothing written). */
    public boolean archive(String id) {
        return jdbc.update("UPDATE sheet SET archived = TRUE WHERE id = ? AND archived = FALSE", id) == 1;
    }
}
