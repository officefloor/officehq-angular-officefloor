package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Stores the rates of each grade on each sheet: at most one in force per grade and from-date (the newest version; older versions are kept in rate_version). */
@Repository
public class RateRepository {

    private static final RowMapper<RateResponse> ROW = (rs, n) -> {
        Date from = rs.getDate("from_date");
        Date to = rs.getDate("to_date");
        return new RateResponse(rs.getString("grade"), rs.getBigDecimal("rate").setScale(2).toPlainString(),
                from == null ? null : from.toLocalDate().toString(), to == null ? null : to.toLocalDate().toString(), null, rs.getInt("version"),
                (Long) rs.getObject("forward_after", Long.class), (Long) rs.getObject("kept_through", Long.class));
    };

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's rates, by grade then from-date (the one from the start first). */
    public List<RateResponse> list(String sheetId) {
        return jdbc.query("SELECT grade, rate, from_date, to_date, version, forward_after, CAST(NULL AS BIGINT) AS kept_through "
                + "FROM rate WHERE sheet_id = ? ORDER BY grade, from_date NULLS FIRST", ROW, sheetId);
    }

    /** The sheet's older versions still kept for the claims added before a forward-only rate replaced them. */
    public List<RateResponse> kept(String sheetId) {
        return jdbc.query("SELECT grade, rate, from_date, to_date, version, forward_after, kept_through FROM rate_version "
                + "WHERE sheet_id = ? AND kept_through IS NOT NULL ORDER BY grade, from_date NULLS FIRST, version", ROW, sheetId);
    }

    /** The sheet's rates and the older versions it keeps (see {@link #kept}). */
    private List<RateResponse> withKept(String sheetId) {
        List<RateResponse> out = new java.util.ArrayList<>(list(sheetId));
        out.addAll(kept(sheetId));
        return out;
    }

    /**
     * Set (or replace) a grade's rate for a from-date (null: from the beginning of time), through a to-date (null: no
     * end). A forward-only rate applies only to the claims added after it is saved; the version it replaces is kept
     * for the claims added before. A rate that is not forward-only applies to every claim, and no older version of it
     * is kept for any.
     */
    public RateResponse set(String sheetId, String grade, BigDecimal rate, LocalDate from, LocalDate to, boolean forward) {
        Long after = forward ? jdbc.queryForObject("SELECT NEXT VALUE FOR claim_added_seq", Long.class) : null;
        Date fromDate = from == null ? null : Date.valueOf(from);
        Date toDate = to == null ? null : Date.valueOf(to);
        java.util.List<Integer> current = jdbc.queryForList("SELECT version FROM rate WHERE sheet_id = ? AND grade = ? "
                + "AND from_date IS NOT DISTINCT FROM CAST(? AS DATE)", Integer.class, sheetId, grade, fromDate);
        int version = 1;
        if (current.isEmpty()) {
            jdbc.update("INSERT INTO rate (sheet_id, grade, rate, from_date, to_date, version, forward_after) "
                    + "VALUES (?, ?, ?, ?, ?, 1, ?)", sheetId, grade, rate, fromDate, toDate, after);
        } else {
            if (!forward) {
                // applies to every claim: no older version is kept for any
                jdbc.update("UPDATE rate_version SET kept_through = NULL WHERE sheet_id = ? AND grade = ? "
                        + "AND from_date IS NOT DISTINCT FROM CAST(? AS DATE)", sheetId, grade, fromDate);
            }
            // keep the value it replaces as an older version (still applying to the claims added before a forward-only one)
            jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, rate, to_date, forward_after, kept_through) "
                    + "SELECT sheet_id, grade, from_date, version, rate, to_date, forward_after, CAST(? AS BIGINT) FROM rate "
                    + "WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM CAST(? AS DATE)",
                    after, sheetId, grade, fromDate);
            version = current.get(0) + 1;
            jdbc.update("UPDATE rate SET rate = ?, to_date = ?, version = ?, forward_after = ? WHERE sheet_id = ? AND grade = ? "
                    + "AND from_date IS NOT DISTINCT FROM CAST(? AS DATE)", rate, toDate, version, after, sheetId, grade, fromDate);
        }
        return new RateResponse(grade, rate.setScale(2).toPlainString(), from == null ? null : from.toString(),
                to == null ? null : to.toString(), null, version, after, null);
    }

    /** How many levels up the parents a grade with no rate in force on a date looks for one. */
    public static final int PARENT_LEVELS = 3;

    /** The rates of the sheet's parent, its parent's parent and so on, up to three levels up, each marked with its level (with the older versions each keeps). */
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
            for (RateResponse r : withKept(current)) {
                out.add(r.at(level));
            }
        }
        return out;
    }

    /** The sheet's own rates followed by those inherited from its parents: what its dues are worked from. */
    public List<RateResponse> effective(String sheetId) {
        List<RateResponse> out = new java.util.ArrayList<>(withKept(sheetId));
        out.addAll(inherited(sheetId));
        return out;
    }
}
