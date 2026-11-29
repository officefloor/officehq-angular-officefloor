package net.officefloor.hq.app.rate;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Data access for the rates of the grades on a sheet. */
@Repository
public class RateRepository {

    private static final RowMapper<Rate> ROW = (rs, n) -> new Rate(rs.getString("sheet_id"),
            rs.getString("grade"), rs.getBigDecimal("pct"));

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Whether the sheet has been loaded (and so exists). */
    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** The rates set on the sheet, by grade. */
    public List<Rate> list(String sheetId) {
        return jdbc.query("SELECT sheet_id, grade, pct FROM rate WHERE sheet_id = ? ORDER BY grade", ROW, sheetId);
    }

    /** Sets the grade's rate, replacing any it had. */
    public Rate set(String sheetId, String grade, java.math.BigDecimal pct, String by) {
        int n = jdbc.update("UPDATE rate SET pct = ?, set_by = ?, set_at = CURRENT_TIMESTAMP WHERE sheet_id = ? AND grade = ?",
                pct, by, sheetId, grade);
        if (n == 0) {
            jdbc.update("INSERT INTO rate (sheet_id, grade, pct, set_by) VALUES (?, ?, ?, ?)", sheetId, grade, pct, by);
        }
        return new Rate(sheetId, grade, pct);
    }
}
