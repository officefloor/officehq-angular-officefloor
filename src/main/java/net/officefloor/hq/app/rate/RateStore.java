package net.officefloor.hq.app.rate;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's rates: per grade, one per from-date (NULL: from the beginning of time). */
@Repository
public class RateStore {

    private final JdbcTemplate jdbc;

    public RateStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Rate> list(String sheetId) {
        return jdbc.query("SELECT grade, rate_bp, from_date, to_date FROM rate WHERE sheet_id = ?"
                + " ORDER BY grade, from_date NULLS FIRST",
                (rs, i) -> {
                    Date from = rs.getDate("from_date");
                    Date to = rs.getDate("to_date");
                    return new Rate(rs.getString("grade"), Rate.percent(rs.getLong("rate_bp")),
                            from == null ? null : from.toLocalDate().toString(),
                            to == null ? null : to.toLocalDate().toString());
                }, sheetId);
    }

    /** Set the grade's rate from the date on the sheet, replacing one with the same grade and from-date. */
    public synchronized Rate set(String sheetId, RateInput in) {
        Date from = in.from() == null ? null : Date.valueOf(in.from());
        Date to = in.to() == null ? null : Date.valueOf(in.to());
        int n = jdbc.update("UPDATE rate SET rate_bp = ?, to_date = ?, set_by = ?, set_at = CURRENT_TIMESTAMP"
                + " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                in.bp(), to, in.user(), sheetId, in.grade(), from);
        if (n == 0) {
            jdbc.update("INSERT INTO rate (sheet_id, grade, rate_bp, set_by, set_at, from_date, to_date)"
                    + " VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, ?, ?)", sheetId, in.grade(), in.bp(), in.user(), from, to);
        }
        LocalDate f = in.from();
        return new Rate(in.grade(), Rate.percent(in.bp()), f == null ? null : f.toString(),
                in.to() == null ? null : in.to().toString());
    }
}
