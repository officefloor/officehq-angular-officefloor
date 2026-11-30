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
        Date to = rs.getDate("to_date");
        return new RateResponse(rs.getString("grade"), rs.getBigDecimal("rate").setScale(2).toPlainString(),
                from == null ? null : from.toLocalDate().toString(), to == null ? null : to.toLocalDate().toString(), null);
    };

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's rates, by grade then from-date (the one from the start first). */
    public List<RateResponse> list(String sheetId) {
        return jdbc.query("SELECT grade, rate, from_date, to_date FROM rate WHERE sheet_id = ? "
                + "ORDER BY grade, from_date NULLS FIRST", ROW, sheetId);
    }

    /** Set (or replace) a grade's rate for a from-date (null: from the beginning of time), through a to-date (null: no end). */
    public RateResponse set(String sheetId, String grade, BigDecimal rate, LocalDate from, LocalDate to) {
        Date fromDate = from == null ? null : Date.valueOf(from);
        Date toDate = to == null ? null : Date.valueOf(to);
        int updated = jdbc.update("UPDATE rate SET rate = ?, to_date = ? WHERE sheet_id = ? AND grade = ? "
                + "AND from_date IS NOT DISTINCT FROM CAST(? AS DATE)", rate, toDate, sheetId, grade, fromDate);
        if (updated == 0) {
            jdbc.update("INSERT INTO rate (sheet_id, grade, rate, from_date, to_date) VALUES (?, ?, ?, ?, ?)",
                    sheetId, grade, rate, fromDate, toDate);
        }
        return new RateResponse(grade, rate.setScale(2).toPlainString(), from == null ? null : from.toString(),
                to == null ? null : to.toString(), null);
    }

    /** How many levels up the parents a grade with no rate in force on a date looks for one. */
    public static final int PARENT_LEVELS = 3;

    /** The rates of the sheet's parent, its parent's parent and so on, up to three levels up, each marked with its level. */
    public List<RateResponse> inherited(String sheetId) {
        List<RateResponse> out = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>(List.of(sheetId));
        String current = sheetId;
        for (int level = 1; level <= PARENT_LEVELS; level++) {
            List<String> parent = jdbc.queryForList("SELECT parent_id FROM sheet_parent WHERE child_id = ?", String.class,
                    current);
            if (parent.isEmpty() || !seen.add(parent.get(0))) {
                break;
            }
            current = parent.get(0);
            for (RateResponse r : list(current)) {
                out.add(r.at(level));
            }
        }
        return out;
    }

    /** The sheet's own rates followed by those inherited from its parents: what its dues are worked from. */
    public List<RateResponse> effective(String sheetId) {
        List<RateResponse> out = new java.util.ArrayList<>(list(sheetId));
        out.addAll(inherited(sheetId));
        return out;
    }
}
