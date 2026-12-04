package net.officefloor.hq.app.columns;

import java.util.Arrays;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The people-list columns each user has switched off, per sheet and per user; none unless chosen. */
@Service
public class ColumnStore {

    /** The columns of the people list a user may switch off, in the order they are offered. */
    public static final List<String> COLUMNS = List.of("claimed", "due-total", "excess", "statement-count",
            "stated-total", "statement-date", "overdue-count", "overdue-total", "patrons", "backing", "hold",
            "retired", "terms", "contact", "aliases");

    private final JdbcTemplate jdbc;

    public ColumnStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The columns the user has switched off on the sheet; none when they never chose. */
    public List<String> hiddenOf(String sheetId, String user) {
        List<String> found = jdbc.queryForList(
                "SELECT hidden FROM user_columns WHERE sheet_id = ? AND user_name = ?", String.class, sheetId, user);
        if (found.isEmpty() || found.get(0).isEmpty()) {
            return List.of();
        }
        return Arrays.asList(found.get(0).split(","));
    }

    /** Save the columns the user has switched off on the sheet. */
    public void save(String sheetId, String user, List<String> hidden) {
        jdbc.update("MERGE INTO user_columns (sheet_id, user_name, hidden) KEY (sheet_id, user_name) VALUES (?, ?, ?)",
                sheetId, user, String.join(",", hidden));
    }

    /** Remove every saved choice (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM user_columns");
    }
}
