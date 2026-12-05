package net.officefloor.hq.app.claim;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * The claims locked by an open editor: a claim's editor, once opened, locks it for every other user until it is
 * saved or cancelled, or the sheet's today changes.
 */
@Service
public class ClaimLocks {
    private final JdbcTemplate jdbc;

    public ClaimLocks(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The user holding the claim's lock; null when it is not locked. */
    public String lockedBy(String sheetId, long claimId) {
        List<String> found = jdbc.queryForList("SELECT locked_by FROM claim_lock WHERE sheet_id = ? AND claim_id = ?",
                String.class, sheetId, claimId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Who holds each locked claim on the sheet, by claim id. */
    public Map<Long, String> bySheet(String sheetId) {
        Map<Long, String> out = new HashMap<>();
        jdbc.query("SELECT claim_id, locked_by FROM claim_lock WHERE sheet_id = ?",
                rs -> {
                    out.put(rs.getLong("claim_id"), rs.getString("locked_by"));
                }, sheetId);
        return out;
    }

    /** Locks the claim for the user (taking over any lock the user already holds on it). */
    public void lock(String sheetId, long claimId, String user) {
        jdbc.update("MERGE INTO claim_lock (claim_id, sheet_id, locked_by) KEY (claim_id) VALUES (?, ?, ?)",
                claimId, sheetId, user);
    }

    /** Releases the claim's lock, whoever holds it. */
    public void release(String sheetId, long claimId) {
        jdbc.update("DELETE FROM claim_lock WHERE sheet_id = ? AND claim_id = ?", sheetId, claimId);
    }

    /** Releases the claim's lock when the user holds it. */
    public void releaseHeld(String sheetId, long claimId, String user) {
        jdbc.update("DELETE FROM claim_lock WHERE sheet_id = ? AND claim_id = ? AND locked_by = ?", sheetId, claimId,
                user);
    }

    /** Releases every lock on the sheet. */
    public void releaseAll(String sheetId) {
        jdbc.update("DELETE FROM claim_lock WHERE sheet_id = ?", sheetId);
    }
}
