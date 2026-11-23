package net.officefloor.hq.app.preview;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.officefloor.hq.app.history.SheetTables;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The store as it is now, but with a preview date standing in for every sheet's today: a schema of views over the
 * live tables, the sheet's today replaced by the date. A screen with a preview date reads it in place of the store,
 * so every figure it reads comes out as if the sheet's today were that date, over the sheet's current records.
 */
@Component
public class PreviewViews {

    private final JdbcTemplate jdbc;
    private final Map<LocalDate, String> built = new HashMap<>();
    private long next = 0;

    public PreviewViews(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The schema showing the live store with {@code date} as every sheet's today. */
    public synchronized String schemaFor(LocalDate date) {
        String schema = built.get(date);
        if (schema != null) {
            return schema;
        }
        schema = "PREVIEW_" + (++next);
        jdbc.execute("CREATE SCHEMA " + schema);
        try {
            fill(schema, date);
        } catch (RuntimeException e) {
            jdbc.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
            throw e;
        }
        built.put(date, schema);
        return schema;
    }

    private void fill(String schema, LocalDate date) {
        List<String> names = jdbc.queryForList("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'"
                + " AND TABLE_TYPE = 'BASE TABLE' ORDER BY TABLE_NAME", String.class);
        for (String name : names) {
            String q = SheetTables.quote(name);
            List<String> columns = jdbc.queryForList("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS"
                    + " WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME = ? ORDER BY ORDINAL_POSITION", String.class, name);
            String select = columns.stream().map(c -> name.equalsIgnoreCase("SHEET") && c.equalsIgnoreCase("TODAY")
                    ? "DATE '" + date + "' AS " + SheetTables.quote(c)
                    : SheetTables.quote(c)).collect(Collectors.joining(", "));
            jdbc.execute("CREATE VIEW " + schema + "." + q + " AS SELECT " + select + " FROM PUBLIC." + q);
        }
    }
}
