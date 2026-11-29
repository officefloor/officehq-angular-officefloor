package net.officefloor.hq.app.sheet;

import java.sql.Date;
import java.time.LocalDate;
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
                "MERGE INTO sheet s USING (VALUES (CAST(? AS VARCHAR(200)), CAST(? AS VARCHAR(200)), CAST(? AS DATE))) v(id, created_by, today)"
                        + " ON s.id = v.id"
                        + " WHEN NOT MATCHED THEN INSERT (id, created_by, today) VALUES (v.id, v.created_by, v.today)",
                id, user, Date.valueOf(LocalDate.now())) > 0;
    }

    /** The sheet's today: the date every date-dependent decision on the sheet uses. */
    public LocalDate today(String id) {
        return jdbc.queryForObject("SELECT today FROM sheet WHERE id = ?", Date.class, id).toLocalDate();
    }

    /** Changes the sheet's today; returns false when there is no such sheet. */
    public boolean setToday(String id, LocalDate today) {
        return jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), id) > 0;
    }

    /** The number of the sheet's last bulk-settle batch; 0 when there has been none. */
    public int lastBatch(String id) {
        Integer n = jdbc.queryForObject("SELECT last_settle_batch FROM sheet WHERE id = ?", Integer.class, id);
        return n == null ? 0 : n;
    }

    /** Whether the sheet is archived. */
    public boolean archived(String id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT archived FROM sheet WHERE id = ?", Boolean.class, id));
    }

    /** The sheet's today on which it was archived; null while not archived. */
    public LocalDate archivedOn(String id) {
        java.util.List<Date> on = jdbc.queryForList("SELECT archived_on FROM sheet WHERE id = ? AND archived", Date.class, id);
        return on.isEmpty() || on.get(0) == null ? null : on.get(0).toLocalDate();
    }

    /** Archives the sheet; returns false when there is no such sheet or it is archived already. */
    public boolean archive(String id) {
        return jdbc.update("UPDATE sheet SET archived = TRUE, archived_on = today WHERE id = ? AND archived = FALSE", id) > 0;
    }
}
