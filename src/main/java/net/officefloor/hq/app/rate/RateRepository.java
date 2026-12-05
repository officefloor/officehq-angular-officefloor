package net.officefloor.hq.app.rate;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's rates for each grade, one per from-date, keeping the older versions each replaced. */
@Repository
public class RateRepository {

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's rates, by grade then from-date (the one from the beginning of time first). */
    public List<Rate> list(String sheetId) {
        return jdbc.query("SELECT sheet_id, grade, rate_bp, from_date, to_date, version FROM rate WHERE sheet_id = ?"
                + " ORDER BY grade, from_date NULLS FIRST",
                (rs, i) -> {
                    Date from = rs.getDate("from_date");
                    Date to = rs.getDate("to_date");
                    return new Rate(rs.getString("sheet_id"), rs.getString("grade"), rs.getLong("rate_bp"),
                            from == null ? null : from.toLocalDate(), to == null ? null : to.toLocalDate(),
                            rs.getInt("version"));
                },
                sheetId);
    }

    /**
     * Sets a grade's rate from a from-date (null: from the beginning of time) through a to-date (null: no end) on
     * the sheet. When the grade already has a rate from that date, the one it replaces is kept as an older version
     * and the new one becomes the next version (the one in force).
     */
    public Rate set(String sheetId, String grade, long basisPoints, LocalDate from, LocalDate to) {
        String match = from == null ? " AND from_date IS NULL" : " AND from_date = ?";
        Object[] key = from == null ? new Object[] { sheetId, grade } : new Object[] { sheetId, grade, Date.valueOf(from) };
        List<Integer> current = jdbc.queryForList("SELECT version FROM rate WHERE sheet_id = ? AND grade = ?" + match
                + " FOR UPDATE", Integer.class, key);
        int version = 1;
        if (!current.isEmpty()) {
            version = current.get(0) + 1;
            jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, rate_bp, to_date)"
                    + " SELECT sheet_id, grade, from_date, version, rate_bp, to_date FROM rate"
                    + " WHERE sheet_id = ? AND grade = ?" + match, key);
            jdbc.update("DELETE FROM rate WHERE sheet_id = ? AND grade = ?" + match, key);
        }
        jdbc.update("INSERT INTO rate (sheet_id, grade, rate_bp, from_date, to_date, version) VALUES (?, ?, ?, ?, ?, ?)",
                sheetId, grade, basisPoints, from == null ? null : Date.valueOf(from), to == null ? null : Date.valueOf(to),
                version);
        return new Rate(sheetId, grade, basisPoints, from, to, version);
    }

    /** How many levels of parent sheets a grade with no rate of its own falls back to. */
    public static final int PARENT_LEVELS = 3;

    /**
     * The sheet's own rates, carrying its parent's, its parent's parent's and so on up to three levels up: a grade
     * with no rate in force on a date on the sheet takes the nearest of those that has one (see Rate.inForce).
     */
    public RateChain effective(String sheetId) {
        return withParents(sheetId, list(sheetId));
    }

    /** These rates of the sheet, carrying the rates of its parent sheets as they stand now. */
    public RateChain withParents(String sheetId, java.util.Collection<Rate> own) {
        return new RateChain(own, inherited(sheetId));
    }

    /** The rates of the sheet's parent, its parent's parent and so on, nearest first, up to three levels up. */
    public List<List<Rate>> inherited(String sheetId) {
        return inherited(sheetId, this::list);
    }

    /** The parent sheets' rates as read by `rates` (by sheet id), nearest first, up to three levels up. */
    public List<List<Rate>> inherited(String sheetId, java.util.function.Function<String, List<Rate>> rates) {
        List<List<Rate>> out = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>(List.of(sheetId));
        String at = parent(sheetId);
        while (at != null && out.size() < PARENT_LEVELS && seen.add(at)) {
            out.add(rates.apply(at));
            at = parent(at);
        }
        return out;
    }

    private String parent(String sheetId) {
        return jdbc.query("SELECT parent_id FROM sheet WHERE id = ?", rs -> rs.next() ? rs.getString(1) : null, sheetId);
    }
}
