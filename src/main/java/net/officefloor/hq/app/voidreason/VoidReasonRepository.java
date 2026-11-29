package net.officefloor.hq.app.voidreason;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for the void reasons on a sheet and the reason each claim was voided with. */
@Repository
public class VoidReasonRepository {

    private final JdbcTemplate jdbc;

    public VoidReasonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A reason as it is compared for repeats: ignoring case. */
    public static String key(String reason) {
        return reason.toLowerCase(Locale.ROOT);
    }

    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** The reasons on the sheet, in the order added. */
    public List<String> reasons(String sheetId) {
        return jdbc.queryForList("SELECT reason FROM void_reason WHERE sheet_id = ? ORDER BY id", String.class, sheetId);
    }

    /** The reasons on the sheet with the count of VOID claims voided with each, in the order added. */
    public List<VoidReasonResponse> list(String sheetId) {
        return jdbc.query("SELECT r.reason, (SELECT COUNT(*) FROM claim_void v JOIN claim c ON c.id = v.claim_id"
                + " WHERE v.sheet_id = r.sheet_id AND v.reason = r.reason AND c.status = 'VOID') AS n"
                + " FROM void_reason r WHERE r.sheet_id = ? ORDER BY r.id",
                (rs, n) -> new VoidReasonResponse(rs.getString(1), rs.getInt(2)), sheetId);
    }

    /** The reasons as they stood at the end of the date, each with the claims voided with it by then. */
    public List<VoidReasonResponse> listAsOf(String sheetId, LocalDate date) {
        java.sql.Date on = java.sql.Date.valueOf(date);
        return jdbc.query("SELECT r.reason, (SELECT COUNT(*) FROM claim_void v"
                + " WHERE v.sheet_id = r.sheet_id AND v.reason = r.reason AND v.made_on <= ?) AS n"
                + " FROM void_reason r WHERE r.sheet_id = ? AND r.added_on <= ? ORDER BY r.id",
                (rs, n) -> new VoidReasonResponse(rs.getString(1), rs.getInt(2)), on, sheetId, on);
    }

    public boolean exists(String sheetId, String reason) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM void_reason WHERE sheet_id = ? AND reason_key = ?",
                Integer.class, sheetId, key(reason));
        return n != null && n > 0;
    }

    /** Adds the reason, made on the sheet's today. */
    public void add(String sheetId, String reason, String by) {
        jdbc.update("INSERT INTO void_reason (sheet_id, reason, reason_key, added_by, added_on)"
                + " SELECT ?, ?, ?, ?, today FROM sheet WHERE id = ?", sheetId, reason, key(reason), by, sheetId);
    }

    /** Records the reason the claim was voided with, made on the sheet's today. */
    public void recordVoid(String sheetId, long claimId, String reason) {
        jdbc.update("DELETE FROM claim_void WHERE sheet_id = ? AND claim_id = ?", sheetId, claimId);
        jdbc.update("INSERT INTO claim_void (sheet_id, claim_id, reason, made_on) SELECT ?, ?, ?, today FROM sheet WHERE id = ?",
                sheetId, claimId, reason, sheetId);
    }
}
