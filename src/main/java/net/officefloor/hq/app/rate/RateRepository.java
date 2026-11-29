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

    /** Whether the sheet has been loaded (and so exists). */
    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /**
     * The grade's rate in force on the date on the sheet alone: the one whose from-date is the latest on
     * or before it (no from-date is the beginning of time), unless its to-date is before the date.
     */
    public static java.util.Optional<java.math.BigDecimal> ownInForce(JdbcTemplate jdbc, String sheetId, String grade,
            java.time.LocalDate date) {
        return jdbc.query("SELECT pct, to_date FROM rate WHERE sheet_id = ? AND grade = ? AND (from_date IS NULL OR from_date <= ?)"
                + " ORDER BY from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY",
                (rs, n) -> {
                    java.time.LocalDate to = rs.getObject("to_date", java.time.LocalDate.class);
                    return to != null && to.isBefore(date) ? null : rs.getBigDecimal("pct");
                }, sheetId, grade, java.sql.Date.valueOf(date))
                .stream().filter(java.util.Objects::nonNull).findFirst();
    }

    /**
     * The grade's rate in force on the date for the sheet: its own, else its parent's for that grade and
     * date, then the parent's parent, up to {@link SettingRepository#PARENT_LEVELS} levels up.
     */
    public static java.util.Optional<java.math.BigDecimal> inForce(JdbcTemplate jdbc, String sheetId, String grade,
            java.time.LocalDate date) {
        var own = ownInForce(jdbc, sheetId, grade, date);
        if (own.isPresent()) return own;
        for (String ancestor : SettingRepository.ancestorsOf(jdbc, sheetId, SettingRepository.PARENT_LEVELS)) {
            var found = ownInForce(jdbc, ancestor, grade, date);
            if (found.isPresent()) return found;
        }
        return java.util.Optional.empty();
    }

    /** The rates set on each of the sheet's ancestors, nearest first, up to the levels its rates fall back through. */
    public List<List<Rate>> inherited(String sheetId) {
        return SettingRepository.ancestorsOf(jdbc, sheetId, SettingRepository.PARENT_LEVELS).stream()
                .map(this::list).toList();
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
        jdbc.update("INSERT INTO rate_log (sheet_id, grade, pct, from_date, to_date, made_on, version)"
                + " SELECT ?, ?, ?, ?, ?, today, ? FROM sheet WHERE id = ?", sheetId, grade, pct, from, to, version, sheetId);
        return new Rate(sheetId, grade, pct, from, to, version);
    }
}
