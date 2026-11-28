package net.officefloor.hq.app.history;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.sql.DataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Service;

/**
 * A sheet's stored rows as they stood at the end of a past date. Every table carrying a sheet_id has a
 * {@link ChangeTrigger} (installed on boot) logging each row change with the sheet's today when it was
 * made. {@link #asOf} replays the changes made while the sheet's today was on or before the date into
 * the ASOF schema (tables shaped like the live ones, the sheet's today set to the date) and runs the
 * reads there, through the same repositories as the live sheet.
 */
@Service
public class ChangeHistory implements InitializingBean {
    private static final String SCHEMA = "ASOF";
    private static final String LOG = "CHANGE_LOG";

    private final DataSource dataSource;
    private final JdbcTemplate jdbc;
    private boolean schemaReady;

    public ChangeHistory(DataSource dataSource, JdbcTemplate jdbc) {
        this.dataSource = dataSource;
        this.jdbc = jdbc;
    }

    /** Install the change trigger on every live table that carries a sheet_id. */
    @Override
    public void afterPropertiesSet() {
        for (String table : jdbc.queryForList("SELECT c.TABLE_NAME FROM INFORMATION_SCHEMA.COLUMNS c"
                + " JOIN INFORMATION_SCHEMA.TABLES t ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME"
                + " WHERE c.TABLE_SCHEMA = 'PUBLIC' AND c.COLUMN_NAME = 'SHEET_ID' AND t.TABLE_TYPE = 'BASE TABLE'"
                + " AND c.TABLE_NAME <> '" + LOG + "'", String.class)) {
            jdbc.execute("CREATE TRIGGER IF NOT EXISTS PUBLIC." + quote("CHANGE_" + table)
                    + " AFTER INSERT, UPDATE, DELETE ON PUBLIC." + quote(table)
                    + " FOR EACH ROW CALL '" + ChangeTrigger.class.getName() + "'");
        }
    }

    /**
     * Run {@code reads} against the sheet as it stood at the end of {@code date}: every change made
     * while the sheet's today was on or before it, none made later, and the date as the sheet's today.
     * The template it is given reads only; nothing it does touches the live sheet.
     */
    public synchronized <T> T asOf(String sheetId, LocalDate date, Function<JdbcTemplate, T> reads) {
        try (Connection conn = dataSource.getConnection()) {
            boolean autoCommit = conn.getAutoCommit();
            conn.setAutoCommit(true);
            try {
                List<String> tables = prepareSchema(conn);
                try {
                    rebuild(conn, tables, sheetId, date);
                    try (Statement st = conn.createStatement()) {
                        st.execute("SET SCHEMA " + SCHEMA);
                    }
                    return reads.apply(new JdbcTemplate(new SingleConnectionDataSource(conn, true)));
                } finally {
                    try (Statement st = conn.createStatement()) {
                        st.execute("SET SCHEMA PUBLIC");
                    }
                    clear(conn, tables);
                }
            } finally {
                conn.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not read the sheet as of " + date, e);
        }
    }

    /** The live tables the ASOF schema mirrors, creating it (empty, shaped like them) on first use. */
    private List<String> prepareSchema(Connection conn) throws SQLException {
        List<String> tables = new ArrayList<>();
        try (Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES"
                        + " WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_TYPE = 'BASE TABLE'"
                        + " AND TABLE_NAME <> '" + LOG + "' AND LOWER(TABLE_NAME) <> 'flyway_schema_history'")) {
            while (rs.next()) tables.add(rs.getString(1));
        }
        if (!schemaReady) {
            try (Statement st = conn.createStatement()) {
                st.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
                st.execute("CREATE SCHEMA " + SCHEMA);
                for (String t : tables)
                    st.execute("CREATE TABLE " + SCHEMA + "." + quote(t) + " AS SELECT * FROM PUBLIC." + quote(t)
                            + " WITH NO DATA");
            }
            schemaReady = true;
        }
        return tables;
    }

    /** Fill the ASOF schema with the sheet as it stood at the end of the date. */
    private void rebuild(Connection conn, List<String> tables, String sheetId, LocalDate date) throws SQLException {
        clear(conn, tables);
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO " + SCHEMA + ".SHEET SELECT * FROM PUBLIC.SHEET WHERE ID = ?")) {
            ps.setString(1, sheetId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement("UPDATE " + SCHEMA + ".SHEET SET TODAY = ? WHERE ID = ?")) {
            ps.setDate(1, Date.valueOf(date));
            ps.setString(2, sheetId);
            ps.executeUpdate();
        }
        // Replay the changes, as a bag of rows per table: an update or delete takes out a row equal to
        // the one it changed, an insert or update puts its new row in.
        Map<String, List<Object[]>> rows = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT TABLE_NAME, OLD_ROW, NEW_ROW FROM PUBLIC." + LOG
                + " WHERE SHEET_ID = ? AND MADE_ON <= ? ORDER BY SEQ")) {
            ps.setString(1, sheetId);
            ps.setDate(2, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    List<Object[]> bag = rows.computeIfAbsent(rs.getString(1), k -> new ArrayList<>());
                    Object[] before = deserialize(rs.getBytes(2));
                    Object[] after = deserialize(rs.getBytes(3));
                    if (before != null) {
                        for (int i = bag.size() - 1; i >= 0; i--) {
                            if (Arrays.equals(bag.get(i), before)) {
                                bag.remove(i);
                                break;
                            }
                        }
                    }
                    if (after != null) bag.add(after);
                }
            }
        }
        for (Map.Entry<String, List<Object[]>> e : rows.entrySet()) {
            if (!tables.contains(e.getKey()) || e.getValue().isEmpty()) continue;
            int columns = columnCount(conn, e.getKey());
            StringBuilder sql = new StringBuilder("INSERT INTO " + SCHEMA + "." + quote(e.getKey()) + " VALUES (");
            for (int i = 0; i < columns; i++) sql.append(i == 0 ? "?" : ", ?");
            sql.append(')');
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (Object[] row : e.getValue()) {
                    for (int i = 0; i < columns; i++) ps.setObject(i + 1, i < row.length ? row[i] : null);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
        copyAncestorRates(conn, tables, sheetId);
    }

    /**
     * Bring in the rates of the sheet's ancestors (by its parent setting as of the date, then each
     * ancestor's live parent setting), as they stand now, so a rate the sheet takes from a parent is found
     * as of a date as it is live. Their parent settings come too, so the chain can be followed up. When the
     * sheet was cloned, the sheet it was cloned from (its row, rates and parent setting, live) and its
     * ancestors come too, and so on up its source.
     */
    private void copyAncestorRates(Connection conn, List<String> tables, String sheetId) throws SQLException {
        java.util.Set<String> copied = new java.util.HashSet<>();
        copied.add(sheetId);
        java.util.Set<String> sources = new java.util.HashSet<>();
        String sheet = sheetId;
        String schema = SCHEMA;
        while (sheet != null && sources.add(sheet)) {
            if (copied.add(sheet)) copySheetRates(conn, tables, sheet, true);
            java.util.Set<String> seen = new java.util.HashSet<>();
            seen.add(sheet);
            String current = parentOf(conn, schema, sheet);
            for (int level = 1; level <= net.officefloor.hq.app.rate.RateRepository.MAX_LEVEL; level++) {
                if (current == null || current.isEmpty() || !seen.add(current)) break;
                if (copied.add(current)) copySheetRates(conn, tables, current, false);
                current = parentOf(conn, "PUBLIC", current);
            }
            sheet = clonedFrom(conn, sheet);
            schema = "PUBLIC";
        }
    }

    /** Copy a sheet's live rates and parent setting (and, for a clone's source, its sheet row) into ASOF. */
    private void copySheetRates(Connection conn, List<String> tables, String sheet, boolean row) throws SQLException {
        if (row) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO " + SCHEMA + ".SHEET SELECT * FROM PUBLIC.SHEET WHERE ID = ?")) {
                ps.setString(1, sheet);
                ps.executeUpdate();
            }
        }
        for (String table : List.of("RATE", "RATE_VERSION")) {
            if (!tables.contains(table)) continue;
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO " + SCHEMA + "." + quote(table)
                    + " SELECT * FROM PUBLIC." + quote(table) + " WHERE SHEET_ID = ?")) {
                ps.setString(1, sheet);
                ps.executeUpdate();
            }
        }
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO " + SCHEMA + ".SHEET_SETTING"
                + " SELECT * FROM PUBLIC.SHEET_SETTING WHERE SHEET_ID = ? AND SETTING_KEY = 'parent'")) {
            ps.setString(1, sheet);
            ps.executeUpdate();
        }
    }

    /** The sheet a sheet was cloned from (live); null when it was not cloned. */
    private static String clonedFrom(Connection conn, String sheetId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT CLONED_FROM FROM PUBLIC.SHEET WHERE ID = ?")) {
            ps.setString(1, sheetId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    /** A sheet's parent setting in a schema; null when it has none. */
    private static String parentOf(Connection conn, String schema, String sheetId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT SETTING_VAL FROM " + schema
                + ".SHEET_SETTING WHERE SHEET_ID = ? AND SETTING_KEY = 'parent'")) {
            ps.setString(1, sheetId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private static int columnCount(Connection conn, String table) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ?")) {
            ps.setString(1, SCHEMA);
            ps.setString(2, table);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static void clear(Connection conn, List<String> tables) throws SQLException {
        try (Statement st = conn.createStatement()) {
            for (String t : tables) st.execute("DELETE FROM " + SCHEMA + "." + quote(t));
        }
    }

    private static Object[] deserialize(byte[] bytes) throws SQLException {
        if (bytes == null) return null;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return (Object[]) in.readObject();
        } catch (IOException | ClassNotFoundException e) {
            throw new SQLException("Could not read a logged change", e);
        }
    }

    private static String quote(String name) {
        return '"' + name.replace("\"", "\"\"") + '"';
    }
}
