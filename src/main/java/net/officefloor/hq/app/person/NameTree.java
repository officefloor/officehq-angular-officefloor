package net.officefloor.hq.app.person;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Component;

/**
 * The names and aliases used on the other sheets of a sheet's tree: its ancestors (up the parent chain) and its
 * descendants (children naming it as parent, and theirs), among the sheets that exist. Read from the live store.
 * Names and aliases are compared trimmed and lower-cased.
 */
@Component
public class NameTree {

    private final JdbcTemplate jdbc;

    public NameTree(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A name or alias as names are compared: trimmed and lower-cased. */
    public static String key(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    private boolean exists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM PUBLIC.sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    private String parent(String sheetId) {
        return jdbc.query("SELECT setting_value FROM PUBLIC.sheet_setting WHERE sheet_id = ? AND setting_key = 'parent'",
                (rs, n) -> rs.getString(1), sheetId).stream().findFirst().orElse(null);
    }

    private List<String> children(String sheetId) {
        return jdbc.query("SELECT sheet_id FROM PUBLIC.sheet_setting WHERE setting_key = 'parent' AND setting_value = ?",
                (rs, n) -> rs.getString(1), sheetId);
    }

    /** The other sheets of the sheet's tree that exist (never the sheet itself). */
    public Set<String> others(String sheetId) {
        Set<String> seen = new LinkedHashSet<>();
        seen.add(sheetId);
        for (String up = parent(sheetId); up != null && !up.isEmpty() && seen.add(up); up = parent(up)) {
            // collected in seen
        }
        Deque<String> queue = new ArrayDeque<>(children(sheetId));
        while (!queue.isEmpty()) {
            String id = queue.poll();
            if (seen.add(id)) {
                queue.addAll(children(id));
            }
        }
        seen.remove(sheetId);
        seen.removeIf(id -> !exists(id));
        return seen;
    }

    /** Every name and alias (as compared) used on the other sheets of the sheet's tree. */
    public Set<String> usedElsewhere(String sheetId) {
        Set<String> used = new HashSet<>();
        for (String other : others(sheetId)) {
            jdbc.query("SELECT name FROM PUBLIC.person WHERE sheet_id = ?",
                    (RowCallbackHandler) rs -> used.add(key(rs.getString(1))), other);
            jdbc.query("SELECT alias_key FROM PUBLIC.person_alias WHERE sheet_id = ?",
                    (RowCallbackHandler) rs -> used.add(key(rs.getString(1))), other);
        }
        return used;
    }

    /** Whether another sheet of the sheet's tree uses this name or alias. */
    public boolean taken(String sheetId, String name) {
        return usedElsewhere(sheetId).contains(key(name));
    }

    /** Whether the person's name or any alias is used on another sheet of the tree, given what is used there. */
    public static boolean clashing(Person person, Set<String> usedElsewhere) {
        if (usedElsewhere.contains(key(person.name()))) return true;
        for (String alias : person.aliases()) {
            if (usedElsewhere.contains(key(alias))) return true;
        }
        return false;
    }
}
