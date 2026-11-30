package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Stores the rate of each grade on each sheet. */
@Repository
public class RateRepository {

    private static final RowMapper<RateResponse> ROW = (rs, n) -> new RateResponse(rs.getString("grade"),
            rs.getBigDecimal("rate").setScale(2).toPlainString());

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's rates, by grade; a grade with no rate is absent. */
    public List<RateResponse> list(String sheetId) {
        return jdbc.query("SELECT grade, rate FROM rate WHERE sheet_id = ? ORDER BY grade", ROW, sheetId);
    }

    /** Set (or replace) a grade's rate on the sheet. */
    public RateResponse set(String sheetId, String grade, BigDecimal rate) {
        jdbc.update("MERGE INTO rate (sheet_id, grade, rate) KEY (sheet_id, grade) VALUES (?, ?, ?)",
                sheetId, grade, rate);
        return new RateResponse(grade, rate.setScale(2).toPlainString());
    }
}
