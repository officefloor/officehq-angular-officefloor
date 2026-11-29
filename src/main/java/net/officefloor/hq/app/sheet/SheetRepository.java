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

    /** Whether the sheet was ever loaded. */
    public boolean exists(String id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, id);
        return n != null && n > 0;
    }

    /** The user's locale on the sheet; en unless chosen. */
    public String locale(String id, String user) {
        java.util.List<String> l = jdbc.queryForList("SELECT locale FROM user_locale WHERE sheet_id = ? AND user_name = ?",
                String.class, id, user);
        return l.isEmpty() ? UserLocale.DEFAULT : l.get(0);
    }

    /** Saves the user's locale on the sheet. */
    public void setLocale(String id, String user, String locale) {
        jdbc.update("MERGE INTO user_locale u USING (VALUES (CAST(? AS VARCHAR(200)), CAST(? AS VARCHAR(200)), CAST(? AS VARCHAR(10))))"
                + " v(sheet_id, user_name, locale) ON u.sheet_id = v.sheet_id AND u.user_name = v.user_name"
                + " WHEN MATCHED THEN UPDATE SET locale = v.locale"
                + " WHEN NOT MATCHED THEN INSERT (sheet_id, user_name, locale) VALUES (v.sheet_id, v.user_name, v.locale)",
                id, user, locale);
    }

    /** The people-list columns the user switched off on the sheet; none unless chosen. */
    public java.util.List<String> hiddenColumns(String id, String user) {
        java.util.List<String> l = jdbc.queryForList("SELECT hidden FROM user_columns WHERE sheet_id = ? AND user_name = ?",
                String.class, id, user);
        if (l.isEmpty() || l.get(0).isBlank()) return java.util.List.of();
        return java.util.List.of(l.get(0).trim().split(" +"));
    }

    /** Saves the people-list columns the user switched off on the sheet. */
    public void setHiddenColumns(String id, String user, java.util.List<String> hidden) {
        jdbc.update("MERGE INTO user_columns u USING (VALUES (CAST(? AS VARCHAR(200)), CAST(? AS VARCHAR(200)), CAST(? AS VARCHAR(1000))))"
                + " v(sheet_id, user_name, hidden) ON u.sheet_id = v.sheet_id AND u.user_name = v.user_name"
                + " WHEN MATCHED THEN UPDATE SET hidden = v.hidden"
                + " WHEN NOT MATCHED THEN INSERT (sheet_id, user_name, hidden) VALUES (v.sheet_id, v.user_name, v.hidden)",
                id, user, String.join(" ", hidden));
    }
}
