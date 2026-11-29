package net.officefloor.hq.app.template;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for the claim templates on a sheet. */
@Repository
public class TemplateRepository {

    private final JdbcTemplate jdbc;

    public TemplateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The templates on the sheet, by name. */
    public List<TemplateResponse> list(String sheetId) {
        return jdbc.query("SELECT name, amount, note FROM claim_template WHERE sheet_id = ? ORDER BY name",
                (rs, n) -> new TemplateResponse(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(),
                        rs.getString(3)),
                sheetId);
    }

    /** The template of the name as it is stored now, if there is one. */
    public Optional<TemplateResponse> find(String sheetId, String name) {
        return jdbc.query("SELECT name, amount, note FROM claim_template WHERE sheet_id = ? AND name = ?",
                (rs, n) -> new TemplateResponse(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(),
                        rs.getString(3)),
                sheetId, name).stream().findFirst();
    }

    /** Saves the template, replacing one of the same name. */
    public void save(String sheetId, String name, BigDecimal amount, String note, String by) {
        int n = jdbc.update("UPDATE claim_template SET amount = ?, note = ?, saved_by = ? WHERE sheet_id = ? AND name = ?",
                amount, note, by, sheetId, name);
        if (n == 0) {
            jdbc.update("INSERT INTO claim_template (sheet_id, name, amount, note, saved_by) VALUES (?, ?, ?, ?, ?)",
                    sheetId, name, amount, note, by);
        }
    }
}
