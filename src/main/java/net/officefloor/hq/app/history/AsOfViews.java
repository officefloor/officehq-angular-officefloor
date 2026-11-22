package net.officefloor.hq.app.history;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * A sheet as it stood at the end of a date, for a screen showing an as-of date. The sheet's rows of every table are
 * rebuilt from the row history into a schema of their own (with the date standing in for the sheet's today), and a
 * request reads that schema in place of the store ({@link AsOfSchema}), so every figure the screen reads comes out as
 * it stood then through the same reads as the live sheet. A copy is rebuilt only when the history has moved on.
 */
@Component
public class AsOfViews {

    /** How many superseded copies of one sheet's date are kept for reads still running on them. */
    private static final int KEEP = 3;

    private record Built(long lastRecorded, String schema) {
    }

    private final JdbcTemplate jdbc;
    private final SheetHistory history;
    private final SheetTables tables;
    private final Map<String, Built> built = new HashMap<>();
    private final Map<String, Deque<String>> superseded = new HashMap<>();
    private long next = 0;

    public AsOfViews(JdbcTemplate jdbc, SheetHistory history, SheetTables tables) {
        this.jdbc = jdbc;
        this.history = history;
        this.tables = tables;
    }

    /** The schema holding the sheet as it stood at the end of {@code date}; null when there is no such sheet. */
    public synchronized String schemaFor(String sheetId, LocalDate date) {
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM PUBLIC.SHEET WHERE ID = ?", Integer.class, sheetId);
        if (exists == null || exists == 0) {
            return null;
        }
        history.capture(sheetId); // the changes made under the sheet's today so far
        long last = history.lastRecorded(sheetId);
        String key = sheetId + "\u0000" + date;
        Built current = built.get(key);
        if (current != null && current.lastRecorded() == last) {
            return current.schema();
        }
        String schema = build(sheetId, date);
        built.put(key, new Built(last, schema));
        if (current != null) {
            Deque<String> old = superseded.computeIfAbsent(key, k -> new ArrayDeque<>());
            old.addLast(current.schema());
            while (old.size() > KEEP) {
                jdbc.execute("DROP SCHEMA IF EXISTS " + old.removeFirst() + " CASCADE");
            }
        }
        return schema;
    }

    private String build(String sheetId, LocalDate date) {
        String schema = "ASOF_" + (++next);
        jdbc.execute("CREATE SCHEMA " + schema);
        try {
            fill(schema, sheetId, date);
        } catch (RuntimeException e) {
            jdbc.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
            throw e;
        }
        return schema;
    }

    private void fill(String schema, String sheetId, LocalDate date) {
        for (String name : tables.names()) {
            String q = SheetTables.quote(name);
            jdbc.execute("CREATE TABLE " + schema + "." + q + " AS SELECT * FROM PUBLIC." + q + " WITH NO DATA");
        }
        for (SheetTables.Table t : tables.all()) {
            if (t.sheetFilter() == null) {
                continue;
            }
            List<List<String>> rows = history.rows(sheetId, SheetTables.FULL + t.name(), date);
            if (t.name().equals("SHEET") && rows.isEmpty()) {
                // Nothing of the sheet had been made by then: it stands as first recorded, with nothing on it.
                rows = history.versions(sheetId, SheetTables.FULL + t.name()).stream().limit(1).toList();
            }
            String insert = "INSERT INTO " + schema + "." + SheetTables.quote(t.name()) + " ("
                    + String.join(", ", t.columns().stream().map(SheetTables::quote).toList())
                    + ") VALUES (" + String.join(", ", t.columns().stream().map(c -> "?").toList()) + ")";
            for (List<String> r : rows) {
                jdbc.update(insert, r.toArray());
            }
        }
        jdbc.update("UPDATE " + schema + ".SHEET SET TODAY = ?", date);
    }
}
