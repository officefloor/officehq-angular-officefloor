package net.officefloor.hq.app.rate;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import net.officefloor.hq.app.setting.SettingRepository;
import org.springframework.stereotype.Repository;

/** Data access for the rates of the grades on a sheet. */
@Repository
public class RateRepository {

    private static final RowMapper<Rate> ROW = (rs, n) -> new Rate(rs.getString("sheet_id"),
            rs.getString("grade"), rs.getBigDecimal("pct"), rs.getObject("from_date", java.time.LocalDate.class),
            rs.getObject("to_date", java.time.LocalDate.class), rs.getInt("version"));

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The JDBC template the rates are read with. */
    public JdbcTemplate jdbc() {
        return jdbc;
    }

    /** Whether the sheet has been loaded (and so exists). */
    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** One set of a rate as its log holds it: its percent, to-date, when it was saved and whether it is forward-only. */
    public record LogEntry(String grade, java.math.BigDecimal pct, java.time.LocalDate from, java.time.LocalDate to,
            long seq, boolean forward) {

        /** Whether the set applies to a claim added at the sequence value (null: added after every set). */
        public boolean appliesTo(Long claimSeq) {
            return !forward || claimSeq == null || seq < claimSeq;
        }

        String key() {
            return grade + "|" + from;
        }
    }

    /**
     * Every set of a rate on the sheet, in the order saved (only those made while its today was on or
     * before the date, when given).
     */
    public static List<LogEntry> log(JdbcTemplate jdbc, String sheetId, java.time.LocalDate madeBy) {
        return jdbc.query("SELECT grade, pct, from_date, to_date, seq, forward FROM rate_log WHERE sheet_id = ?"
                + (madeBy == null ? "" : " AND made_on <= ?") + " ORDER BY id",
                (rs, n) -> new LogEntry(rs.getString("grade"), rs.getBigDecimal("pct"),
                        rs.getObject("from_date", java.time.LocalDate.class), rs.getObject("to_date", java.time.LocalDate.class),
                        rs.getLong("seq"), rs.getBoolean("forward")),
                madeBy == null ? new Object[] { sheetId } : new Object[] { sheetId, java.sql.Date.valueOf(madeBy) });
    }

    /** The sheet's rate log by grade and from-date, each key's sets in the order saved. */
    public List<LogEntry> logOf(String sheetId, java.time.LocalDate madeBy) {
        return log(jdbc, sheetId, madeBy);
    }

    /**
     * The rates that apply to a claim added at the sequence value (null: every rate as it stands): for
     * each grade and from-date, the latest set that applies to it (a forward-only set saved after the
     * claim was added does not).
     */
    public static java.util.Collection<LogEntry> applying(List<LogEntry> log, Long claimSeq) {
        java.util.Map<String, LogEntry> byKey = new java.util.LinkedHashMap<>();
        for (LogEntry e : log) {
            if (e.appliesTo(claimSeq)) byKey.put(e.key(), e);
        }
        return byKey.values();
    }

    /**
     * The grade's rate on the date among the rates: the one whose from-date is the latest on or before it
     * (no from-date is the beginning of time), unless its to-date is before the date.
     */
    public static java.util.Optional<java.math.BigDecimal> onDate(java.util.Collection<LogEntry> rates, String grade,
            java.time.LocalDate date) {
        LogEntry best = null;
        for (LogEntry r : rates) {
            if (!r.grade().equals(grade) || (r.from() != null && r.from().isAfter(date))) continue;
            if (best == null || (r.from() != null && (best.from() == null || r.from().isAfter(best.from())))) best = r;
        }
        if (best == null || (best.to() != null && best.to().isBefore(date))) return java.util.Optional.empty();
        return java.util.Optional.of(best.pct());
    }

    /**
     * The grade's rate in force on the date on the sheet alone: the one whose from-date is the latest on
     * or before it (no from-date is the beginning of time), unless its to-date is before the date.
     */
    public static java.util.Optional<java.math.BigDecimal> ownInForce(JdbcTemplate jdbc, String sheetId, String grade,
            java.time.LocalDate date) {
        return ownInForce(jdbc, sheetId, grade, date, null);
    }

    /**
     * As {@link #ownInForce(JdbcTemplate, String, String, java.time.LocalDate)}, for a claim added at the
     * sequence value: a forward-only rate saved after it was added does not apply to it (null: every rate does).
     */
    public static java.util.Optional<java.math.BigDecimal> ownInForce(JdbcTemplate jdbc, String sheetId, String grade,
            java.time.LocalDate date, Long claimSeq) {
        List<LogEntry> log = jdbc.query("SELECT grade, pct, from_date, to_date, seq, forward FROM rate_log"
                + " WHERE sheet_id = ? AND grade = ? ORDER BY id",
                (rs, n) -> new LogEntry(rs.getString("grade"), rs.getBigDecimal("pct"),
                        rs.getObject("from_date", java.time.LocalDate.class), rs.getObject("to_date", java.time.LocalDate.class),
                        rs.getLong("seq"), rs.getBoolean("forward")),
                sheetId, grade);
        return onDate(applying(log, claimSeq), grade, date);
    }

    /**
     * The grade's rate in force on the date for the sheet: its own, else its parent's for that grade and
     * date, then the parent's parent, up to {@link SettingRepository#PARENT_LEVELS} levels up; then, for a
     * cloned sheet, the sheet it was cloned from and so on (see {@link #fallbacksOf}).
     */
    public static java.util.Optional<java.math.BigDecimal> inForce(JdbcTemplate jdbc, String sheetId, String grade,
            java.time.LocalDate date) {
        return inForce(jdbc, sheetId, grade, date, null);
    }

    /**
     * As {@link #inForce(JdbcTemplate, String, String, java.time.LocalDate)}, for a claim added at the
     * sequence value: a forward-only rate saved after it was added does not apply to it (null: every rate does).
     */
    public static java.util.Optional<java.math.BigDecimal> inForce(JdbcTemplate jdbc, String sheetId, String grade,
            java.time.LocalDate date, Long claimSeq) {
        var own = ownInForce(jdbc, sheetId, grade, date, claimSeq);
        if (own.isPresent()) return own;
        for (String ancestor : fallbacksOf(jdbc, sheetId)) {
            var found = ownInForce(jdbc, ancestor, grade, date, claimSeq);
            if (found.isPresent()) return found;
        }
        return java.util.Optional.empty();
    }

    /** The sheet the sheet was cloned from; null when it was not cloned. */
    public static String sourceOf(JdbcTemplate jdbc, String sheetId) {
        List<String> found = jdbc.queryForList("SELECT cloned_from FROM sheet WHERE id = ?", String.class, sheetId);
        return found.isEmpty() || found.get(0) == null || found.get(0).isBlank() ? null : found.get(0);
    }

    /**
     * The sheets a grade with no rate in force on the sheet falls back on, in turn: its parent, the parent's
     * parent, up to {@link SettingRepository#PARENT_LEVELS} levels up; then, for a cloned sheet, the sheet it
     * was cloned from and that sheet's own fallbacks (its parents, then its source, and so on). Each once,
     * the sheet itself never.
     */
    public static List<String> fallbacksOf(JdbcTemplate jdbc, String sheetId) {
        return fallbacksOf(jdbc, sheetId, SettingRepository.ancestorsOf(jdbc, sheetId, SettingRepository.PARENT_LEVELS));
    }

    /** As {@link #fallbacksOf(JdbcTemplate, String)}, with the sheet's parents given. */
    public static List<String> fallbacksOf(JdbcTemplate jdbc, String sheetId, List<String> parents) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>(parents);
        java.util.Set<String> visited = new java.util.HashSet<>();
        visited.add(sheetId);
        String source = sourceOf(jdbc, sheetId);
        while (source != null && visited.add(source)) {
            out.add(source);
            out.addAll(SettingRepository.ancestorsOf(jdbc, source, SettingRepository.PARENT_LEVELS));
            source = sourceOf(jdbc, source);
        }
        out.remove(sheetId);
        return new java.util.ArrayList<>(out);
    }

    /**
     * The rates set on each sheet the sheet's rates fall back on, in turn (see {@link #fallbacksOf}).
     */
    public List<List<Rate>> inherited(String sheetId) {
        return fallbacksOf(jdbc, sheetId).stream().map(this::list).toList();
    }

    /** The rates set on each sheet a sheet with the given parents falls back on, in turn. */
    public List<List<Rate>> inherited(String sheetId, List<String> parents) {
        return fallbacksOf(jdbc, sheetId, parents).stream().map(this::list).toList();
    }

    /** The rates set on the sheet, by grade and then from-date (no from-date first). */
    public List<Rate> list(String sheetId) {
        return jdbc.query("SELECT sheet_id, grade, pct, from_date, to_date, version FROM rate WHERE sheet_id = ?"
                + " ORDER BY grade, from_date NULLS FIRST", ROW, sheetId);
    }

    /**
     * The rates set on the sheet as they stood at the end of the last change made while its today was on
     * or before the date (the latest set of each grade and from-date), by grade and then from-date.
     */
    public List<Rate> listAsOf(String sheetId, java.time.LocalDate date) {
        java.util.Map<String, Rate> byKey = new java.util.LinkedHashMap<>();
        jdbc.query("SELECT sheet_id, grade, pct, from_date, to_date, version FROM rate_log WHERE sheet_id = ? AND made_on <= ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    Rate r = ROW.mapRow(rs, 0);
                    byKey.put(r.grade() + "|" + r.from(), r);
                }, sheetId, java.sql.Date.valueOf(date));
        return byKey.values().stream().sorted(java.util.Comparator.comparing(Rate::grade)
                .thenComparing(Rate::from, java.util.Comparator.nullsFirst(java.util.Comparator.naturalOrder()))).toList();
    }

    /**
     * Sets the grade's rate from the from-date (null for the beginning of time) through the to-date
     * (null for no end). When the grade already has a rate from then, the value it replaces is kept as an
     * older version and the new value becomes the newest version (the one in force).
     */
    public Rate set(String sheetId, String grade, java.math.BigDecimal pct, java.time.LocalDate from,
            java.time.LocalDate to, String by) {
        int kept = jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, pct, to_date, set_by, set_at)"
                + " SELECT sheet_id, grade, from_date, version, pct, to_date, set_by, set_at FROM rate"
                + " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                sheetId, grade, from);
        int version = 1;
        if (kept > 0) {
            jdbc.update("UPDATE rate SET pct = ?, to_date = ?, set_by = ?, set_at = CURRENT_TIMESTAMP, version = version + 1"
                    + " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                    pct, to, by, sheetId, grade, from);
            version = jdbc.queryForObject("SELECT version FROM rate WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                    Integer.class, sheetId, grade, from);
        } else {
            jdbc.update("INSERT INTO rate (sheet_id, grade, pct, from_date, to_date, set_by) VALUES (?, ?, ?, ?, ?, ?)",
                    sheetId, grade, pct, from, to, by);
        }
        // Saved with a from-date on or after the sheet's today, the rate is forward-only: it applies only to
        // claims added after it was saved.
        jdbc.update("INSERT INTO rate_log (sheet_id, grade, pct, from_date, to_date, made_on, version, forward)"
                + " SELECT ?, ?, ?, ?, ?, today, ?, COALESCE(CAST(? AS DATE) >= today, FALSE) FROM sheet WHERE id = ?",
                sheetId, grade, pct, from, to, version, from == null ? null : java.sql.Date.valueOf(from), sheetId);
        return new Rate(sheetId, grade, pct, from, to, version);
    }

    /** The rate set for the grade from the from-date (null for the beginning of time); null when there is none. */
    public Rate find(String sheetId, String grade, java.time.LocalDate from) {
        List<Rate> found = jdbc.query("SELECT sheet_id, grade, pct, from_date, to_date, version FROM rate"
                + " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?", ROW, sheetId, grade, from);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Withdraws the newest version of the grade's rate from the from-date (null for the beginning of time):
     * the version before it, when there is one, becomes the newest (the one in force) again; with none the
     * rate is gone. The set it came from leaves the rate log, so the set before it applies again.
     */
    public void withdraw(String sheetId, String grade, java.time.LocalDate from) {
        List<Long> older = jdbc.queryForList("SELECT id FROM rate_version WHERE sheet_id = ? AND grade = ?"
                + " AND from_date IS NOT DISTINCT FROM ? ORDER BY version DESC, id DESC", Long.class, sheetId, grade, from);
        if (older.isEmpty()) {
            jdbc.update("DELETE FROM rate WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                    sheetId, grade, from);
        } else {
            long id = older.get(0);
            java.util.Map<String, Object> v = jdbc.queryForMap(
                    "SELECT pct, to_date, set_by, set_at, version FROM rate_version WHERE id = ?", id);
            jdbc.update("UPDATE rate SET pct = ?, to_date = ?, set_by = ?, set_at = ?, version = ?"
                    + " WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                    v.get("PCT"), v.get("TO_DATE"), v.get("SET_BY"), v.get("SET_AT"), v.get("VERSION"), sheetId, grade, from);
            jdbc.update("DELETE FROM rate_version WHERE id = ?", id);
        }
        List<Long> sets = jdbc.queryForList("SELECT id FROM rate_log WHERE sheet_id = ? AND grade = ?"
                + " AND from_date IS NOT DISTINCT FROM ? ORDER BY id DESC", Long.class, sheetId, grade, from);
        if (!sets.isEmpty()) jdbc.update("DELETE FROM rate_log WHERE id = ?", sets.get(0));
    }
}
