package net.officefloor.hq.app.template;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for a sheet's claim templates. */
@Repository
public class TemplateRepository {

    private final JdbcTemplate jdbc;

    public TemplateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's templates, in the order first saved. */
    public List<ClaimTemplate> list(String sheetId) {
        return jdbc.query("SELECT name, amount, note FROM claim_template WHERE sheet_id = ? ORDER BY position",
                (rs, i) -> new ClaimTemplate(rs.getString("name"), rs.getBigDecimal("amount"), rs.getString("note")), sheetId);
    }

    /** The sheet's template of the name, if any. */
    public Optional<ClaimTemplate> find(String sheetId, String name) {
        return jdbc.query("SELECT name, amount, note FROM claim_template WHERE sheet_id = ? AND name = ?",
                (rs, i) -> new ClaimTemplate(rs.getString("name"), rs.getBigDecimal("amount"), rs.getString("note")),
                sheetId, name).stream().findFirst();
    }

    /** Save the template: a name already on the sheet has its amount and note replaced. */
    public void save(String sheetId, String name, BigDecimal amount, String note) {
        int updated = jdbc.update("UPDATE claim_template SET amount = ?, note = ? WHERE sheet_id = ? AND name = ?",
                amount, note, sheetId, name);
        if (updated == 0) {
            jdbc.update("INSERT INTO claim_template (sheet_id, name, amount, note, position) VALUES (?, ?, ?, ?,"
                    + " (SELECT COALESCE(MAX(position), 0) + 1 FROM claim_template WHERE sheet_id = ?))",
                    sheetId, name, amount, note, sheetId);
        }
    }
}
