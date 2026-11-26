package net.officefloor.hq.app.sheet;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Component;

/**
 * The as-of view. Every table kept per sheet has a {@link ChangeLogTrigger} recording each row written, with the
 * sheet's today then. The sheet as it stood at the end of a date is rebuilt from those records (per row, the last
 * image recorded while the sheet's today was on or before the date) in a transaction that is always rolled back, with
 * the date standing in for the sheet's today, and read exactly as the sheet is read now, so every figure on the
 * screen (and any added later) is worked out as of the date. Nothing is written: the store and the audit file are
 * untouched.
 */
@Component
public class SheetHistory implements InitializingBean {

    private static final String SCHEMA = "PUBLIC";
    private static final String LOG = "CHANGE_LOG";

    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    /** The tracked tables, parents before the tables referring to them. */
    private volatile List<String> tables = List.of();
    private final Map<String, ChangeLogTrigger.TableMeta> metas = new HashMap<>();

    public SheetHistory(DataSource dataSource, JdbcTemplate jdbc) {
        this.dataSource = dataSource;
        this.jdbc = jdbc;
    }

    /** Attaches the change log trigger to every sheet table that has none yet (recording the rows it already holds
     *  as counting for every date), and works out the order to rebuild the tables in. */
    @Override
    public void afterPropertiesSet() throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            List<String> found = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT t.TABLE_NAME FROM INFORMATION_SCHEMA.TABLES t"
                    + " WHERE t.TABLE_SCHEMA = ? AND t.TABLE_TYPE = 'BASE TABLE' AND t.TABLE_NAME <> ?"
                    + " AND (t.TABLE_NAME = 'SHEET' OR EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS col"
                    + " WHERE col.TABLE_SCHEMA = t.TABLE_SCHEMA AND col.TABLE_NAME = t.TABLE_NAME"
                    + " AND col.COLUMN_NAME = 'SHEET_ID')) ORDER BY t.TABLE_NAME")) {
                ps.setString(1, SCHEMA);
                ps.setString(2, LOG);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        found.add(rs.getString(1));
                    }
                }
            }
            Set<String> triggered = new HashSet<>();
            try (Statement s = c.createStatement();
                    ResultSet rs = s.executeQuery("SELECT TRIGGER_NAME FROM INFORMATION_SCHEMA.TRIGGERS")) {
                while (rs.next()) {
                    triggered.add(rs.getString(1));
                }
            }
            for (String table : found) {
                ChangeLogTrigger.TableMeta meta = ChangeLogTrigger.TableMeta.read(c, SCHEMA, table);
                metas.put(table, meta);
                String trigger = "CHANGE_LOG_" + table;
                if (!triggered.contains(trigger)) {
                    boolean auto = c.getAutoCommit();
                    c.setAutoCommit(false);
                    try (Statement s = c.createStatement()) {
                        try (ResultSet rs = s.executeQuery("SELECT * FROM \"" + table + "\"")) {
                            int n = meta.columns.size();
                            while (rs.next()) {
                                Object[] row = new Object[n];
                                for (int i = 0; i < n; i++) {
                                    row[i] = rs.getObject(i + 1);
                                }
                                ChangeLogTrigger.record(c, meta, row, row, false);
                            }
                        }
                        s.execute("CREATE TRIGGER \"" + trigger + "\" AFTER INSERT, UPDATE, DELETE ON \"" + table
                                + "\" FOR EACH ROW CALL '" + ChangeLogTrigger.class.getName() + "'");
                        c.commit();
                    } finally {
                        c.setAutoCommit(auto);
                    }
                }
            }
            // parents first: a table comes after every table it refers to
            Map<String, Set<String>> parents = new HashMap<>();
            for (String table : found) {
                Set<String> p = new HashSet<>();
                try (ResultSet rs = c.getMetaData().getImportedKeys(null, SCHEMA, table)) {
                    while (rs.next()) {
                        String parent = rs.getString("PKTABLE_NAME");
                        if (!parent.equals(table) && found.contains(parent)) {
                            p.add(parent);
                        }
                    }
                }
                parents.put(table, p);
            }
            LinkedHashSet<String> ordered = new LinkedHashSet<>();
            while (ordered.size() < found.size()) {
                boolean moved = false;
                for (String table : found) {
                    if (!ordered.contains(table) && ordered.containsAll(parents.get(table))) {
                        ordered.add(table);
                        moved = true;
                    }
                }
                if (!moved) {
                    found.stream().filter(t -> !ordered.contains(t)).forEach(ordered::add);
                }
            }
            tables = List.copyOf(ordered);
        }
    }

    /** The sheet as it stood at the end of {@code asOf}, with {@code asOf} standing in for its today. */
    public Sheet findAsOf(String id, LocalDate asOf) throws SQLException {
        // the consolidated figures are shown as they stand now
        Sheet live = new SheetRepository(jdbc).find(id);
        Map<String, LinkedHashMap<String, Object[]>> state = new HashMap<>();
        jdbc.query("SELECT table_name, row_key, row_image, made_on FROM change_log WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    Date madeOn = rs.getDate("made_on");
                    if (madeOn != null && madeOn.toLocalDate().isAfter(asOf)) {
                        return;
                    }
                    LinkedHashMap<String, Object[]> rows = state.computeIfAbsent(rs.getString("table_name"),
                            k -> new LinkedHashMap<>());
                    byte[] image = rs.getBytes("row_image");
                    if (image == null) {
                        rows.remove(rs.getString("row_key"));
                    } else {
                        rows.put(rs.getString("row_key"), ChangeLogTrigger.deserialize(image));
                    }
                }, id);
        try (Connection c = dataSource.getConnection()) {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            ChangeLogTrigger.SUPPRESS.set(Boolean.TRUE);
            try {
                List<String> order = tables;
                for (int i = order.size() - 1; i >= 0; i--) {
                    String table = order.get(i);
                    String column = metas.get(table).isSheet() ? "ID" : "SHEET_ID";
                    try (PreparedStatement ps = c.prepareStatement(
                            "DELETE FROM \"" + table + "\" WHERE \"" + column + "\" = ?")) {
                        ps.setString(1, id);
                        ps.executeUpdate();
                    }
                }
                boolean sheetRow = false;
                for (String table : order) {
                    Map<String, Object[]> rows = state.get(table);
                    if (rows == null || rows.isEmpty()) {
                        continue;
                    }
                    ChangeLogTrigger.TableMeta meta = metas.get(table);
                    sheetRow |= meta.isSheet();
                    List<Integer> stored = new ArrayList<>();
                    for (int i = 0; i < meta.columns.size(); i++) {
                        if (!meta.generated[i]) {
                            stored.add(i);
                        }
                    }
                    StringBuilder sql = new StringBuilder("INSERT INTO \"" + table + "\" (");
                    StringBuilder values = new StringBuilder();
                    for (int k = 0; k < stored.size(); k++) {
                        sql.append(k == 0 ? "" : ", ").append('"').append(meta.columns.get(stored.get(k))).append('"');
                        values.append(k == 0 ? "?" : ", ?");
                    }
                    sql.append(") VALUES (").append(values).append(')');
                    try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
                        for (Object[] row : rows.values()) {
                            for (int k = 0; k < stored.size(); k++) {
                                ps.setObject(k + 1, row[stored.get(k)]);
                            }
                            ps.executeUpdate();
                        }
                    }
                }
                if (!sheetRow) {
                    try (PreparedStatement ps = c.prepareStatement("INSERT INTO sheet (id, today) VALUES (?, ?)")) {
                        ps.setString(1, id);
                        ps.setDate(2, Date.valueOf(asOf));
                        ps.executeUpdate();
                    }
                }
                try (PreparedStatement ps = c.prepareStatement("UPDATE sheet SET today = ? WHERE id = ?")) {
                    ps.setDate(1, Date.valueOf(asOf));
                    ps.setString(2, id);
                    ps.executeUpdate();
                }
                SheetRepository repository = new SheetRepository(
                        new JdbcTemplate(new SingleConnectionDataSource(c, true)), asOf);
                Sheet found = repository.find(id);
                return found == null ? null : found.withConsolidated(live);
            } finally {
                ChangeLogTrigger.SUPPRESS.remove();
                c.rollback();
                c.setAutoCommit(auto);
            }
        }
    }
}
