package net.officefloor.hq.app.rate;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored rates, one per grade per sheet. */
@Service
public class RateStore {

    private final JdbcTemplate jdbc;

    public RateStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's rates, by grade. */
    public List<Rate> list(String sheetId) {
        return jdbc.query("SELECT grade, rate FROM grade_rate WHERE sheet_id = ? ORDER BY grade",
                (rs, i) -> new Rate(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString()), sheetId);
    }

    /** Set (or replace) a grade's rate. */
    public Rate set(String sheetId, RateFields fields) {
        jdbc.update("MERGE INTO grade_rate (sheet_id, grade, rate) KEY (sheet_id, grade) VALUES (?, ?, ?)",
                sheetId, fields.grade(), fields.rate());
        return new Rate(fields.grade(), fields.rate().toPlainString());
    }

    /** Remove every rate (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM grade_rate");
    }
}
