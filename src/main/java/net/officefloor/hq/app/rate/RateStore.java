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
        return jdbc.query("SELECT grade, rate_bp, from_date, to_date, version FROM rate WHERE sheet_id = ?"
                + " ORDER BY grade, from_date NULLS FIRST",
                (rs, i) -> {
                    Date from = rs.getDate("from_date");
                    Date to = rs.getDate("to_date");
                    return new Rate(rs.getString("grade"), Rate.percent(rs.getLong("rate_bp")),
                            from == null ? null : from.toLocalDate().toString(),
                            to == null ? null : to.toLocalDate().toString(), rs.getInt("version"));
                }, sheetId);
    }

    /** Set the grade's rate from the date on the sheet. When the grade already has a rate from that
     *  date, the value it replaces is kept as an older version and the new value is the next one. */
    public synchronized Rate set(String sheetId, RateInput in) {
        Date from = in.from() == null ? null : Date.valueOf(in.from());
        Date to = in.to() == null ? null : Date.valueOf(in.to());
        String where = " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?";
        jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, rate_bp, to_date, set_by, set_at)"
                + " SELECT sheet_id, grade, from_date, version, rate_bp, to_date, set_by, set_at FROM rate" + where,
                sheetId, in.grade(), from);
        int n = jdbc.update("UPDATE rate SET rate_bp = ?, to_date = ?, set_by = ?, set_at = CURRENT_TIMESTAMP,"
                + " version = version + 1" + where,
                in.bp(), to, in.user(), sheetId, in.grade(), from);
        int version = 1;
        if (n == 0) {
            jdbc.update("INSERT INTO rate (sheet_id, grade, rate_bp, set_by, set_at, from_date, to_date, version)"
                    + " VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, ?, ?, 1)", sheetId, in.grade(), in.bp(), in.user(), from, to);
        } else {
            version = jdbc.queryForObject("SELECT version FROM rate" + where, Integer.class, sheetId, in.grade(), from);
        }
        LocalDate f = in.from();
        return new Rate(in.grade(), Rate.percent(in.bp()), f == null ? null : f.toString(),
                in.to() == null ? null : in.to().toString(), version);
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

    /** The ids of the sheet's parent, its parent's parent and so on (the parent links are not dated),
     *  nearest first, at most {@link RateChain#MAX_UP} levels up. */
    public List<String> ancestorIds(String sheetId) {
        List<String> out = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(sheetId);
        String at = parent(sheetId);
        while (at != null && out.size() < RateChain.MAX_UP && seen.add(at)) {
            out.add(at);
            at = parent(at);
        }
        return out;
    }

    private String parent(String sheetId) {
        List<String> found = jdbc.queryForList("SELECT parent_id FROM sheet WHERE id = ?", String.class, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }
}
