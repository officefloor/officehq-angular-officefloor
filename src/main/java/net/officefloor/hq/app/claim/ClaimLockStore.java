package net.officefloor.hq.app.claim;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * The claims whose editor a user holds open, kept per sheet: a lock keeps every other user from opening
 * the claim's editor or saving it, until its holder saves or cancels the editor or the sheet's today
 * changes. A user holds at most one lock per person (opening another claim's editor of that person moves it).
 */
@Service
public class ClaimLockStore {

    private final JdbcTemplate jdbc;

    public ClaimLockStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The user holding the claim's lock; null when nobody does. */
    public String holder(String sheetId, long claimId) {
        List<String> found = jdbc.queryForList(
                "SELECT user_name FROM claim_lock WHERE sheet_id = ? AND claim_id = ? FOR UPDATE", String.class,
                sheetId, claimId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Lock the claim for the user, releasing the user's other lock on the same person's claims. */
    public void lock(String sheetId, Claim claim, String user) {
        jdbc.update("DELETE FROM claim_lock WHERE sheet_id = ? AND user_name = ? AND person_id = ?", sheetId, user,
                claim.personId());
        jdbc.update("DELETE FROM claim_lock WHERE sheet_id = ? AND claim_id = ?", sheetId, claim.id());
        jdbc.update("INSERT INTO claim_lock (sheet_id, claim_id, person_id, user_name) VALUES (?, ?, ?, ?)", sheetId,
                claim.id(), claim.personId(), user);
    }

    /** Release the claim's lock when the user holds it. */
    public void release(String sheetId, long claimId, String user) {
        jdbc.update("DELETE FROM claim_lock WHERE sheet_id = ? AND claim_id = ? AND user_name = ?", sheetId, claimId,
                user);
    }

    /** Release every lock on the sheet (its today changed). */
    public void releaseAll(String sheetId) {
        jdbc.update("DELETE FROM claim_lock WHERE sheet_id = ?", sheetId);
    }

    /** The ids of the claims on the sheet whose lock the user holds. */
    public List<Long> heldBy(String sheetId, String user) {
        return jdbc.queryForList("SELECT claim_id FROM claim_lock WHERE sheet_id = ? AND user_name = ? ORDER BY claim_id",
                Long.class, sheetId, user);
    }

    /** Remove every lock (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM claim_lock");
    }
}
