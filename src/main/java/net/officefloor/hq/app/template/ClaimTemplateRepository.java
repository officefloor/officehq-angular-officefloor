package net.officefloor.hq.app.template;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's claim templates. */
@Repository
public class ClaimTemplateRepository {

    private final JdbcTemplate jdbc;

    public ClaimTemplateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's templates, by name. */
    public List<ClaimTemplate> list(String sheetId) {
        return jdbc.query("SELECT name, amount, note FROM claim_template WHERE sheet_id = ? ORDER BY name",
                (rs, i) -> new ClaimTemplate(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(), rs.getString(3)),
                sheetId);
    }

    /** The named template, or null when the sheet has none by that name. */
    public ClaimTemplate find(String sheetId, String name) {
        List<ClaimTemplate> found = jdbc.query(
                "SELECT name, amount, note FROM claim_template WHERE sheet_id = ? AND name = ?",
                (rs, i) -> new ClaimTemplate(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(), rs.getString(3)),
                sheetId, name);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Save the named template, replacing one of that name. */
    public void save(String sheetId, String name, BigDecimal amount, String note) {
        int n = jdbc.update("UPDATE claim_template SET amount = ?, note = ? WHERE sheet_id = ? AND name = ?",
                amount, note, sheetId, name);
        if (n == 0)
            jdbc.update("INSERT INTO claim_template (sheet_id, name, amount, note) VALUES (?, ?, ?, ?)",
                    sheetId, name, amount, note);
    }
}
