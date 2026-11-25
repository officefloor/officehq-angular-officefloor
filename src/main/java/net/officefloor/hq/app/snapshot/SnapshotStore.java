package net.officefloor.hq.app.snapshot;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** The snapshot lines of the people on a sheet, one per SNAPSHOT written for them. */
@Repository
public class SnapshotStore {
    private final JdbcTemplate jdbc;

    public SnapshotStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Record a person's due-total on the day being left. */
    public void add(String sheetId, long personId, LocalDate day, String dueTotal, String user) {
        jdbc.update("INSERT INTO person_snapshot (sheet_id, person_id, snapshot_day, due_total, created_by) VALUES (?, ?, ?, ?, ?)",
                sheetId, personId, java.sql.Date.valueOf(day), dueTotal, user);
    }

    /** The sheet's snapshot lines, oldest first; with {@code before} set, only those of days before it. */
    public List<PersonSnapshot> list(String sheetId, LocalDate before) {
        String sql = "SELECT person_id, snapshot_day, due_total FROM person_snapshot WHERE sheet_id = ?"
                + (before == null ? "" : " AND snapshot_day < ?") + " ORDER BY id";
        Object[] args = before == null ? new Object[] { sheetId } : new Object[] { sheetId, java.sql.Date.valueOf(before) };
        return jdbc.query(sql, (rs, i) -> new PersonSnapshot(rs.getLong("person_id"),
                rs.getDate("snapshot_day").toLocalDate().toString(), rs.getString("due_total")), args);
    }

    /** Drop the person's snapshot lines (they leave the sheet). */
    public void drop(String sheetId, long personId) {
        jdbc.update("DELETE FROM person_snapshot WHERE sheet_id = ? AND person_id = ?", sheetId, personId);
    }
}
