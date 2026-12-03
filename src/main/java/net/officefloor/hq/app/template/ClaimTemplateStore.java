package net.officefloor.hq.app.template;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored claim templates: per sheet, each name at most once, listed in the order first saved. */
@Service
public class ClaimTemplateStore {

    private final JdbcTemplate jdbc;

    public ClaimTemplateStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's templates in the order first saved. */
    public List<ClaimTemplate> list(String sheetId) {
        return jdbc.query("SELECT name, amount, note FROM claim_template WHERE sheet_id = ? ORDER BY seq",
                (rs, i) -> new ClaimTemplate(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(), rs.getString(3)),
                sheetId);
    }

    /** The template of this name, or null when the sheet has none. */
    public ClaimTemplate find(String sheetId, String name) {
        List<ClaimTemplate> hit = jdbc.query(
                "SELECT name, amount, note FROM claim_template WHERE sheet_id = ? AND name = ?",
                (rs, i) -> new ClaimTemplate(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(), rs.getString(3)),
                sheetId, name);
        return hit.isEmpty() ? null : hit.get(0);
    }

    /** Save a template: a new name is added at the end; a name already saved has its amount and note replaced. */
    public ClaimTemplate save(String sheetId, ClaimTemplate template) {
        int updated = jdbc.update("UPDATE claim_template SET amount = ?, note = ? WHERE sheet_id = ? AND name = ?",
                new java.math.BigDecimal(template.amount()), template.note(), sheetId, template.name());
        if (updated == 0) {
            Long seq = jdbc.queryForObject(
                    "SELECT COALESCE(MAX(seq), 0) + 1 FROM claim_template WHERE sheet_id = ?", Long.class, sheetId);
            jdbc.update("INSERT INTO claim_template (sheet_id, name, amount, note, seq) VALUES (?, ?, ?, ?, ?)",
                    sheetId, template.name(), new java.math.BigDecimal(template.amount()), template.note(), seq);
        }
        return template;
    }
}
