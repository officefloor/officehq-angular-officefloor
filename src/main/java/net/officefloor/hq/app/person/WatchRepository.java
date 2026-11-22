package net.officefloor.hq.app.person;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Who watches which person, per user, in the order they started watching. */
@Repository
public class WatchRepository {

    private final JdbcTemplate jdbc;

    public WatchRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Start watching; false when the user already watches the person. */
    public boolean watch(long personId, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person_watch WHERE person_id = ? AND user_name = ?",
                Integer.class, personId, user);
        if (n != null && n > 0) return false;
        jdbc.update("INSERT INTO person_watch (person_id, user_name) VALUES (?, ?)", personId, user);
        return true;
    }

    /** Stop watching; false when the user was not watching the person. */
    public boolean unwatch(long personId, String user) {
        return jdbc.update("DELETE FROM person_watch WHERE person_id = ? AND user_name = ?", personId, user) > 0;
    }

    /** The users watching the person, in the order they started watching. */
    public List<String> watchers(long personId) {
        return jdbc.queryForList("SELECT user_name FROM person_watch WHERE person_id = ? ORDER BY id", String.class, personId);
    }

    /** The ids of the people on the sheet the user watches. */
    public List<String> watchedBy(String sheetId, String user) {
        return jdbc.queryForList("SELECT CAST(w.person_id AS VARCHAR) FROM person_watch w JOIN person p ON p.id = w.person_id"
                + " WHERE p.sheet_id = ? AND w.user_name = ? ORDER BY w.person_id", String.class, sheetId, user);
    }
}
