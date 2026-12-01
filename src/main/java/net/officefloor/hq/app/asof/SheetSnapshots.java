package net.officefloor.hq.app.asof;

import java.sql.Date;
import java.sql.ResultSetMetaData;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps every row a sheet holds as it stood at the end of each of its todays (taken as the sheet's today
 * changes), and puts a kept state back in place of the sheet's rows — only ever inside a transaction that is
 * rolled back, to show the sheet as of an earlier date.
 *
 * <p>The tables are found from the schema: every table with a {@code sheet_id} column (but the kept states
 * themselves), plus the tables keyed only by a period or a plan, so a table added later is kept without change here.
 */
@Repository
public class SheetSnapshots {

    /** The tables that hold how the sheet stood, not what it holds: never kept, never put back. */
    private static final Set<String> NOT_KEPT = Set.of("SHEET", "SHEET_HISTORY", "SHEET_SNAPSHOT");

    /** Tables put back first (the ones others refer to), in this order; the rest follow. */
    private static final List<String> PARENTS_FIRST = List.of("PERSON", "PERIOD", "CLAIM");

    /** Tables without a sheet_id, scoped to the sheet through the row they belong to: column, then its table. */
    private static final Map<String, List<String>> BY_PARENT = new LinkedHashMap<>(Map.of(
            "PERIOD_PERSON_TOTAL", List.of("PERIOD_ID", "PERIOD"),
            "PLAN_CLAIM", List.of("PLAN_ID", "PLAN")));

    /** The sheet's own columns that are never put back (its identity and who created it). */
    private static final Set<String> SHEET_FIXED = Set.of("ID", "CREATED_BY");

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Map<String, List<Map<String, String>>>> STATE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbc;

    public SheetSnapshots(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Keep every row of the sheet as it stands now as the end of the given today. */
    public void keep(String sheetId, LocalDate today) {
        Map<String, List<Map<String, String>>> state = new LinkedHashMap<>();
        state.put("SHEET", rows("SELECT * FROM sheet WHERE id = ?", sheetId));
        for (String table : tables()) {
            state.put(table, rows("SELECT * FROM " + table + " WHERE " + scope(table), sheetId));
        }
        jdbc.update("INSERT INTO sheet_snapshot (sheet_id, today, state) VALUES (?, ?, ?)", sheetId,
                Date.valueOf(today), JSON.writeValueAsString(state));
    }

    /**
     * Put the sheet back as it stood at the end of the date — as kept at the end of the latest today on or
     * before it, or as it stands when its today is on or before the date, or empty when nothing was kept by
     * then — with the date as its today. Only call inside a transaction that is rolled back. True when the sheet
     * held something then (a state was kept by then, or its today is on or before the date); false when it is put
     * back empty.
     */
    public boolean putBack(String sheetId, LocalDate date) {
        return putBack(sheetId, date, false);
    }

    /**
     * Put a parent sheet back as it stood at the end of the date, for the rates a child that held something then
     * falls back to: as {@link #putBack(String, LocalDate)}, but when nothing of the parent was kept by then it is
     * taken as it stands (with the date as its today).
     */
    public void putBackParent(String sheetId, LocalDate date) {
        putBack(sheetId, date, true);
    }

    private boolean putBack(String sheetId, LocalDate date, boolean keepWhenNoneKept) {
        List<Date> found = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        if (found.isEmpty()) {
            return false;
        }
        boolean held = true;
        if (found.get(0).toLocalDate().isAfter(date)) {
            List<String> kept = jdbc.queryForList("SELECT state FROM sheet_snapshot WHERE sheet_id = ? AND today <= ? "
                    + "ORDER BY id DESC FETCH FIRST 1 ROW ONLY", String.class, sheetId, Date.valueOf(date));
            if (kept.isEmpty() && keepWhenNoneKept) {
                jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(date), sheetId);
                return true;
            }
            held = !kept.isEmpty();
            Map<String, List<Map<String, String>>> state = kept.isEmpty() ? Map.of()
                    : JSON.readValue(kept.get(0), STATE);
            replace(sheetId, state);
        }
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(date), sheetId);
        return held;
    }

    private void replace(String sheetId, Map<String, List<Map<String, String>>> state) {
        List<String> tables = tables();
        for (int i = tables.size() - 1; i >= 0; i--) {
            jdbc.update("DELETE FROM " + tables.get(i) + " WHERE " + scope(tables.get(i)), sheetId);
        }
        // the sheet's own row: as kept, or as a new sheet starts
        List<Map<String, String>> sheet = state.get("SHEET");
        Map<String, String> row = sheet == null || sheet.isEmpty() ? null : sheet.get(0);
        for (Column column : columns("SHEET")) {
            if (SHEET_FIXED.contains(column.name) || column.generated) {
                continue;
            }
            if (row != null) {
                jdbc.update("UPDATE sheet SET " + column.name + " = ? WHERE id = ?", row.get(column.name), sheetId);
            } else if (column.hasDefault) {
                jdbc.update("UPDATE sheet SET " + column.name + " = DEFAULT WHERE id = ?", sheetId);
            } else if (column.nullable) {
                jdbc.update("UPDATE sheet SET " + column.name + " = NULL WHERE id = ?", sheetId);
            }
        }
        for (String table : tables) {
            List<Map<String, String>> rows = state.get(table);
            if (rows == null || rows.isEmpty()) {
                continue;
            }
            List<String> names = columns(table).stream().filter(c -> !c.generated).map(c -> c.name).toList();
            // a kept row may since have moved to another sheet keeping its key (a transferred person and their
            // claims): it is taken back for this read, which is rolled back, rather than clashing with it
            List<String> keys = primaryKey(table);
            String sql = (keys.isEmpty() ? "INSERT INTO " : "MERGE INTO ") + table + " (" + String.join(", ", names)
                    + ")" + (keys.isEmpty() ? "" : " KEY (" + String.join(", ", keys) + ")") + " VALUES ("
                    + names.stream().map(n -> "?").collect(Collectors.joining(", ")) + ")";
            List<List<String>> uniques = uniqueKeys(table, keys);
            for (Map<String, String> r : rows) {
                for (List<String> unique : uniques) {
                    // a unique key holding a null never clashes (nulls are distinct under UNIQUE)
                    if (unique.stream().anyMatch(column -> r.get(column) == null)) {
                        continue;
                    }
                    List<Object> args = new ArrayList<>();
                    StringBuilder where = new StringBuilder();
                    for (String column : unique) {
                        where.append(where.length() == 0 ? "" : " AND ").append(column).append(" IS NOT DISTINCT FROM ?");
                        args.add(r.get(column));
                    }
                    if (!keys.isEmpty()) {
                        where.append(" AND NOT (");
                        for (int k = 0; k < keys.size(); k++) {
                            where.append(k == 0 ? "" : " AND ").append(keys.get(k)).append(" IS NOT DISTINCT FROM ?");
                            args.add(r.get(keys.get(k)));
                        }
                        where.append(")");
                    }
                    jdbc.update("DELETE FROM " + table + " WHERE " + where, args.toArray());
                }
                jdbc.update(sql, names.stream().map(r::get).toArray());
            }
        }
    }

    private String scope(String table) {
        List<String> parent = BY_PARENT.get(table);
        return parent == null ? "sheet_id = ?"
                : parent.get(0) + " IN (SELECT id FROM " + parent.get(1) + " WHERE sheet_id = ?)";
    }

    /** The tables a sheet's rows are kept from, the ones others refer to first. */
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
            if (!out.contains(table) && !NOT_KEPT.contains(table)) {
                out.add(table);
            }
        }
        out.addAll(BY_PARENT.keySet());
        return out;
    }

    private record Column(String name, boolean generated, boolean hasDefault, boolean nullable) {
    }

    /** The columns of the table's primary key, in key order; empty when it has none. */
    private List<String> primaryKey(String table) {
        return jdbc.queryForList("SELECT k.column_name FROM information_schema.table_constraints c "
                + "JOIN information_schema.key_column_usage k ON k.constraint_schema = c.constraint_schema "
                + "AND k.constraint_name = c.constraint_name "
                + "WHERE c.table_schema = 'PUBLIC' AND c.table_name = ? AND c.constraint_type = 'PRIMARY KEY' "
                + "ORDER BY k.ordinal_position", String.class, table);
    }

    /** The column lists of the table's unique indexes other than its primary key. */
    private List<List<String>> uniqueKeys(String table, List<String> primaryKey) {
        Map<String, List<String>> found = new LinkedHashMap<>();
        jdbc.query("SELECT i.index_name, c.column_name FROM information_schema.indexes i "
                + "JOIN information_schema.index_columns c ON c.index_schema = i.index_schema "
                + "AND c.index_name = i.index_name AND c.table_name = i.table_name "
                + "WHERE i.table_schema = 'PUBLIC' AND i.table_name = ? AND i.index_type_name = 'UNIQUE INDEX' "
                + "ORDER BY i.index_name, c.ordinal_position",
                (java.sql.ResultSet rs) -> {
                    found.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getString(2));
                }, table);
        return found.values().stream().filter(columns -> !columns.equals(primaryKey)).toList();
    }

    private List<Column> columns(String table) {
        return jdbc.query("SELECT column_name, is_generated, generation_expression, column_default, is_nullable "
                + "FROM information_schema.columns WHERE table_schema = 'PUBLIC' AND table_name = ? "
                + "ORDER BY ordinal_position", (rs, n) -> new Column(rs.getString(1),
                        "ALWAYS".equals(rs.getString(2)) || rs.getString(3) != null, rs.getString(4) != null,
                        "YES".equals(rs.getString(5))), table);
    }

    private List<Map<String, String>> rows(String sql, String sheetId) {
        return jdbc.query(sql, (rs, n) -> {
            ResultSetMetaData meta = rs.getMetaData();
            Map<String, String> row = new LinkedHashMap<>();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                row.put(meta.getColumnLabel(i).toUpperCase(), rs.getString(i));
            }
            return row;
        }, sheetId);
    }
}
