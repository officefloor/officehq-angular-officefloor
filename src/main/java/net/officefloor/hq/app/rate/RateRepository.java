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

    /**
     * Withdraw the newest version of a grade's rate for a from-date (null: from the start): the version before it,
     * when there is one, is in force again (for every claim it applied to before); with none the rate is gone.
     * False when the grade has no rate for that from-date.
     */
    public boolean withdraw(String sheetId, String grade, LocalDate from) {
        Date fromDate = from == null ? null : Date.valueOf(from);
        String same = "sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM CAST(? AS DATE)";
        int removed = jdbc.update("DELETE FROM rate WHERE " + same, sheetId, grade, fromDate);
        if (removed == 0) {
            return false;
        }
        List<Integer> previous = jdbc.queryForList("SELECT MAX(version) FROM rate_version WHERE " + same,
                Integer.class, sheetId, grade, fromDate);
        if (!previous.isEmpty() && previous.get(0) != null) {
            int version = previous.get(0);
            jdbc.update("INSERT INTO rate (sheet_id, grade, rate, from_date, to_date, version, forward_after) "
                    + "SELECT sheet_id, grade, rate, from_date, to_date, version, forward_after FROM rate_version "
                    + "WHERE " + same + " AND version = ?", sheetId, grade, fromDate, version);
            jdbc.update("DELETE FROM rate_version WHERE " + same + " AND version = ?", sheetId, grade, fromDate, version);
        }
        return true;
    }

    /** How many levels up the parents a grade with no rate in force on a date looks for one. */
    public static final int PARENT_LEVELS = 3;

    /**
     * The sheets a grade with no rate in force on the sheet falls back to, in order: its parent, its parent's parent
     * and so on up to three levels up; then the sheet it was cloned from, that sheet's parents and so on up its own
     * parents and source. A sheet already met is not taken again.
     */
    public List<String> fallbacks(String sheetId) {
        List<String> out = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>(List.of(sheetId));
        String from = sheetId;
        while (from != null) {
            String current = from;
            for (int level = 1; level <= PARENT_LEVELS; level++) {
                List<String> parent = jdbc.queryForList("SELECT parent_id FROM sheet_parent WHERE child_id = ?",
                        String.class, current);
                if (parent.isEmpty() || !seen.add(parent.get(0))) {
                    break;
                }
                current = parent.get(0);
                out.add(current);
            }
            List<String> source = jdbc.queryForList("SELECT source_id FROM sheet_source WHERE clone_id = ?",
                    String.class, from);
            from = source.isEmpty() || !seen.add(source.get(0)) ? null : source.get(0);
            if (from != null) {
                out.add(from);
            }
        }
        return out;
    }

    /** Record the sheet a clone was made from. */
    public void setSource(String cloneId, String sourceId) {
        jdbc.update("DELETE FROM sheet_source WHERE clone_id = ?", cloneId);
        jdbc.update("INSERT INTO sheet_source (clone_id, source_id) VALUES (?, ?)", cloneId, sourceId);
    }

    /**
     * The rates of the sheets the sheet falls back to (see {@link #fallbacks}), each marked with its place in that
     * order as its level (1: the first fallen back to), with the older versions each keeps.
     */
    public List<RateResponse> inherited(String sheetId) {
        List<RateResponse> out = new java.util.ArrayList<>();
        int level = 0;
        for (String sheet : fallbacks(sheetId)) {
            level++;
            for (RateResponse r : withKept(sheet)) {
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
