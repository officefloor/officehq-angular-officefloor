package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

/** Data access for the rates of each grade on a sheet, each in force from its from-date. */
@Repository
public class RateRepository {

    private static final String COLUMNS = "SELECT sheet_id, grade, pct, from_date, to_date FROM rate ";

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Rate map(ResultSet rs, int n) throws SQLException {
        return new Rate(rs.getString("sheet_id"), rs.getString("grade"), rs.getBigDecimal("pct").setScale(2),
                rs.getObject("from_date", LocalDate.class), rs.getObject("to_date", LocalDate.class));
    }

    /** The rates set on the sheet, by grade, then from-date (one with none first). */
    public List<Rate> list(String sheetId) {
        return jdbc.query(COLUMNS + "WHERE sheet_id = ? ORDER BY grade, from_date NULLS FIRST",
                RateRepository::map, sheetId);
    }

    /** The grade's rate with exactly this from-date (null: the one from the beginning of time). */
    public Optional<Rate> find(String sheetId, String grade, LocalDate from) {
        return (from == null
                ? jdbc.query(COLUMNS + "WHERE sheet_id = ? AND grade = ? AND from_date IS NULL",
                        RateRepository::map, sheetId, grade)
                : jdbc.query(COLUMNS + "WHERE sheet_id = ? AND grade = ? AND from_date = ?",
                        RateRepository::map, sheetId, grade, from))
                .stream().findFirst();
    }

    /**
     * The grade's rate in force on a date on the sheet: its own, else (when it has none in force then) its parent's,
     * then the parent's parent, up to {@link #ANCESTORS} levels up (none when no sheet has one in force).
     */
    public Optional<Rate> findOn(String sheetId, String grade, LocalDate date) {
        if (date == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(rateOn(effective(sheetId), grade, date));
    }

    /** How many sheets up the parent chain a rate is looked for. */
    public static final int ANCESTORS = 3;

    /** The setting naming a sheet's parent sheet (undated). */
    public static final String PARENT_KEY = "parent";

    /**
     * The sheet's ancestors, nearest first, up to {@link #ANCESTORS} (stopping at a sheet seen already). The parent is
     * not dated: it is read from the live store, also while the sheet is shown as of a date.
     */
    public List<String> ancestors(String sheetId) {
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        seen.add(sheetId);
        String next = parentOf(sheetId);
        while (next != null && !next.isEmpty() && out.size() < ANCESTORS && seen.add(next)) {
            out.add(next);
            next = parentOf(next);
        }
        return out;
    }

    /** The sheet's parent sheet as the live store holds it (null: none). */
    public String parentOf(String sheetId) {
        return jdbc.query("SELECT setting_value FROM PUBLIC.sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, n) -> rs.getString(1), sheetId, PARENT_KEY).stream().findFirst().orElse(null);
    }

    /**
     * The rates in force on the sheet, by grade then from-date, its parent's (and theirs, up to {@link #ANCESTORS} levels)
     * filling every date on which the sheet has none of its own for a grade. With no parent: the sheet's own rates.
     * Read with the same rule as the sheet's own list: the latest from-date on or before a date, through its to-date.
     */
    public List<Rate> effective(String sheetId) {
        List<Rate> own = list(sheetId);
        List<String> ancestors = ancestors(sheetId);
        if (ancestors.isEmpty()) {
            return own;
        }
        List<List<Rate>> chain = new ArrayList<>();
        chain.add(own);
        for (String a : ancestors) {
            // while the sheet is shown as of a date, each parent's rates as they stood then
            String schema = net.officefloor.hq.app.history.AsOfSchema.ancestorSchema(a);
            chain.add(schema == null ? List.of()
                    : jdbc.query("SELECT sheet_id, grade, pct, from_date, to_date FROM " + schema + ".rate WHERE sheet_id = ? "
                            + "ORDER BY grade, from_date NULLS FIRST", RateRepository::map, a));
        }
        Set<String> grades = new TreeSet<>();
        chain.forEach(l -> l.forEach(r -> grades.add(r.grade())));
        List<Rate> out = new ArrayList<>();
        for (String grade : grades) {
            TreeSet<LocalDate> breaks = new TreeSet<>();
            for (List<Rate> l : chain) {
                for (Rate r : l) {
                    if (!r.grade().equals(grade)) continue;
                    if (r.from() != null) breaks.add(r.from());
                    if (r.to() != null) breaks.add(r.to().plusDays(1));
                }
            }
            List<LocalDate> starts = new ArrayList<>();
            starts.add(null);
            starts.addAll(breaks);
            Rate last = null;
            for (int i = 0; i < starts.size(); i++) {
                LocalDate from = starts.get(i);
                LocalDate to = i + 1 < starts.size() ? starts.get(i + 1).minusDays(1) : null;
                LocalDate probe = from != null ? from : (breaks.isEmpty() ? LocalDate.EPOCH : breaks.first().minusDays(1));
                Rate found = null;
                for (List<Rate> l : chain) {
                    found = rateOn(l, grade, probe);
                    if (found != null) break;
                }
                if (found == null) {
                    last = null;
                    continue;
                }
                if (last != null && last.pct().compareTo(found.pct()) == 0) {
                    last = new Rate(sheetId, grade, last.pct(), last.from(), to);
                    out.set(out.size() - 1, last);
                } else {
                    last = new Rate(sheetId, grade, found.pct(), from, to);
                    out.add(last);
                }
            }
        }
        return out;
    }

    /** The grade's rate in force on a date among a list of rates (null when none). */
    public static Rate rateOn(List<Rate> rates, String grade, LocalDate date) {
        if (date == null) {
            return null;
        }
        return rates.stream()
                .filter(r -> r.grade().equals(grade) && (r.from() == null || !r.from().isAfter(date)))
                .max(Comparator.comparing(Rate::from, Comparator.nullsFirst(Comparator.naturalOrder())))
                .filter(r -> r.appliesThrough(date)).orElse(null);
    }

    /**
     * Set the grade's rate for this from-date on the sheet. When one is already there, it is kept as an older version
     * and the new value is stored as the next version (the one in force).
     */
    public void set(String sheetId, String grade, BigDecimal pct, LocalDate from, LocalDate to) {
        String match = from == null ? "from_date IS NULL" : "from_date = ?";
        Object[] args = from == null ? new Object[] { sheetId, grade } : new Object[] { sheetId, grade, from };
        List<Integer> current = jdbc.query("SELECT version FROM rate WHERE sheet_id = ? AND grade = ? AND " + match,
                (rs, n) -> rs.getInt(1), args);
        int version = 1;
        if (!current.isEmpty()) {
            version = current.get(0) + 1;
            jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, pct, to_date)"
                    + " SELECT sheet_id, grade, from_date, version, pct, to_date FROM rate WHERE sheet_id = ? AND grade = ? AND "
                    + match, args);
            jdbc.update("DELETE FROM rate WHERE sheet_id = ? AND grade = ? AND " + match, args);
        }
        jdbc.update("INSERT INTO rate (sheet_id, grade, pct, from_date, to_date, version) VALUES (?, ?, ?, ?, ?, ?)",
                sheetId, grade, pct, from, to, version);
    }

    /** The version number of each of the sheet's rates (the newest, in force), keyed by grade and from-key. */
    public Map<String, Integer> versions(String sheetId) {
        Map<String, Integer> out = new HashMap<>();
        jdbc.query("SELECT grade, from_key, version FROM rate WHERE sheet_id = ?",
                (RowCallbackHandler) rs -> out.put(
                        versionKey(rs.getString("grade"), rs.getString("from_key")), rs.getInt("version")), sheetId);
        return out;
    }

    /** The key of a rate in {@link #versions}. */
    public static String versionKey(String grade, String fromKey) {
        return grade + "-" + fromKey;
    }
}
