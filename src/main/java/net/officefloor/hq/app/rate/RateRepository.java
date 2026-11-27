package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's rate per grade. */
@Repository
public class RateRepository {

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's rates, by grade. */
    public List<RateResponse> list(String sheetId) {
        return jdbc.query("SELECT grade, pct FROM rate WHERE sheet_id = ? ORDER BY grade",
                (rs, n) -> new RateResponse(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString()),
                sheetId);
    }

    /** Set (or replace) a grade's rate on the sheet. */
    public void set(String sheetId, String grade, BigDecimal pct) {
        jdbc.update("MERGE INTO rate (sheet_id, grade, pct) KEY (sheet_id, grade) VALUES (?, ?, ?)",
                sheetId, grade, pct);
    }
}
