package net.officefloor.hq.app.settings;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's claim templates, by name. */
@Repository
public class TemplateRepository {
    private final JdbcTemplate jdbc;

    public TemplateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's claim templates, by name. */
    public List<TemplateResponse> all(String sheetId) {
        return jdbc.query("SELECT name, amount, note FROM claim_template WHERE sheet_id = ? ORDER BY name",
                (rs, n) -> new TemplateResponse(rs.getString("name"), rs.getBigDecimal("amount").setScale(2).toPlainString(),
                        rs.getString("note")),
                sheetId);
    }

    /** The template of that name on the sheet; empty when there is none. */
    public Optional<TemplateResponse> find(String sheetId, String name) {
        return jdbc.query("SELECT name, amount, note FROM claim_template WHERE sheet_id = ? AND name = ?",
                (rs, n) -> new TemplateResponse(rs.getString("name"), rs.getBigDecimal("amount").setScale(2).toPlainString(),
                        rs.getString("note")),
                sheetId, name).stream().findFirst();
    }

    /** Save a template: a name already on the sheet is replaced. */
    public void save(String sheetId, String name, BigDecimal amount, String note) {
        int updated = jdbc.update("UPDATE claim_template SET amount = ?, note = ? WHERE sheet_id = ? AND name = ?",
                amount, note, sheetId, name);
        if (updated == 0) {
            jdbc.update("INSERT INTO claim_template (sheet_id, name, amount, note) VALUES (?, ?, ?, ?)", sheetId, name,
                    amount, note);
        }
    }
}
