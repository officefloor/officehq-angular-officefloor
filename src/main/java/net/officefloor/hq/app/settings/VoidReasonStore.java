package net.officefloor.hq.app.settings;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's list of void reasons. */
@Repository
public class VoidReasonStore {

    private final JdbcTemplate jdbc;

    public VoidReasonStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's void reasons, in the order added. */
    public List<String> reasons(String sheetId) {
        return jdbc.queryForList("SELECT reason FROM sheet_void_reason WHERE sheet_id = ? ORDER BY id", String.class,
                sheetId);
    }

    /** The sheet's void reasons, in the order added, each with its count of VOID claims voided with it. */
    public List<VoidReason> list(String sheetId) {
        return jdbc.query("SELECT r.reason, (SELECT COUNT(*) FROM claim c WHERE c.sheet_id = r.sheet_id"
                + " AND c.status = 'VOID' AND c.void_reason = r.reason) AS n"
                + " FROM sheet_void_reason r WHERE r.sheet_id = ? ORDER BY r.id",
                (rs, i) -> new VoidReason(rs.getString(1), rs.getInt(2)), sheetId);
    }

    /** The reason each claim of the sheet voided with one was voided with, by claim id. */
    public java.util.Map<Long, String> voidReasons(String sheetId) {
        java.util.Map<Long, String> out = new java.util.HashMap<>();
        jdbc.query("SELECT id, void_reason FROM claim WHERE sheet_id = ? AND void_reason IS NOT NULL",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out.put(rs.getLong(1), rs.getString(2)), sheetId);
        return out;
    }

    /** Add a reason; false when it is already on the sheet's list. */
    public synchronized boolean add(String sheetId, String reason, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_void_reason WHERE sheet_id = ? AND reason = ?",
                Integer.class, sheetId, reason);
        if (n != null && n > 0) return false;
        jdbc.update("INSERT INTO sheet_void_reason (sheet_id, reason, added_by) VALUES (?, ?, ?)", sheetId, reason,
                user);
        return true;
    }
}
