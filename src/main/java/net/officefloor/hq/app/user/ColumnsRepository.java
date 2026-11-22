package net.officefloor.hq.app.user;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** The people-list columns each user has switched off, kept per user name. */
@Repository
public class ColumnsRepository {

    /** The people-list columns a user may switch off. */
    public static final List<String> COLUMNS = List.of("claimed", "due-total", "statement-count", "stated-total",
            "statement-date", "overdue-count", "overdue-total", "patrons", "backing", "excess", "hold", "retired",
            "terms", "contact", "aliases");
    public static final Set<String> KEYS = Set.copyOf(COLUMNS);

    private final JdbcTemplate jdbc;

    public ColumnsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The user's hidden columns, in the list's order; none when nothing was chosen. */
    public List<String> hiddenOf(String user) {
        List<String> found = jdbc.queryForList("SELECT column_key FROM user_column_hidden WHERE user_name = ?",
                String.class, user);
        return COLUMNS.stream().filter(found::contains).toList();
    }

    public void setHidden(String user, Collection<String> hidden) {
        jdbc.update("DELETE FROM user_column_hidden WHERE user_name = ?", user);
        for (String key : hidden) {
            jdbc.update("INSERT INTO user_column_hidden (user_name, column_key) VALUES (?, ?)", user, key);
        }
    }
}
