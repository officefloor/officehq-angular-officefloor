package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's rates per grade and from-date. */
@Repository
public class RateRepository {

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's rates, by grade, then by from-date (no from-date first). */
    public List<RateResponse> list(String sheetId) {
        return jdbc.query(
                "SELECT grade, pct, from_date, to_date FROM rate WHERE sheet_id = ? ORDER BY grade, from_date NULLS FIRST",
                (rs, n) -> new RateResponse(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(),
                        rs.getDate(3) == null ? null : rs.getDate(3).toLocalDate().toString(),
                        rs.getDate(4) == null ? null : rs.getDate(4).toLocalDate().toString()),
                sheetId);
    }

    /** Set (or replace) a grade's rate from a date (null: from the beginning of time) through an optional to-date on the sheet. */
    public void set(String sheetId, String grade, LocalDate from, LocalDate to, BigDecimal pct) {
        Date fromDate = from == null ? null : Date.valueOf(from);
        Date toDate = to == null ? null : Date.valueOf(to);
        int changed = jdbc.update(
                "UPDATE rate SET pct = ?, to_date = ? WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                pct, toDate, sheetId, grade, fromDate);
        if (changed == 0)
            jdbc.update("INSERT INTO rate (sheet_id, grade, pct, from_date, to_date) VALUES (?, ?, ?, ?, ?)",
                    sheetId, grade, pct, fromDate, toDate);
    }
}
