package net.officefloor.hq.app.person;

import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Which users watch which people, per sheet and per user, kept in the order they started watching. */
@Service
public class WatchStore {

    private final JdbcTemplate jdbc;

    public WatchStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Whether the user watches the person. */
    public boolean watches(String sheetId, long personId, String user) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_watch WHERE sheet_id = ? AND person_id = ? AND user_name = ?",
                Integer.class, sheetId, personId, user);
        return n != null && n > 0;
    }

    /** Start the user watching the person; false when they already were. */
    public boolean watch(String sheetId, long personId, String user) {
        try {
            int n = jdbc.update("INSERT INTO person_watch (sheet_id, person_id, user_name) SELECT ?, ?, ? FROM DUAL"
                    + " WHERE NOT EXISTS (SELECT 1 FROM person_watch WHERE sheet_id = ? AND person_id = ?"
                    + " AND user_name = ?)", sheetId, personId, user, sheetId, personId, user);
            return n > 0;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    /** Stop the user watching the person; false when they were not. */
    public boolean unwatch(String sheetId, long personId, String user) {
        return jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ? AND user_name = ?",
                sheetId, personId, user) > 0;
    }

    /** The ids of the people on the sheet the user watches. */
    public List<Long> watchedBy(String sheetId, String user) {
        return jdbc.queryForList("SELECT person_id FROM person_watch WHERE sheet_id = ? AND user_name = ?"
                + " ORDER BY person_id", Long.class, sheetId, user);
    }

    /** The users watching the person, in the order they started watching. */
    public List<String> watchers(String sheetId, long personId) {
        return jdbc.queryForList("SELECT user_name FROM person_watch WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY id", String.class, sheetId, personId);
    }

    /** Remove every watch (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM person_watch");
    }
}
