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

    /** How many levels of parent sheets a rate is taken from. */
    public static final int MAX_LEVEL = 3;

    /** The sheet's own rates (level 0), then those of its parent, its parent's parent and so up to
     * {@link #MAX_LEVEL} levels up, each tagged with its level. */
    public List<RateResponse> effective(String sheetId) {
        List<RateResponse> out = new java.util.ArrayList<>(list(sheetId));
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(sheetId);
        String current = sheetId;
        for (int level = 1; level <= MAX_LEVEL; level++) {
            List<String> found = jdbc.queryForList(
                    "SELECT setting_val FROM sheet_setting WHERE sheet_id = ? AND setting_key = 'parent'", String.class, current);
            current = found.isEmpty() ? null : found.get(0);
            if (current == null || current.isEmpty() || !seen.add(current)) break;
            for (RateResponse r : list(current))
                out.add(new RateResponse(r.grade(), r.pct(), r.from(), r.to(), level, r.version()));
        }
        return out;
    }

    /** The sheet's rates, by grade, then by from-date (no from-date first). */
    public List<RateResponse> list(String sheetId) {
        return jdbc.query(
                "SELECT grade, pct, from_date, to_date, version FROM rate WHERE sheet_id = ? ORDER BY grade, from_date NULLS FIRST",
                (rs, n) -> new RateResponse(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(),
                        rs.getDate(3) == null ? null : rs.getDate(3).toLocalDate().toString(),
                        rs.getDate(4) == null ? null : rs.getDate(4).toLocalDate().toString(), 0, rs.getInt(5)),
                sheetId);
    }

    /**
     * Set a grade's rate from a date (null: from the beginning of time) through an optional to-date on the sheet.
     * When the grade and from-date already have a rate, the value it replaces is kept as an older version and
     * the new value becomes the newest version. Returns the rate's version count after the set.
     */
    public int set(String sheetId, String grade, LocalDate from, LocalDate to, BigDecimal pct) {
        Date fromDate = from == null ? null : Date.valueOf(from);
        Date toDate = to == null ? null : Date.valueOf(to);
        jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, pct, to_date)"
                + " SELECT sheet_id, grade, from_date, version, pct, to_date FROM rate"
                + " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                sheetId, grade, fromDate);
        int changed = jdbc.update(
                "UPDATE rate SET pct = ?, to_date = ?, version = version + 1"
                        + " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                pct, toDate, sheetId, grade, fromDate);
        if (changed == 0) {
            jdbc.update("INSERT INTO rate (sheet_id, grade, pct, from_date, to_date, version) VALUES (?, ?, ?, ?, ?, 1)",
                    sheetId, grade, pct, fromDate, toDate);
            return 1;
        }
        Integer v = jdbc.queryForObject(
                "SELECT version FROM rate WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                Integer.class, sheetId, grade, fromDate);
        return v == null ? 1 : v;
    }
}
