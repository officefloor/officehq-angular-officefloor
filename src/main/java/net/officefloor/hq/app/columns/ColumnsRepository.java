package net.officefloor.hq.app.columns;

import java.util.Arrays;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the people-list columns each user has switched off (none when never chosen). */
@Repository
public class ColumnsRepository {

    private final JdbcTemplate jdbc;

    public ColumnsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The columns the user has switched off; none when never chosen. */
    public List<String> find(String user) {
        List<String> found = jdbc.queryForList("SELECT hidden FROM user_columns WHERE user_name = ?", String.class, user);
        if (found.isEmpty() || found.get(0).isEmpty()) return List.of();
        return Arrays.asList(found.get(0).split(","));
    }

    /** Saves the columns the user has switched off. */
    public void save(String user, List<String> hidden) {
        String text = String.join(",", hidden);
        if (jdbc.update("UPDATE user_columns SET hidden = ? WHERE user_name = ?", text, user) == 0) {
            jdbc.update("INSERT INTO user_columns (user_name, hidden) VALUES (?, ?)", user, text);
        }
    }
}
