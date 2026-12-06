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

    /**
     * The sheet's rates, by grade then from-date (the one from the beginning of time first), each the newest of its
     * versions, carrying the older ones (newest first) for claims a forward-only version does not apply to.
     */
    public List<Rate> list(String sheetId) {
        java.util.Map<String, List<Rate>> olderByKey = new java.util.HashMap<>();
        jdbc.query("SELECT sheet_id, grade, rate_bp, from_date, to_date, version, forward_after FROM rate_version"
                + " WHERE sheet_id = ? ORDER BY version DESC, id DESC", rs -> {
                    Rate r = map(rs, null);
                    olderByKey.computeIfAbsent(key(r.grade(), r.from()), k -> new java.util.ArrayList<>()).add(r);
                }, sheetId);
        return jdbc.query("SELECT sheet_id, grade, rate_bp, from_date, to_date, version, forward_after FROM rate WHERE sheet_id = ?"
                + " ORDER BY grade, from_date NULLS FIRST",
                (rs, i) -> {
                    List<Rate> older = olderByKey.getOrDefault(key(rs.getString("grade"),
                            rs.getDate("from_date") == null ? null : rs.getDate("from_date").toLocalDate()), List.of());
                    Rate chain = null;
                    for (int at = older.size() - 1; at >= 0; at--) {
                        Rate o = older.get(at);
                        chain = new Rate(o.sheetId(), o.grade(), o.basisPoints(), o.from(), o.to(), o.version(),
                                o.forwardAfter(), chain);
                    }
                    return map(rs, chain);
                },
                sheetId);
    }

    private static String key(String grade, LocalDate from) {
        return grade + "|" + from;
    }

    private static Rate map(java.sql.ResultSet rs, Rate older) throws java.sql.SQLException {
        Date from = rs.getDate("from_date");
        Date to = rs.getDate("to_date");
        return new Rate(rs.getString("sheet_id"), rs.getString("grade"), rs.getLong("rate_bp"),
                from == null ? null : from.toLocalDate(), to == null ? null : to.toLocalDate(),
                rs.getInt("version"), rs.getObject("forward_after", Long.class), older);
    }

    /**
     * Sets a grade's rate from a from-date (null: from the beginning of time) through a to-date (null: no end) on
     * the sheet. When the grade already has a rate from that date, the one it replaces is kept as an older version
     * and the new one becomes the next version (the one in force). One with a from-date on or after the sheet's
     * today is forward-only: it applies only to claims added after it is saved.
     */
    public Rate set(String sheetId, String grade, long basisPoints, LocalDate from, LocalDate to) {
        String match = from == null ? " AND from_date IS NULL" : " AND from_date = ?";
        Object[] key = from == null ? new Object[] { sheetId, grade } : new Object[] { sheetId, grade, Date.valueOf(from) };
        List<Integer> current = jdbc.queryForList("SELECT version FROM rate WHERE sheet_id = ? AND grade = ?" + match
                + " FOR UPDATE", Integer.class, key);
        LocalDate today = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                rs -> rs.next() ? rs.getDate(1).toLocalDate() : null, sheetId);
        Long forwardAfter = from != null && today != null && !from.isBefore(today)
                ? jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM claim", Long.class)
                : null;
        int version = 1;
        if (!current.isEmpty()) {
            version = current.get(0) + 1;
            jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, rate_bp, to_date, forward_after)"
                    + " SELECT sheet_id, grade, from_date, version, rate_bp, to_date, forward_after FROM rate"
                    + " WHERE sheet_id = ? AND grade = ?" + match, key);
            jdbc.update("DELETE FROM rate WHERE sheet_id = ? AND grade = ?" + match, key);
        }
        jdbc.update("INSERT INTO rate (sheet_id, grade, rate_bp, from_date, to_date, version, forward_after)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)",
                sheetId, grade, basisPoints, from == null ? null : Date.valueOf(from), to == null ? null : Date.valueOf(to),
                version, forwardAfter);
        return list(sheetId).stream().filter(r -> r.grade().equals(grade) && java.util.Objects.equals(r.from(), from))
                .findFirst().orElseThrow();
    }

    /**
     * Withdraws the newest version of a grade's rate from a from-date (null: from the beginning of time): the version
     * before it, when there is one, is in force again; with none the rate is gone. Gives the withdrawn version, or
     * null (changing nothing) when the grade has no rate from that date.
     */
    public Rate withdraw(String sheetId, String grade, LocalDate from) {
        String match = from == null ? " AND from_date IS NULL" : " AND from_date = ?";
        Object[] key = from == null ? new Object[] { sheetId, grade } : new Object[] { sheetId, grade, Date.valueOf(from) };
        List<Rate> current = jdbc.query("SELECT sheet_id, grade, rate_bp, from_date, to_date, version, forward_after"
                + " FROM rate WHERE sheet_id = ? AND grade = ?" + match + " FOR UPDATE", (rs, i) -> map(rs, null), key);
        if (current.isEmpty()) return null;
        jdbc.update("DELETE FROM rate WHERE sheet_id = ? AND grade = ?" + match, key);
        List<Long> previous = jdbc.queryForList("SELECT id FROM rate_version WHERE sheet_id = ? AND grade = ?" + match
                + " ORDER BY version DESC, id DESC LIMIT 1", Long.class, key);
        if (!previous.isEmpty()) {
            long id = previous.get(0);
            jdbc.update("INSERT INTO rate (sheet_id, grade, rate_bp, from_date, to_date, version, forward_after)"
                    + " SELECT sheet_id, grade, rate_bp, from_date, to_date, version, forward_after FROM rate_version"
                    + " WHERE id = ?", id);
            jdbc.update("DELETE FROM rate_version WHERE id = ?", id);
        }
        return current.get(0);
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

    /**
     * The parent sheets' rates as read by `rates` (by sheet id), nearest first, up to three levels up; then, when the
     * sheet was cloned, the rates of the sheet it was cloned from, followed in the same way by that sheet's parents
     * and source.
     */
    public List<List<Rate>> inherited(String sheetId, java.util.function.Function<String, List<Rate>> rates) {
        List<List<Rate>> out = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        String sheet = sheetId;
        boolean first = true;
        while (sheet != null && seen.add(sheet)) {
            if (!first) out.add(rates.apply(sheet));
            first = false;
            String at = parent(sheet);
            java.util.Set<String> visited = new java.util.HashSet<>(List.of(sheet));
            int levels = 0;
            while (at != null && levels < PARENT_LEVELS && visited.add(at)) {
                out.add(rates.apply(at));
                levels++;
                at = parent(at);
            }
            sheet = source(sheet);
        }
        return out;
    }

    private String source(String sheetId) {
        return jdbc.query("SELECT cloned_from FROM sheet WHERE id = ?", rs -> rs.next() ? rs.getString(1) : null, sheetId);
    }

    private String parent(String sheetId) {
        return jdbc.query("SELECT parent_id FROM sheet WHERE id = ?", rs -> rs.next() ? rs.getString(1) : null, sheetId);
    }
}
