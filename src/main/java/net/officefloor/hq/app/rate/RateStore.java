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
        List<Rate> newest = jdbc.query("SELECT grade, rate_bp, from_date, to_date, version, forward_after FROM rate"
                + " WHERE sheet_id = ? ORDER BY grade, from_date NULLS FIRST", RateStore::row, sheetId);
        List<Rate> out = new java.util.ArrayList<>();
        for (Rate r : newest) out.add(r.after() == null ? r : withEarlier(sheetId, r));
        return out;
    }

    private static Rate row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        Date from = rs.getDate("from_date");
        Date to = rs.getDate("to_date");
        return new Rate(rs.getString("grade"), Rate.percent(rs.getLong("rate_bp")),
                from == null ? null : from.toLocalDate().toString(),
                to == null ? null : to.toLocalDate().toString(), rs.getInt("version"),
                rs.getObject("forward_after", Long.class), List.of());
    }

    /** A forward-only rate with the older versions a claim added before it goes by, newest first, down
     *  to the newest one that applies to every claim. */
    private Rate withEarlier(String sheetId, Rate r) {
        List<Rate> older = jdbc.query("SELECT grade, rate_bp, from_date, to_date, version, forward_after FROM rate_version"
                + " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ? AND version < ?"
                + " ORDER BY version DESC", RateStore::row, sheetId, r.grade(),
                r.from() == null ? null : Date.valueOf(r.from()), r.version());
        List<Rate> earlier = new java.util.ArrayList<>();
        for (Rate o : older) {
            earlier.add(o);
            if (o.after() == null) break;
        }
        return new Rate(r.grade(), r.rate(), r.from(), r.to(), r.version(), r.after(), earlier);
    }

    /** Set the grade's rate from the date on the sheet. When the grade already has a rate from that
     *  date, the value it replaces is kept as an older version and the new value is the next one. */
    public synchronized Rate set(String sheetId, RateInput in) {
        Date from = in.from() == null ? null : Date.valueOf(in.from());
        Date to = in.to() == null ? null : Date.valueOf(in.to());
        String where = " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?";
        // forward-only when its from-date is on or after the sheet's today: it applies only to claims
        // added after now, i.e. with an id above the highest there is
        List<Date> today = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        LocalDate t = today.isEmpty() || today.get(0) == null ? null : today.get(0).toLocalDate();
        Long after = in.from() != null && t != null && !in.from().isBefore(t)
                ? jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM claim", Long.class)
                : null;
        jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, rate_bp, to_date, set_by, set_at, forward_after)"
                + " SELECT sheet_id, grade, from_date, version, rate_bp, to_date, set_by, set_at, forward_after FROM rate" + where,
                sheetId, in.grade(), from);
        int n = jdbc.update("UPDATE rate SET rate_bp = ?, to_date = ?, set_by = ?, set_at = CURRENT_TIMESTAMP,"
                + " version = version + 1, forward_after = ?" + where,
                in.bp(), to, in.user(), after, sheetId, in.grade(), from);
        if (n == 0) {
            jdbc.update("INSERT INTO rate (sheet_id, grade, rate_bp, set_by, set_at, from_date, to_date, version, forward_after)"
                    + " VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, ?, ?, 1, ?)", sheetId, in.grade(), in.bp(), in.user(), from, to, after);
        }
        Rate saved = jdbc.queryForObject("SELECT grade, rate_bp, from_date, to_date, version, forward_after FROM rate" + where,
                RateStore::row, sheetId, in.grade(), from);
        return saved.after() == null ? saved : withEarlier(sheetId, saved);
    }

    /** Whether the sheet has a rate for the grade from the date (null: from the start). */
    public boolean exists(String sheetId, String grade, LocalDate from) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM rate WHERE sheet_id = ? AND grade = ?"
                + " AND from_date IS NOT DISTINCT FROM ?", Integer.class, sheetId, grade,
                from == null ? null : Date.valueOf(from));
        return n != null && n > 0;
    }

    /** Withdraw the newest version of the grade's rate from the date: the newest older version is put
     *  back in force (and returned), or, with none, the rate is removed (null returned). */
    public synchronized Rate withdraw(String sheetId, String grade, LocalDate fromDate) {
        Date from = fromDate == null ? null : Date.valueOf(fromDate);
        String where = " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?";
        List<Integer> prior = jdbc.queryForList("SELECT MAX(version) FROM rate_version" + where, Integer.class,
                sheetId, grade, from);
        Integer v = prior.isEmpty() ? null : prior.get(0);
        if (v == null) {
            jdbc.update("DELETE FROM rate" + where, sheetId, grade, from);
            return null;
        }
        jdbc.update("UPDATE rate SET (rate_bp, to_date, set_by, set_at, version, forward_after) ="
                + " (SELECT rate_bp, to_date, set_by, set_at, version, forward_after FROM rate_version"
                + where + " AND version = ?)" + where,
                sheetId, grade, from, v, sheetId, grade, from);
        jdbc.update("DELETE FROM rate_version" + where + " AND version = ?", sheetId, grade, from, v);
        Rate saved = jdbc.queryForObject("SELECT grade, rate_bp, from_date, to_date, version, forward_after FROM rate" + where,
                RateStore::row, sheetId, grade, from);
        return saved.after() == null ? saved : withEarlier(sheetId, saved);
    }

    /** The rates the sheet's figures go by: its own, then its ancestors' (see {@link #ancestors}). */
    public RateChain chain(String sheetId) {
        return chain(sheetId, list(sheetId));
    }

    /** The rates the sheet's figures go by with {@code own} in place of its own rates, then each
     *  ancestor's rates as {@code ratesOf} gives them (as they stood on a date, say). */
    public RateChain chain(String sheetId, List<Rate> own,
            java.util.function.Function<String, List<Rate>> ratesOf) {
        List<List<Rate>> levels = new java.util.ArrayList<>();
        levels.add(own);
        for (String id : ancestorIds(sheetId)) levels.add(ratesOf.apply(id));
        return new RateChain(List.copyOf(levels));
    }

    /** The rates the sheet's figures go by with {@code own} in place of its own rates, then its ancestors' as they stand now. */
    public RateChain chain(String sheetId, List<Rate> own) {
        return chain(sheetId, own, this::list);
    }

    /** The rates of the sheet's parent, its parent's parent and so on, as they stand now, nearest first. */
    public List<List<Rate>> ancestors(String sheetId) {
        return chain(sheetId, List.of()).levels().subList(1, 1 + ancestorIds(sheetId).size());
    }

    /** The ids of the sheets whose rates the sheet falls back on, nearest first: its parent, its
     *  parent's parent and so on (the parent links are not dated, at most {@link RateChain#MAX_UP}
     *  levels up); then, for a sheet that was cloned, the sheet it was cloned from followed in turn by
     *  that sheet's parents and source, and so on. */
    public List<String> ancestorIds(String sheetId) {
        List<String> out = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(sheetId);
        String from = sheetId;
        while (from != null) {
            int up = 0;
            String at = parent(from);
            while (at != null && up < RateChain.MAX_UP && seen.add(at)) {
                out.add(at);
                up++;
                at = parent(at);
            }
            String source = source(from);
            if (source == null || !seen.add(source)) break;
            out.add(source);
            from = source;
        }
        return out;
    }

    private String source(String sheetId) {
        List<String> found = jdbc.queryForList("SELECT cloned_from FROM sheet WHERE id = ?", String.class, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    private String parent(String sheetId) {
        List<String> found = jdbc.queryForList("SELECT parent_id FROM sheet WHERE id = ?", String.class, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }
}
