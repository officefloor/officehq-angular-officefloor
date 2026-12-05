package net.officefloor.hq.app.template;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's claim templates, one per name. */
@Repository
public class TemplateRepository {

    private final JdbcTemplate jdbc;

    public TemplateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's templates, by name. */
    public List<Template> list(String sheetId) {
        return jdbc.query("SELECT sheet_id, name, amount_cents, note FROM claim_template WHERE sheet_id = ? ORDER BY name",
                (rs, i) -> new Template(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getString(4)), sheetId);
    }

    /** The sheet's template of the name, or null when there is none. */
    public Template find(String sheetId, String name) {
        List<Template> found = jdbc.query(
                "SELECT sheet_id, name, amount_cents, note FROM claim_template WHERE sheet_id = ? AND name = ?",
                (rs, i) -> new Template(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getString(4)), sheetId, name);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Saves the template, replacing the sheet's template of the same name. */
    public void save(Template t) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", t.sheetId());
        int updated = jdbc.update("UPDATE claim_template SET amount_cents = ?, note = ? WHERE sheet_id = ? AND name = ?",
                t.amountCents(), t.note(), t.sheetId(), t.name());
        if (updated == 0) {
            jdbc.update("INSERT INTO claim_template (sheet_id, name, amount_cents, note) VALUES (?, ?, ?, ?)",
                    t.sheetId(), t.name(), t.amountCents(), t.note());
        }
    }
}
