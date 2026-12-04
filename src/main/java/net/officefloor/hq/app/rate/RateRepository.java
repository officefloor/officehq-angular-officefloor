package net.officefloor.hq.app.rate;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's rate for each grade. */
@Repository
public class RateRepository {

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's rates, by grade. */
    public List<Rate> list(String sheetId) {
        return jdbc.query("SELECT sheet_id, grade, rate_bp FROM rate WHERE sheet_id = ? ORDER BY grade",
                (rs, i) -> new Rate(rs.getString("sheet_id"), rs.getString("grade"), rs.getLong("rate_bp")),
                sheetId);
    }

    /** Sets (or replaces) a grade's rate on the sheet. */
    public Rate set(String sheetId, String grade, long basisPoints) {
        jdbc.update("MERGE INTO rate (sheet_id, grade, rate_bp) KEY (sheet_id, grade) VALUES (?, ?, ?)",
                sheetId, grade, basisPoints);
        return new Rate(sheetId, grade, basisPoints);
    }
}
