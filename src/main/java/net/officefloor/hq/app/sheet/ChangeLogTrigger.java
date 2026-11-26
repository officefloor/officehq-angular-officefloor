package net.officefloor.hq.app.sheet;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.h2.api.Trigger;

/**
 * Records every row written to a table of a sheet in {@code change_log}: the row's key, the row as it stands after the
 * write (none when deleted) and the sheet's today at the moment of the write. Attached to every sheet table by
 * {@link SheetHistory}. Writes made while the as-of view is being put together (on this thread) are not recorded.
 */
public class ChangeLogTrigger implements Trigger {

    /** Set while the as-of view rebuilds a sheet in a transaction that is rolled back: nothing is recorded. */
    static final ThreadLocal<Boolean> SUPPRESS = new ThreadLocal<>();

    private String schema;
    private String table;
    private TableMeta meta;

    @Override
    public void init(Connection conn, String schemaName, String triggerName, String tableName, boolean before,
            int type) {
        this.schema = schemaName;
        this.table = tableName;
    }

    @Override
    public void fire(Connection conn, Object[] oldRow, Object[] newRow) throws SQLException {
        if (Boolean.TRUE.equals(SUPPRESS.get())) {
            return;
        }
        if (meta == null) {
            meta = TableMeta.read(conn, schema, table);
        }
        if (oldRow != null && newRow != null) {
            String oldKey = meta.key(oldRow);
            String newKey = meta.key(newRow);
            if (!oldKey.equals(newKey)
                    || !Objects.equals(oldRow[meta.sheetIndex], newRow[meta.sheetIndex])) {
                record(conn, meta, oldRow, null, true);
            }
            record(conn, meta, newRow, newRow, true);
        } else if (newRow != null) {
            record(conn, meta, newRow, newRow, true);
        } else if (oldRow != null) {
            record(conn, meta, oldRow, null, true);
        }
    }

    /** Records the row named by {@code keyRow} as {@code image} (null: deleted), made on the sheet's today when
     *  {@code dated}, else counting for every date. */
    static void record(Connection conn, TableMeta meta, Object[] keyRow, Object[] image, boolean dated)
            throws SQLException {
        Object sheet = keyRow[meta.sheetIndex];
        if (sheet == null) {
            return;
        }
        String sheetId = sheet.toString();
        LocalDate madeOn = null;
        if (dated) {
            if (meta.todayIndex >= 0 && image != null) {
                madeOn = toDate(image[meta.todayIndex]);
            } else {
                try (PreparedStatement ps = conn.prepareStatement("SELECT today FROM sheet WHERE id = ?")) {
                    ps.setString(1, sheetId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            madeOn = toDate(rs.getObject(1));
                        }
                    }
                }
            }
        }
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO change_log (sheet_id, table_name, row_key,"
                + " row_image, made_on) VALUES (?, ?, ?, ?, ?)")) {
            ps.setString(1, sheetId);
            ps.setString(2, meta.table);
            ps.setString(3, meta.key(keyRow));
            ps.setBytes(4, image == null ? null : serialize(image));
            ps.setDate(5, madeOn == null ? null : Date.valueOf(madeOn));
            ps.executeUpdate();
        }
    }

    static LocalDate toDate(Object value) {
        if (value instanceof LocalDate d) {
            return d;
        }
        if (value instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        if (value instanceof java.util.Date d) {
            return new java.sql.Date(d.getTime()).toLocalDate();
        }
        return value == null ? null : LocalDate.parse(value.toString().substring(0, 10));
    }

    static byte[] serialize(Object[] row) {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(row);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("A row could not be recorded", e);
        }
    }

    static Object[] deserialize(byte[] data) {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(data))) {
            return (Object[]) in.readObject();
        } catch (IOException | ClassNotFoundException e) {
            throw new IllegalStateException("A recorded row could not be read", e);
        }
    }

    /** What the change log needs to know of a table: its columns (in order), which are generated, the columns that
     *  name a row, the column holding the sheet's id and (for the sheet itself) its today. */
    static final class TableMeta {
        final String table;
        final List<String> columns;
        final boolean[] generated;
        final int[] keyIndexes;
        final int sheetIndex;
        final int todayIndex;

        private TableMeta(String table, List<String> columns, boolean[] generated, int[] keyIndexes, int sheetIndex,
                int todayIndex) {
            this.table = table;
            this.columns = columns;
            this.generated = generated;
            this.keyIndexes = keyIndexes;
            this.sheetIndex = sheetIndex;
            this.todayIndex = todayIndex;
        }

        String key(Object[] row) {
            StringBuilder key = new StringBuilder();
            for (int i : keyIndexes) {
                key.append(Objects.toString(row[i])).append('\u0001');
            }
            return key.toString();
        }

        boolean isSheet() {
            return "SHEET".equalsIgnoreCase(table);
        }

        static TableMeta read(Connection conn, String schema, String table) throws SQLException {
            List<String> columns = new ArrayList<>();
            List<Boolean> generated = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT COLUMN_NAME, GENERATION_EXPRESSION FROM"
                    + " INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? ORDER BY ORDINAL_POSITION")) {
                ps.setString(1, schema);
                ps.setString(2, table);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        columns.add(rs.getString(1));
                        generated.add(rs.getString(2) != null);
                    }
                }
            }
            boolean[] gen = new boolean[generated.size()];
            for (int i = 0; i < gen.length; i++) {
                gen[i] = generated.get(i);
            }
            DatabaseMetaData md = conn.getMetaData();
            Map<Integer, String> pk = new java.util.TreeMap<>();
            try (ResultSet rs = md.getPrimaryKeys(null, schema, table)) {
                while (rs.next()) {
                    pk.put(rs.getInt("KEY_SEQ"), rs.getString("COLUMN_NAME"));
                }
            }
            List<String> keyColumns = new ArrayList<>(pk.values());
            if (keyColumns.isEmpty()) {
                Map<String, Map<Integer, String>> unique = new LinkedHashMap<>();
                try (ResultSet rs = md.getIndexInfo(null, schema, table, true, false)) {
                    while (rs.next()) {
                        String column = rs.getString("COLUMN_NAME");
                        if (column != null) {
                            unique.computeIfAbsent(rs.getString("INDEX_NAME"), k -> new java.util.TreeMap<>())
                                    .put((int) rs.getShort("ORDINAL_POSITION"), column);
                        }
                    }
                }
                keyColumns = unique.values().stream().min(java.util.Comparator.comparingInt(Map::size))
                        .map(m -> (List<String>) new ArrayList<>(m.values())).orElse(columns);
            }
            int[] keyIndexes = keyColumns.stream().mapToInt(columns::indexOf).toArray();
            boolean sheet = "SHEET".equalsIgnoreCase(table);
            int sheetIndex = columns.indexOf(sheet ? "ID" : "SHEET_ID");
            int todayIndex = sheet ? columns.indexOf("TODAY") : -1;
            return new TableMeta(table, columns, gen, keyIndexes, sheetIndex, todayIndex);
        }
    }
}
