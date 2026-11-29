package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.jdbc.core.RowCallbackHandler;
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
     * {@link #MAX_LEVEL} levels up, each tagged with its level. A forward-only rate's excluded claims are
     * the sheet's own claims added before it was saved. When the sheet was cloned, the effective rates of
     * the sheet it was cloned from follow, at levels above {@link #MAX_LEVEL} (and so on up its source). */
    public List<RateResponse> effective(String sheetId) {
        Map<Long, Long> added = addedSeqs(sheetId);
        List<RateResponse> out = new ArrayList<>();
        Set<String> sources = new HashSet<>();
        int base = 0;
        for (String sheet = sheetId; sheet != null && sources.add(sheet); sheet = clonedFrom(sheet)) {
            Set<String> seen = new HashSet<>();
            seen.add(sheet);
            for (RateResponse r : list(sheet, added)) out.add(r.atLevel(base));
            String current = sheet;
            for (int level = 1; level <= MAX_LEVEL; level++) {
                List<String> found = jdbc.queryForList(
                        "SELECT setting_val FROM sheet_setting WHERE sheet_id = ? AND setting_key = 'parent'", String.class, current);
                current = found.isEmpty() ? null : found.get(0);
                if (current == null || current.isEmpty() || !seen.add(current)) break;
                for (RateResponse r : list(current, added)) out.add(r.atLevel(base + level));
            }
            base += MAX_LEVEL + 1;
        }
        return out;
    }

    /** The sheet the sheet was cloned from; null when it was not cloned. */
    private String clonedFrom(String sheetId) {
        List<String> found = jdbc.queryForList("SELECT cloned_from FROM sheet WHERE id = ?", String.class, sheetId);
        return found.isEmpty() || found.get(0) == null || found.get(0).isEmpty() ? null : found.get(0);
    }

    /** The sheet's rates, by grade, then by from-date (no from-date first). */
    public List<RateResponse> list(String sheetId) {
        return list(sheetId, addedSeqs(sheetId));
    }

    /** The sheet's rate for a grade and from-date (null: from the beginning of time); null when none. */
    public RateResponse one(String sheetId, String grade, LocalDate from) {
        String f = from == null ? null : from.toString();
        for (RateResponse r : list(sheetId))
            if (r.grade().equals(grade) && Objects.equals(r.from(), f)) return r;
        return null;
    }

    /** The order each claim of the sheet was added in (its added_seq, else its id), by claim id. */
    private Map<Long, Long> addedSeqs(String sheetId) {
        Map<Long, Long> out = new LinkedHashMap<>();
        jdbc.query("SELECT id, COALESCE(added_seq, id) FROM claim WHERE sheet_id = ?",
                (RowCallbackHandler) rs -> out.put(rs.getLong(1), rs.getLong(2)), sheetId);
        return out;
    }

    /** The ids of the claims added before a forward-only version was saved (none when it applies to all). */
    private static List<Long> excluded(Long afterSeq, Map<Long, Long> added) {
        if (afterSeq == null) return List.of();
        List<Long> out = new ArrayList<>();
        for (Map.Entry<Long, Long> e : added.entrySet()) if (e.getValue() <= afterSeq) out.add(e.getKey());
        return out;
    }

    private static Long nullableLong(java.sql.ResultSet rs, int col) throws java.sql.SQLException {
        long v = rs.getLong(col);
        return rs.wasNull() ? null : v;
    }

    private static String date(java.sql.Date d) {
        return d == null ? null : d.toLocalDate().toString();
    }

    private List<RateResponse> list(String sheetId, Map<Long, Long> added) {
        List<RateResponse> rows = jdbc.query(
                "SELECT grade, pct, from_date, to_date, version, after_seq FROM rate WHERE sheet_id = ? ORDER BY grade, from_date NULLS FIRST",
                (rs, n) -> {
                    Long after = nullableLong(rs, 6);
                    return new RateResponse(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(),
                            date(rs.getDate(3)), date(rs.getDate(4)), 0, rs.getInt(5), excluded(after, added), null);
                },
                sheetId);
        List<RateResponse> out = new ArrayList<>();
        for (RateResponse r : rows) {
            if (r.excluded().isEmpty()) {
                out.add(r);
                continue;
            }
            Date fromDate = r.from() == null ? null : Date.valueOf(r.from());
            List<RateResponse.Older> older = jdbc.query(
                    "SELECT pct, to_date, after_seq FROM rate_version WHERE sheet_id = ? AND grade = ?"
                            + " AND from_date IS NOT DISTINCT FROM ? ORDER BY version DESC, id DESC",
                    (rs, n) -> new RateResponse.Older(rs.getBigDecimal(1).setScale(2).toPlainString(), date(rs.getDate(2)),
                            excluded(nullableLong(rs, 3), added)),
                    sheetId, r.grade(), fromDate);
            out.add(new RateResponse(r.grade(), r.pct(), r.from(), r.to(), 0, r.version(), r.excluded(), older));
        }
        return out;
    }

    /**
     * Set a grade's rate from a date (null: from the beginning of time) through an optional to-date on the sheet.
     * When the grade and from-date already have a rate, the value it replaces is kept as an older version and
     * the new value becomes the newest version. A forward-only version applies only to claims added after it is
     * saved. Returns the rate's version count after the set.
     */
    public int set(String sheetId, String grade, LocalDate from, LocalDate to, BigDecimal pct, boolean forwardOnly) {
        Date fromDate = from == null ? null : Date.valueOf(from);
        Date toDate = to == null ? null : Date.valueOf(to);
        Long after = forwardOnly ? jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM claim", Long.class) : null;
        jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, pct, to_date, after_seq)"
                + " SELECT sheet_id, grade, from_date, version, pct, to_date, after_seq FROM rate"
                + " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                sheetId, grade, fromDate);
        int changed = jdbc.update(
                "UPDATE rate SET pct = ?, to_date = ?, version = version + 1, after_seq = ?"
                        + " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                pct, toDate, after, sheetId, grade, fromDate);
        if (changed == 0) {
            jdbc.update("INSERT INTO rate (sheet_id, grade, pct, from_date, to_date, version, after_seq) VALUES (?, ?, ?, ?, ?, 1, ?)",
                    sheetId, grade, pct, fromDate, toDate, after);
            return 1;
        }
        Integer v = jdbc.queryForObject(
                "SELECT version FROM rate WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                Integer.class, sheetId, grade, fromDate);
        return v == null ? 1 : v;
    }

    /**
     * Withdraw a grade and from-date's newest rate version: the version before it, when there is one, becomes
     * the rate again; with none the rate is removed. Returns false when the grade and from-date have no rate.
     */
    public boolean withdraw(String sheetId, String grade, LocalDate from) {
        Date fromDate = from == null ? null : Date.valueOf(from);
        int removed = jdbc.update("DELETE FROM rate WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                sheetId, grade, fromDate);
        if (removed == 0) return false;
        List<Long> prior = jdbc.queryForList(
                "SELECT id FROM rate_version WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?"
                        + " ORDER BY version DESC, id DESC LIMIT 1",
                Long.class, sheetId, grade, fromDate);
        if (prior.isEmpty()) return true;
        jdbc.update("INSERT INTO rate (sheet_id, grade, pct, from_date, to_date, version, after_seq)"
                + " SELECT sheet_id, grade, pct, from_date, to_date, version, after_seq FROM rate_version WHERE id = ?",
                prior.get(0));
        jdbc.update("DELETE FROM rate_version WHERE id = ?", prior.get(0));
        return true;
    }
}
