package net.officefloor.hq.app.person;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores which users watch which people, in the order they started watching. */
@Repository
public class WatchRepository {

    private final JdbcTemplate jdbc;

    public WatchRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean isWatching(long personId, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person_watch WHERE person_id = ? AND user_name = ?",
                Integer.class, personId, user);
        return n != null && n > 0;
    }

    /** Starts the user watching the person; false when they already were. */
    public boolean watch(String sheetId, long personId, String user) {
        if (isWatching(personId, user)) return false;
        jdbc.update("INSERT INTO person_watch (sheet_id, person_id, user_name) VALUES (?, ?, ?)", sheetId, personId, user);
        return true;
    }

    /** Stops the user watching the person; false when they were not. */
    public boolean unwatch(long personId, String user) {
        return jdbc.update("DELETE FROM person_watch WHERE person_id = ? AND user_name = ?", personId, user) > 0;
    }

    /** The users watching the person, in the order they started watching. */
    public List<String> watchers(long personId) {
        return jdbc.queryForList("SELECT user_name FROM person_watch WHERE person_id = ? ORDER BY id", String.class,
                personId);
    }

    /** The ids of the people on the sheet the user watches. */
    public Set<Long> watchedBy(String sheetId, String user) {
        return new HashSet<>(jdbc.queryForList("SELECT person_id FROM person_watch WHERE sheet_id = ? AND user_name = ?",
                Long.class, sheetId, user));
    }

    /** Every watch on the sheet: by user, the ids of the people they watch. */
    public java.util.Map<String, Set<Long>> watchesBySheet(String sheetId) {
        java.util.Map<String, Set<Long>> out = new java.util.TreeMap<>();
        jdbc.query("SELECT user_name, person_id FROM person_watch WHERE sheet_id = ?",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out
                        .computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getLong(2)),
                sheetId);
        return out;
    }
}
