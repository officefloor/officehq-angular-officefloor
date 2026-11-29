package net.officefloor.hq.app.rate;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Data access for the rates of the grades on a sheet. */
@Repository
public class RateRepository {

    private static final RowMapper<Rate> ROW = (rs, n) -> new Rate(rs.getString("sheet_id"),
            rs.getString("grade"), rs.getBigDecimal("pct"), rs.getObject("from_date", java.time.LocalDate.class),
            rs.getObject("to_date", java.time.LocalDate.class));

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Whether the sheet has been loaded (and so exists). */
    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** The rates set on the sheet, by grade and then from-date (no from-date first). */
    public List<Rate> list(String sheetId) {
        return jdbc.query("SELECT sheet_id, grade, pct, from_date, to_date FROM rate WHERE sheet_id = ?"
                + " ORDER BY grade, from_date NULLS FIRST", ROW, sheetId);
    }

    /**
     * Sets the grade's rate from the from-date (null for the beginning of time) through the to-date
     * (null for no end), replacing any it had from then.
     */
    public Rate set(String sheetId, String grade, java.math.BigDecimal pct, java.time.LocalDate from,
            java.time.LocalDate to, String by) {
        int n = jdbc.update("UPDATE rate SET pct = ?, to_date = ?, set_by = ?, set_at = CURRENT_TIMESTAMP"
                + " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                pct, to, by, sheetId, grade, from);
        if (n == 0) {
            jdbc.update("INSERT INTO rate (sheet_id, grade, pct, from_date, to_date, set_by) VALUES (?, ?, ?, ?, ?, ?)",
                    sheetId, grade, pct, from, to, by);
        }
        jdbc.update("INSERT INTO rate_log (sheet_id, grade, pct, from_date, to_date, made_on)"
                + " SELECT ?, ?, ?, ?, ?, today FROM sheet WHERE id = ?", sheetId, grade, pct, from, to, sheetId);
        return new Rate(sheetId, grade, pct, from, to);
    }
}
