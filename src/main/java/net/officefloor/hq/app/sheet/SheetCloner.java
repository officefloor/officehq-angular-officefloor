package net.officefloor.hq.app.sheet;

import java.sql.PreparedStatement;
import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/**
 * Copies every row a sheet holds to a new, never used sheet id. The tables are found from the schema (every table
 * with a {@code sheet_id} column), so a table added later is copied without change here; the rows that point at a
 * person, a claim, a period or a pool are pointed at the clone's own copies.
 *
 * <p>Not copied: the statements (and the figures they bound), the people's snapshot lines, what the sheet kept of its earlier todays, its
 * numbering counters (the clone numbers its claims afresh), watches, delegations and its parent. Periods arrive open.
 */
@Repository
public class SheetCloner {

    /** Tables never copied to a clone. */
    private static final Set<String> NOT_COPIED = Set.of("SHEET", "SHEET_HISTORY", "SHEET_SNAPSHOT",
            "PERSON_STATEMENT", "PERSON_SNAPSHOT", "CLAIM_SEQUENCE", "PERSON_WATCH", "SHEET_DELEGATION");

    /** Tables copied first (the ones others point at), in this order; the rest follow. */
    private static final List<String> PARENTS_FIRST = List.of("PERSON", "PERIOD", "POOL", "CLAIM");

    /** The columns that point at a copied row, by the table of the row they point at. */
    private static final Map<String, String> POINTS_AT = Map.of("PERSON_ID", "PERSON", "PATRON_ID", "PERSON",
            "CLAIM_ID", "CLAIM", "PERIOD_ID", "PERIOD", "POOL_ID", "POOL", "MEMBER_POOL_ID", "POOL");

    /** The sheet's own columns that a clone does not take: its identity, who made it, its counter, archived. */
    private static final Set<String> SHEET_NOT_COPIED = Set.of("ID", "CREATED_BY", "LAST_CLAIM_NUMBER", "ARCHIVED");

    /** Columns set afresh on the clone's copy of a row, by table. */
    private static final Map<String, Map<String, Object>> RESET = Map.of(
            "PERSON", resets("STATEMENT_COUNT", 0, "STATED_TOTAL", null, "STATEMENT_DATE", null, "VERSION", 0),
            "PERIOD", resets("CLOSED", false, "CLOSED_TOTAL", null, "SOFT_CLOSED", false),
            "CLAIM", resets("STATED", false, "STATED_DUE", null, "LOCKED_BY", null));

    private final JdbcTemplate jdbc;

    public SheetCloner(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Map<String, Object> resets(Object... pairs) {
        Map<String, Object> out = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            out.put((String) pairs[i], pairs[i + 1]);
        }
        return out;
    }

    /** A claim of the clone that carries a number: its id, the number it carried, and its due-by. */
    public record Numbered(long id, String number, String dueBy) {
    }

    /** Copy the sheet to the new id; false when the new id is already in use. */
    public boolean copy(String from, String to, String user) {
        try {
            int made = jdbc.update("INSERT INTO sheet (id, created_by, today) SELECT ?, ?, today FROM sheet WHERE id = ?"
                    + " AND NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)", to, user, from, to);
            if (made == 0) {
                return false;
            }
        } catch (DuplicateKeyException taken) {
            return false;
        }
        Map<String, Object> sheet = rows("SELECT * FROM sheet WHERE id = ?", from).get(0);
        for (Column column : columns("SHEET")) {
            if (!SHEET_NOT_COPIED.contains(column.name) && !column.generated) {
                jdbc.update("UPDATE sheet SET " + column.name + " = ? WHERE id = ?", sheet.get(column.name), to);
            }
        }

        Map<String, Map<Object, Object>> ids = new HashMap<>();
        for (String table : tables()) {
            List<Column> columns = columns(table).stream().filter(c -> !c.generated).toList();
            boolean keyed = columns.stream().anyMatch(c -> c.name.equals("ID"));
            List<String> names = columns.stream().map(c -> c.name).filter(n -> !n.equals("ID")).toList();
            String sql = "INSERT INTO " + table + " (" + String.join(", ", names) + ") VALUES ("
                    + names.stream().map(n -> "?").collect(Collectors.joining(", ")) + ")";
            Map<Object, Object> mine = new HashMap<>();
            ids.put(table, mine);
            Map<String, Object> reset = RESET.getOrDefault(table, Map.of());
            for (Map<String, Object> row : rows(order(table), from)) {
                Object[] values = new Object[names.size()];
                boolean dangling = false;
                for (int i = 0; i < names.size(); i++) {
                    String name = names.get(i);
                    Object value = row.get(name);
                    if (name.equals("SHEET_ID")) {
                        value = to;
                    } else if (reset.containsKey(name)) {
                        value = reset.get(name);
                    } else if (POINTS_AT.containsKey(name) && value != null) {
                        Map<Object, Object> copies = ids.get(POINTS_AT.get(name));
                        value = copies == null ? null : copies.get(key(value));
                        dangling |= value == null;
                    }
                    values[i] = value;
                }
                if (dangling) {
                    continue; // points at a row that is not copied
                }
                if (keyed) {
                    KeyHolder keys = new GeneratedKeyHolder();
                    jdbc.update(con -> {
                        PreparedStatement ps = con.prepareStatement(sql, new String[] { "ID" });
                        for (int i = 0; i < values.length; i++) {
                            ps.setObject(i + 1, values[i]);
                        }
                        return ps;
                    }, keys);
                    mine.put(key(row.get("ID")), keys.getKey().longValue());
                } else {
                    jdbc.update(sql, values);
                }
            }
        }
        return true;
    }

    /**
     * The clone's claims that carry a number, in the order the originals were opened: by the sheet's today when each
     * was opened, then by the order they were added. Their numbers are cleared, to be given afresh.
     */
    public List<Numbered> numberedInOpenOrder(String sheetId) {
        List<Numbered> out = jdbc.query("SELECT c.id, c.claim_number, c.due_by FROM claim c WHERE c.sheet_id = ?"
                + " AND c.claim_number IS NOT NULL ORDER BY COALESCE((SELECT MIN(l.log_date) FROM claim_log l"
                + " WHERE l.claim_id = c.id AND l.status = 'OPEN'), c.claim_date), c.id",
                (rs, n) -> new Numbered(rs.getLong(1), rs.getString(2), rs.getString(3)), sheetId);
        jdbc.update("UPDATE claim SET claim_number = NULL WHERE sheet_id = ?", sheetId);
        return out;
    }

    /** Point the clone's claims that correct, or were split from, an old number at its new one. */
    public void renumberLinks(String sheetId, Map<String, String> numbers) {
        for (Map<String, Object> c : jdbc.queryForList("SELECT id, corrects, split_from FROM claim"
                + " WHERE sheet_id = ? AND (corrects IS NOT NULL OR split_from IS NOT NULL)", sheetId)) {
            Object corrects = c.get("corrects");
            Object splitFrom = c.get("split_from");
            jdbc.update("UPDATE claim SET corrects = ?, split_from = ? WHERE id = ?",
                    corrects == null ? null : numbers.getOrDefault(corrects.toString(), corrects.toString()),
                    splitFrom == null ? null : numbers.getOrDefault(splitFrom.toString(), splitFrom.toString()),
                    c.get("id"));
        }
    }

    private static Object key(Object id) {
        return id instanceof Number n ? (Object) n.longValue() : id;
    }

    /** The query for a table's rows on the sheet, in the order they were added (claims by their person's place). */
    private String order(String table) {
        return switch (table) {
            case "PERSON" -> "SELECT * FROM person WHERE sheet_id = ? ORDER BY list_position, id";
            case "CLAIM" -> "SELECT c.* FROM claim c JOIN person p ON p.id = c.person_id WHERE c.sheet_id = ?"
                    + " ORDER BY p.list_position, p.id, c.id";
            default -> "SELECT * FROM " + table + " WHERE sheet_id = ?" + (hasId(table) ? " ORDER BY id" : "");
        };
    }

    private boolean hasId(String table) {
        return columns(table).stream().anyMatch(c -> c.name.equals("ID"));
    }

    /** The tables copied, the ones others point at first. */
    private List<String> tables() {
        List<String> found = jdbc.queryForList("SELECT DISTINCT table_name FROM information_schema.columns "
                + "WHERE table_schema = 'PUBLIC' AND column_name = 'SHEET_ID' ORDER BY table_name", String.class);
        List<String> out = new ArrayList<>();
        for (String parent : PARENTS_FIRST) {
            if (found.contains(parent)) {
                out.add(parent);
            }
        }
        for (String table : found) {
            if (!out.contains(table) && !NOT_COPIED.contains(table)) {
                out.add(table);
            }
        }
        return out;
    }

    private record Column(String name, boolean generated) {
    }

    private List<Column> columns(String table) {
        return jdbc.query("SELECT column_name, is_generated, generation_expression "
                + "FROM information_schema.columns WHERE table_schema = 'PUBLIC' AND table_name = ? "
                + "ORDER BY ordinal_position", (rs, n) -> new Column(rs.getString(1),
                        "ALWAYS".equals(rs.getString(2)) || rs.getString(3) != null), table);
    }

    private List<Map<String, Object>> rows(String sql, String sheetId) {
        return jdbc.query(sql, (rs, n) -> {
            ResultSetMetaData meta = rs.getMetaData();
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                row.put(meta.getColumnLabel(i).toUpperCase(), rs.getObject(i));
            }
            return row;
        }, sheetId);
    }
}
