package net.officefloor.hq.app.columns;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores which people-list columns each user switched off. A user who never chose sees them all. */
@Repository
public class ColumnsRepository {

    /** The people-list columns a user may switch off. */
    public static final List<String> COLUMNS = List.of("claimed", "due-total", "statement-count", "stated-total",
            "statement-date", "overdue-count", "overdue-total", "patrons", "backing", "hold", "retired", "terms",
            "contact", "aliases", "excess");

    private final JdbcTemplate jdbc;

    public ColumnsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The columns the user switched off, in column order. */
    public List<String> hidden(String user) {
        List<String> found = jdbc.queryForList("SELECT hidden FROM user_columns WHERE user_name = ?", String.class, user);
        if (found.isEmpty()) return List.of();
        Set<String> off = Set.of(found.get(0).isEmpty() ? new String[0] : found.get(0).split(","));
        List<String> result = new ArrayList<>();
        for (String c : COLUMNS) if (off.contains(c)) result.add(c);
        return result;
    }

    /** Save the columns the user switched off. */
    public void save(String user, List<String> hidden) {
        jdbc.update("MERGE INTO user_columns (user_name, hidden) KEY (user_name) VALUES (?, ?)", user,
                String.join(",", hidden));
    }
}
