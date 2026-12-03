package net.officefloor.hq.app.voidreason;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * The stored void reasons: per sheet, each (trimmed) reason at most once, listed in the order added; and the
 * reason each claim was voided with.
 */
@Service
public class VoidReasonStore {

    private final JdbcTemplate jdbc;

    public VoidReasonStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's reasons in the order added, each with the count of its VOID claims voided with it. */
    public List<VoidReason> list(String sheetId) {
        return jdbc.query("SELECT r.reason, (SELECT COUNT(*) FROM claim_void_reason v JOIN claim c"
                + " ON c.id = v.claim_id AND c.sheet_id = v.sheet_id"
                + " WHERE v.sheet_id = r.sheet_id AND v.reason = r.reason AND c.status = ?)"
                + " FROM void_reason r WHERE r.sheet_id = ? ORDER BY r.seq",
                (rs, i) -> new VoidReason(rs.getString(1), rs.getInt(2)), ClaimStatus.VOID, sheetId);
    }

    /** Whether the sheet's list has any reason. */
    public boolean any(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM void_reason WHERE sheet_id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** Whether the reason is on the sheet's list. */
    public boolean has(String sheetId, String reason) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM void_reason WHERE sheet_id = ? AND reason = ?",
                Integer.class, sheetId, reason);
        return n != null && n > 0;
    }

    /** Add a reason; refused (nothing written) when it is already on the sheet's list. */
    public VoidReason add(String sheetId, String reason) throws InvalidSheetRequestException {
        if (has(sheetId, reason)) {
            throw new InvalidSheetRequestException("\"" + reason + "\" is already a void reason.");
        }
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM void_reason WHERE sheet_id = ?",
                Long.class, sheetId);
        jdbc.update("INSERT INTO void_reason (sheet_id, reason, seq) VALUES (?, ?, ?)", sheetId, reason, seq);
        return new VoidReason(reason, 0);
    }

    /** Record the reason a claim was voided with. */
    public void voided(String sheetId, long claimId, String reason) {
        jdbc.update("DELETE FROM claim_void_reason WHERE sheet_id = ? AND claim_id = ?", sheetId, claimId);
        jdbc.update("INSERT INTO claim_void_reason (sheet_id, claim_id, reason) VALUES (?, ?, ?)", sheetId, claimId,
                reason);
    }
}
