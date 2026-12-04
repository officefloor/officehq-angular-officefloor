package net.officefloor.hq.app.rate;

import java.sql.Date;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored rates: per sheet, per grade, one per from-date (a null from-date: from the start). */
@Service
public class RateStore {

    private final JdbcTemplate jdbc;
    private final net.officefloor.hq.app.sheet.SheetStore sheets;

    public RateStore(JdbcTemplate jdbc, net.officefloor.hq.app.sheet.SheetStore sheets) {
        this.jdbc = jdbc;
        this.sheets = sheets;
    }

    /** A stored version of a rate, with the sequence it was saved forward-only at (null: not forward-only). */
    private record Stored(String grade, String rate, String from, String to, int version, Long forwardSeq) {
    }

    /** Every stored version of the sheet's rates: the newest of each grade and from-date and the older ones. */
    private List<Stored> stored(String sheetId) {
        List<Stored> all = new java.util.ArrayList<>();
        org.springframework.jdbc.core.RowMapper<Stored> row = (rs, i) -> {
            Date from = rs.getDate(3);
            Date to = rs.getDate(4);
            return new Stored(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(),
                    from == null ? null : from.toLocalDate().toString(),
                    to == null ? null : to.toLocalDate().toString(), rs.getInt(5), (Long) rs.getObject(6, Long.class));
        };
        all.addAll(jdbc.query("SELECT grade, rate, from_date, to_date, version, forward_seq FROM grade_rate "
                + "WHERE sheet_id = ?", row, sheetId));
        all.addAll(jdbc.query("SELECT grade, rate, from_date, to_date, version, forward_seq FROM grade_rate_version "
                + "WHERE sheet_id = ?", row, sheetId));
        return all;
    }

    /**
     * The rates a claim of the added sequence sees in stored versions: for each grade and from-date the newest
     * version that is not forward-only or was saved before the claim was added; by grade then from-date.
     */
    private static List<Rate> seen(List<Stored> versions, long addedSeq) {
        Map<String, Stored> newest = new java.util.HashMap<>();
        for (Stored v : versions) {
            if (v.forwardSeq() != null && v.forwardSeq() >= addedSeq) {
                continue;
            }
            String key = v.grade() + "|" + v.from();
            Stored was = newest.get(key);
            if (was == null || was.version() < v.version()) {
                newest.put(key, v);
            }
        }
        List<Rate> out = new java.util.ArrayList<>();
        for (Stored v : newest.values()) {
            out.add(new Rate(v.grade(), v.rate(), v.from(), v.to(), false, v.version()));
        }
        out.sort(java.util.Comparator.comparing(Rate::grade).thenComparing(r -> r.from() == null ? "" : r.from()));
        return out;
    }

    /**
     * The rates as the claims see them, each entry marked with the window of claims that see it: one view of the
     * levels (nearest first; flattened when more than one) per run of claims added between two forward-only saves,
     * the last (claims added after every one) being the rates in force. Views alike are merged.
     */
    private static List<Rate> windows(List<List<Stored>> levels, boolean inherited) {
        java.util.TreeSet<Long> thresholds = new java.util.TreeSet<>();
        for (List<Stored> level : levels) {
            for (Stored v : level) {
                if (v.forwardSeq() != null) {
                    thresholds.add(v.forwardSeq());
                }
            }
        }
        List<Long> bounds = new java.util.ArrayList<>(thresholds);
        bounds.add(null); // the last view: claims added after every forward-only save
        List<Rate> out = new java.util.ArrayList<>();
        Long after = null;
        List<Rate> pending = null;
        Long pendingAfter = null;
        for (Long through : bounds) {
            long probe = through == null ? Long.MAX_VALUE : through;
            List<List<Rate>> seenLevels = new java.util.ArrayList<>();
            for (List<Stored> level : levels) {
                seenLevels.add(seen(level, probe));
            }
            List<Rate> view = seenLevels.size() == 1 && !inherited ? seenLevels.get(0) : flatten(seenLevels, inherited);
            if (pending != null && !sameRates(pending, view)) {
                for (Rate r : pending) {
                    out.add(r.within(pendingAfter, after));
                }
                pending = null;
            }
            if (pending == null) {
                pending = view;
                pendingAfter = after;
            }
            after = through;
        }
        for (Rate r : pending) {
            out.add(r.within(pendingAfter, null));
        }
        return out;
    }

    private static boolean sameRates(List<Rate> a, List<Rate> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            Rate x = a.get(i);
            Rate y = b.get(i);
            if (!x.grade().equals(y.grade()) || !x.rate().equals(y.rate()) || !java.util.Objects.equals(x.from(), y.from())
                    || !java.util.Objects.equals(x.to(), y.to()) || x.version() != y.version()) {
                return false;
            }
        }
        return true;
    }

    /** The entries a claim of the added sequence sees. */
    public static List<Rate> seenBy(List<Rate> windows, long addedSeq) {
        List<Rate> out = new java.util.ArrayList<>();
        for (Rate r : windows) {
            if (r.seenBy(addedSeq)) {
                out.add(r);
            }
        }
        return out;
    }

    /** The rates in force among entries marked with windows. */
    public static List<Rate> inForce(List<Rate> windows) {
        List<Rate> out = new java.util.ArrayList<>();
        for (Rate r : windows) {
            if (r.inForce()) {
                out.add(r);
            }
        }
        return out;
    }

    /**
     * The sheet's own rates, by grade then from-date (the one from the start first), each marked with the
     * window of claims that see it (see {@link Rate}); the entries in force are the newest versions.
     */
    public List<Rate> list(String sheetId) {
        return windows(List.of(stored(sheetId)), false);
    }

    /** How many parent sheets up a grade's rate is looked for when a sheet has none in force. */
    public static final int PARENT_LEVELS = 3;

    /** The sheet then its parent sheets whose rates apply, then the sheet it was cloned from (and so on), nearest first. */
    public List<String> lineage(String sheetId) {
        return net.officefloor.hq.app.settings.SettingsStore.rateLineage(jdbc, sheetId, PARENT_LEVELS);
    }

    /**
     * The rates in force on the sheet: its own where one is in force, else its parent's, then the
     * parent's parent, up to {@link #PARENT_LEVELS} up — as one list read the same way as a sheet's own.
     */
    public List<Rate> effective(String sheetId) {
        return inForce(effectiveWindows(sheetId));
    }

    /**
     * The rates of {@link #effective} as the claims see them, each entry marked with the window of claims that
     * see it (see {@link Rate}): a forward-only rate is seen only by claims added after it was saved.
     */
    public List<Rate> effectiveWindows(String sheetId) {
        List<List<Stored>> levels = new java.util.ArrayList<>();
        for (String s : lineage(sheetId)) {
            levels.add(stored(s));
        }
        return windows(levels, false);
    }

    /** The rate (a percent) of the grade a claim of the added sequence sees on the date; null when none applies. */
    public java.math.BigDecimal claimRateOn(String sheetId, String grade, java.time.LocalDate date, long addedSeq) {
        if (grade == null) {
            return null;
        }
        String rate = rateOn(seenBy(effectiveWindows(sheetId), addedSeq), grade, date);
        return rate == null ? null : new java.math.BigDecimal(rate);
    }

    /** The rates the sheet's parent sheets supply (marked inherited); empty when it has no parent. */
    public List<Rate> inherited(String sheetId) {
        List<String> chain = lineage(sheetId);
        List<List<Stored>> levels = new java.util.ArrayList<>();
        for (String s : chain.subList(1, chain.size())) {
            levels.add(stored(s));
        }
        return levels.isEmpty() ? List.of() : windows(levels, true);
    }

    /** The sheet's own rates followed by the rates its parent sheets supply (marked inherited). */
    public List<Rate> withInherited(String sheetId) {
        List<Rate> all = new java.util.ArrayList<>(list(sheetId));
        all.addAll(inherited(sheetId));
        return all;
    }

    /**
     * One list of rates that gives, for each grade and date, the rate of the first level (nearest
     * first) with one in force on that date.
     */
    static List<Rate> flatten(List<List<Rate>> levels, boolean inherited) {
        java.util.TreeSet<String> grades = new java.util.TreeSet<>();
        for (List<Rate> level : levels) {
            for (Rate r : level) {
                grades.add(r.grade());
            }
        }
        List<Rate> out = new java.util.ArrayList<>();
        for (String grade : grades) {
            java.util.TreeSet<java.time.LocalDate> points = new java.util.TreeSet<>();
            for (List<Rate> level : levels) {
                for (Rate r : level) {
                    if (!r.grade().equals(grade)) {
                        continue;
                    }
                    if (r.from() != null) {
                        points.add(java.time.LocalDate.parse(r.from()));
                    }
                    if (r.to() != null) {
                        points.add(java.time.LocalDate.parse(r.to()).plusDays(1));
                    }
                }
            }
            List<java.time.LocalDate> starts = new java.util.ArrayList<>();
            starts.add(null);
            starts.addAll(points);
            String[] open = null; // the segment being built: rate, from
            for (int i = 0; i < starts.size(); i++) {
                java.time.LocalDate start = starts.get(i);
                java.time.LocalDate probe = start != null ? start
                        : points.isEmpty() ? java.time.LocalDate.of(2000, 1, 1) : points.first().minusDays(1);
                String value = null;
                for (List<Rate> level : levels) {
                    value = rateOn(level, grade, probe);
                    if (value != null) {
                        break;
                    }
                }
                if (open != null && !open[0].equals(value)) {
                    out.add(new Rate(grade, open[0], open[1], start.minusDays(1).toString(), inherited));
                    open = null;
                }
                if (open == null && value != null) {
                    open = new String[] { value, start == null ? null : start.toString() };
                }
            }
            if (open != null) {
                out.add(new Rate(grade, open[0], open[1], null, inherited));
            }
        }
        return out;
    }

    /** The grade's rate in force on the date in a list (latest from-date on or before it; none = from
     * the start), null when none applies or that rate's to-date is before the date. */
    public static String rateOn(List<Rate> rateList, String grade, java.time.LocalDate on) {
        String date = on.toString();
        Rate best = null;
        for (Rate r : rateList) {
            if (!r.grade().equals(grade) || (r.from() != null && r.from().compareTo(date) > 0)) {
                continue;
            }
            if (best == null || (best.from() == null ? "" : best.from())
                    .compareTo(r.from() == null ? "" : r.from()) < 0) {
                best = r;
            }
        }
        if (best == null || (best.to() != null && best.to().compareTo(date) < 0)) {
            return null;
        }
        return best.rate();
    }

    /** Set a grade's rate from a date: a rate of that grade from that same date is kept as an older
     * version and the new one (its to-date included) becomes the newest version, the one in force. */
    public Rate set(String sheetId, RateFields fields) {
        Date from = fields.from() == null ? null : Date.valueOf(fields.from());
        Date to = fields.to() == null ? null : Date.valueOf(fields.to());
        java.time.LocalDate today = sheets.today(sheetId);
        // a rate from the sheet's today or later is forward-only: only claims added after it see it
        Long forward = fields.from() != null && !fields.from().isBefore(today)
                ? jdbc.queryForObject("SELECT NEXT VALUE FOR claim_added_seq", Long.class)
                : null;
        List<Integer> current = jdbc.queryForList("SELECT version FROM grade_rate WHERE sheet_id = ? AND grade = ? "
                + "AND from_date IS NOT DISTINCT FROM ?", Integer.class, sheetId, fields.grade(), from);
        int version = 1;
        if (current.isEmpty()) {
            jdbc.update("INSERT INTO grade_rate (sheet_id, grade, rate, from_date, to_date, version, forward_seq) "
                    + "VALUES (?, ?, ?, ?, ?, 1, ?)", sheetId, fields.grade(), fields.rate(), from, to, forward);
        } else {
            version = current.get(0) + 1;
            jdbc.update("INSERT INTO grade_rate_version (sheet_id, grade, from_date, version, rate, to_date, forward_seq) "
                    + "SELECT sheet_id, grade, from_date, version, rate, to_date, forward_seq FROM grade_rate WHERE sheet_id = ? "
                    + "AND grade = ? AND from_date IS NOT DISTINCT FROM ?", sheetId, fields.grade(), from);
            jdbc.update("UPDATE grade_rate SET rate = ?, to_date = ?, version = ?, forward_seq = ? WHERE sheet_id = ? "
                    + "AND grade = ? AND from_date IS NOT DISTINCT FROM ?", fields.rate(), to, version, forward, sheetId,
                    fields.grade(), from);
        }
        jdbc.update("INSERT INTO grade_rate_history (sheet_id, grade, rate, from_date, to_date, made_on, forward_seq) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", sheetId, fields.grade(), fields.rate(), from, to,
                Date.valueOf(today), forward);
        return new Rate(fields.grade(), fields.rate().toPlainString(),
                fields.from() == null ? null : fields.from().toString(),
                fields.to() == null ? null : fields.to().toString(), false, version, forward, null);
    }

    /**
     * Withdraw the newest version of a grade's rate from a from-date (null: from the start): the version before
     * it becomes the one in force again; with none before it the rate is gone. False when there is no such rate.
     */
    public boolean withdraw(String sheetId, String grade, java.time.LocalDate fromDate) {
        Date from = fromDate == null ? null : Date.valueOf(fromDate);
        List<Integer> current = jdbc.queryForList("SELECT version FROM grade_rate WHERE sheet_id = ? AND grade = ? "
                + "AND from_date IS NOT DISTINCT FROM ?", Integer.class, sheetId, grade, from);
        if (current.isEmpty()) {
            return false;
        }
        Date today = Date.valueOf(sheets.today(sheetId));
        List<Long> older = jdbc.queryForList("SELECT id FROM grade_rate_version WHERE sheet_id = ? AND grade = ? "
                + "AND from_date IS NOT DISTINCT FROM ? ORDER BY version DESC, id DESC", Long.class, sheetId, grade, from);
        if (older.isEmpty()) {
            jdbc.update("DELETE FROM grade_rate WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                    sheetId, grade, from);
            jdbc.update("INSERT INTO grade_rate_history (sheet_id, grade, rate, from_date, to_date, made_on, forward_seq, "
                    + "withdrawn) VALUES (?, ?, 0, ?, NULL, ?, NULL, TRUE)", sheetId, grade, from, today);
            return true;
        }
        long id = older.get(0);
        jdbc.update("UPDATE grade_rate SET (rate, to_date, version, forward_seq) = (SELECT rate, to_date, version, "
                + "forward_seq FROM grade_rate_version WHERE id = ?) WHERE sheet_id = ? AND grade = ? "
                + "AND from_date IS NOT DISTINCT FROM ?", id, sheetId, grade, from);
        jdbc.update("INSERT INTO grade_rate_history (sheet_id, grade, rate, from_date, to_date, made_on, forward_seq) "
                + "SELECT sheet_id, grade, rate, from_date, to_date, ?, forward_seq FROM grade_rate_version WHERE id = ?",
                today, id);
        jdbc.update("DELETE FROM grade_rate_version WHERE id = ?", id);
        return true;
    }

    /** Remove every rate (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM grade_rate");
        jdbc.update("DELETE FROM grade_rate_version");
        jdbc.update("DELETE FROM grade_rate_history");
    }
}
