package net.officefloor.hq.app.claim;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's claim templates. */
@Repository
public class TemplateStore {

    private final JdbcTemplate jdbc;

    public TemplateStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's templates, by name. */
    public List<ClaimTemplate> list(String sheetId) {
        return jdbc.query("SELECT name, cents, note FROM claim_template WHERE sheet_id = ? ORDER BY name",
                (rs, i) -> new ClaimTemplate(rs.getString(1), Claim.money(rs.getLong(2)), rs.getString(3)), sheetId);
    }

    /** The named template as it is now; null when there is none. */
    public ClaimTemplate find(String sheetId, String name) {
        List<ClaimTemplate> found = jdbc.query(
                "SELECT name, cents, note FROM claim_template WHERE sheet_id = ? AND name = ?",
                (rs, i) -> new ClaimTemplate(rs.getString(1), Claim.money(rs.getLong(2)), rs.getString(3)), sheetId,
                name);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Save a template, replacing the one of the same name. */
    public synchronized void save(String sheetId, String name, long cents, String note, String user) {
        int n = jdbc.update("UPDATE claim_template SET cents = ?, note = ?, saved_by = ? WHERE sheet_id = ? AND name = ?",
                cents, note, user, sheetId, name);
        if (n == 0)
            jdbc.update("INSERT INTO claim_template (sheet_id, name, cents, note, saved_by) VALUES (?, ?, ?, ?, ?)",
                    sheetId, name, cents, note, user);
    }
}
