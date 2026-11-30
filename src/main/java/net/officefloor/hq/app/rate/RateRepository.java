package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Stores the rates of each grade on each sheet: at most one per grade and from-date. */
@Repository
public class RateRepository {

    private static final RowMapper<RateResponse> ROW = (rs, n) -> {
        Date from = rs.getDate("from_date");
        return new RateResponse(rs.getString("grade"), rs.getBigDecimal("rate").setScale(2).toPlainString(),
                from == null ? null : from.toLocalDate().toString());
    };

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's rates, by grade then from-date (the one from the start first). */
    public List<RateResponse> list(String sheetId) {
        return jdbc.query("SELECT grade, rate, from_date FROM rate WHERE sheet_id = ? "
                + "ORDER BY grade, from_date NULLS FIRST", ROW, sheetId);
    }

    /** Set (or replace) a grade's rate for a from-date (null: from the beginning of time). */
    public RateResponse set(String sheetId, String grade, BigDecimal rate, LocalDate from) {
        Date fromDate = from == null ? null : Date.valueOf(from);
        int updated = jdbc.update("UPDATE rate SET rate = ? WHERE sheet_id = ? AND grade = ? "
                + "AND from_date IS NOT DISTINCT FROM CAST(? AS DATE)", rate, sheetId, grade, fromDate);
        if (updated == 0) {
            jdbc.update("INSERT INTO rate (sheet_id, grade, rate, from_date) VALUES (?, ?, ?, ?)",
                    sheetId, grade, rate, fromDate);
        }
        return new RateResponse(grade, rate.setScale(2).toPlainString(), from == null ? null : from.toString());
    }
}
