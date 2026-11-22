package net.officefloor.hq.app.history;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Every table of the store, read from its own catalogue, with how to pick out one sheet's rows of it. Each table that
 * holds a sheet's rows is recorded in full in the row history (as {@link #FULL} + its name), so the whole sheet, and
 * any table a later change adds, can be rebuilt as it stood at the end of a date.
 */
@Component
public class SheetTables {

    /** The prefix of a table recorded in full in the row history. */
    public static final String FULL = "t:";

    /** Tables that are not a sheet's data. */
    private static final Set<String> SKIPPED = Set.of("ROW_HISTORY");

    /**
     * A table: its columns (the key columns first), how many leading columns make a row's key, and the condition picking
     * one sheet's rows (one {@code ?} for the sheet id; null when the table holds no sheet's rows).
     */
    public record Table(String name, List<String> columns, int keyColumns, String sheetFilter) {

        /** The sheet's rows of the table, in column order. */
        public String selectSql() {
            return "SELECT " + String.join(", ", columns.stream().map(SheetTables::quote).toList()) + " FROM PUBLIC."
                    + quote(name) + " WHERE " + sheetFilter;
        }
    }

    private final JdbcTemplate jdbc;

    private volatile List<Table> all;

    public SheetTables(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Every table of the store but its own bookkeeping. */
    public List<Table> all() {
        List<Table> found = all;
        if (found == null) {
            found = read();
            all = found;
        }
        return found;
    }

    /** Every table of the store (its row history included: a past copy holds it empty), but the schema's own history. */
    public List<String> names() {
        return jdbc.queryForList("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'"
                + " AND TABLE_TYPE = 'BASE TABLE' AND UPPER(TABLE_NAME) <> 'FLYWAY_SCHEMA_HISTORY' ORDER BY TABLE_NAME", String.class);
    }

    /** The identifier quoted, as the catalogue spells it. */
    public static String quote(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }

    private List<Table> read() {
        List<Table> tables = new ArrayList<>();
        for (String name : names()) {
            if (SKIPPED.contains(name)) {
                continue;
            }
            List<String> columns = jdbc.queryForList("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS"
                    + " WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME = ? ORDER BY ORDINAL_POSITION", String.class, name);
            List<String> key = jdbc.queryForList("SELECT k.COLUMN_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS c"
                    + " JOIN INFORMATION_SCHEMA.KEY_COLUMN_USAGE k ON k.CONSTRAINT_SCHEMA = c.CONSTRAINT_SCHEMA"
                    + " AND k.CONSTRAINT_NAME = c.CONSTRAINT_NAME WHERE c.TABLE_SCHEMA = 'PUBLIC' AND c.TABLE_NAME = ?"
                    + " AND c.CONSTRAINT_TYPE = 'PRIMARY KEY' ORDER BY k.ORDINAL_POSITION", String.class, name);
            Map<String, Boolean> ordered = new LinkedHashMap<>();
            key.forEach(k -> ordered.put(k, true));
            columns.forEach(c -> ordered.putIfAbsent(c, false));
            List<String> cols = List.copyOf(ordered.keySet());
            Set<String> has = columns.stream().collect(Collectors.toSet());
            String filter;
            if (name.equals("SHEET")) {
                filter = "ID = ?";
            } else if (has.contains("SHEET_ID")) {
                filter = "SHEET_ID = ?";
            } else if (has.contains("PERSON_ID")) {
                filter = "PERSON_ID IN (SELECT ID FROM PUBLIC.PERSON WHERE SHEET_ID = ?)";
            } else if (has.contains("CLAIM_ID")) {
                filter = "CLAIM_ID IN (SELECT ID FROM PUBLIC.CLAIM WHERE SHEET_ID = ?)";
            } else {
                filter = null;
            }
            tables.add(new Table(name, cols, key.isEmpty() ? cols.size() : key.size(), filter));
        }
        return List.copyOf(tables);
    }
}
