package net.officefloor.hq.app.rate;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's rate per grade. */
@Repository
public class RateStore {

    private final JdbcTemplate jdbc;

    public RateStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Rate> list(String sheetId) {
        return jdbc.query("SELECT grade, rate_bp FROM rate WHERE sheet_id = ? ORDER BY grade",
                (rs, i) -> new Rate(rs.getString("grade"), Rate.percent(rs.getLong("rate_bp"))), sheetId);
    }

    /** Set (or replace) the grade's rate on the sheet. */
    public Rate set(String sheetId, RateInput in) {
        jdbc.update("MERGE INTO rate (sheet_id, grade, rate_bp, set_by, set_at) KEY (sheet_id, grade)"
                + " VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)", sheetId, in.grade(), in.bp(), in.user());
        return new Rate(in.grade(), Rate.percent(in.bp()));
    }
}
