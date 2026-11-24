package net.officefloor.hq.app.person;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists which users watch which people on each sheet, in the order they started watching. */
@Repository
public class WatchStore {

    private final JdbcTemplate jdbc;

    public WatchStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The ids of the people on the sheet the user watches. */
    public List<Long> watchedBy(String sheetId, String user) {
        return jdbc.queryForList("SELECT person_id FROM person_watch WHERE sheet_id = ? AND user_name = ? ORDER BY id",
                Long.class, sheetId, user);
    }

    /** Every user's watched people on the sheet: user name to person ids, in the order watched. */
    public java.util.Map<String, List<Long>> all(String sheetId) {
        java.util.Map<String, List<Long>> out = new java.util.TreeMap<>();
        jdbc.query("SELECT user_name, person_id FROM person_watch WHERE sheet_id = ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out
                        .computeIfAbsent(rs.getString("user_name"), k -> new java.util.ArrayList<>())
                        .add(rs.getLong("person_id")), sheetId);
        return out;
    }

    /** Start watching; false when the user already watches the person. */
    public boolean watch(String sheetId, long personId, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person_watch WHERE sheet_id = ? AND person_id = ?"
                + " AND user_name = ?", Integer.class, sheetId, personId, user);
        if (n != null && n > 0) return false;
        jdbc.update("INSERT INTO person_watch (sheet_id, person_id, user_name) VALUES (?, ?, ?)",
                sheetId, personId, user);
        return true;
    }

    /** Stop watching; false when the user did not watch the person. */
    public boolean unwatch(String sheetId, long personId, String user) {
        return jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ? AND user_name = ?",
                sheetId, personId, user) > 0;
    }
}
