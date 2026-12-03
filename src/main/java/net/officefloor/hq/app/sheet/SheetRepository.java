package net.officefloor.hq.app.sheet;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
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

    /**
     * Create the sheet if this is the first time its id is loaded. A new sheet's today starts as
     * the real date — the only place the app reads the real clock.
     */
    public void ensure(String id, String user) {
        try {
            jdbc.update("INSERT INTO sheet (id, created_by, today) "
                    + "SELECT ?, ?, ? WHERE NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)",
                    id, user, Date.valueOf(LocalDate.now()), id);
        } catch (DuplicateKeyException alreadyCreated) {
            // another user loaded the same new sheet at the same moment
        }
    }

    /**
     * The sheet's today. Every decision that depends on the date, and every default date, must use
     * this and never the real clock.
     */
    public Optional<LocalDate> today(String id) {
        List<Date> found = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, id);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0).toLocalDate());
    }

    /** Change the sheet's today; false when there is no such sheet. */
    public boolean setToday(String id, LocalDate today) {
        return jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), id) > 0;
    }

    /** The number of the sheet's last bulk settle batch; null when there has been none. */
    public Integer lastBatch(String id) {
        List<Integer> found = jdbc.queryForList("SELECT last_batch FROM sheet WHERE id = ?", Integer.class, id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Whether the sheet is archived: an archived sheet refuses every change. */
    public boolean archived(String id) {
        List<Boolean> found = jdbc.queryForList("SELECT archived FROM sheet WHERE id = ?", Boolean.class, id);
        return !found.isEmpty() && Boolean.TRUE.equals(found.get(0));
    }

    /** Archive the sheet; false when there is no such sheet. */
    public boolean archive(String id) {
        return jdbc.update("UPDATE sheet SET archived = TRUE WHERE id = ?", id) > 0;
    }

    /** Lock the sheet's row until the transaction ends. */
    public void lock(String id) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", String.class, id);
    }
}
