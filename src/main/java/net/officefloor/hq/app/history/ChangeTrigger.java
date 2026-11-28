package net.officefloor.hq.app.history;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.h2.api.Trigger;

/**
 * Writes one change_log line for every row inserted, updated or deleted in a table that carries a
 * sheet_id: the row before and after, stamped with that sheet's today when the change was made.
 */
public class ChangeTrigger implements Trigger {
    private String table;
    private int sheetColumn = -1;

    @Override
    public void init(Connection conn, String schemaName, String triggerName, String tableName, boolean before,
            int type) throws SQLException {
        this.table = tableName;
        try (PreparedStatement ps = conn.prepareStatement("SELECT ORDINAL_POSITION FROM INFORMATION_SCHEMA.COLUMNS"
                + " WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? AND COLUMN_NAME = 'SHEET_ID'")) {
            ps.setString(1, schemaName);
            ps.setString(2, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) sheetColumn = rs.getInt(1) - 1;
            }
        }
    }

    @Override
    public void fire(Connection conn, Object[] oldRow, Object[] newRow) throws SQLException {
        if (sheetColumn < 0) return;
        Object[] row = newRow != null ? newRow : oldRow;
        if (row == null || row[sheetColumn] == null) return;
        String sheetId = row[sheetColumn].toString();
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO PUBLIC.CHANGE_LOG"
                + " (SHEET_ID, TABLE_NAME, MADE_ON, OLD_ROW, NEW_ROW)"
                + " VALUES (?, ?, (SELECT S.TODAY FROM PUBLIC.SHEET S WHERE S.ID = ?), ?, ?)")) {
            ps.setString(1, sheetId);
            ps.setString(2, table);
            ps.setString(3, sheetId);
            ps.setBytes(4, serialize(oldRow));
            ps.setBytes(5, serialize(newRow));
            ps.executeUpdate();
        }
    }

    private static byte[] serialize(Object[] row) throws SQLException {
        if (row == null) return null;
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
                out.writeObject(row);
            }
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new SQLException("Could not record a change to the change log", e);
        }
    }
}
