package net.officefloor.hq.app.rate;

import java.sql.Date;
import java.util.List;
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

    /** The sheet's rates, by grade then from-date (the one from the start first). */
    public List<Rate> list(String sheetId) {
        return jdbc.query("SELECT grade, rate, from_date, to_date, version FROM grade_rate WHERE sheet_id = ? "
                + "ORDER BY grade, from_date NULLS FIRST",
                (rs, i) -> {
                    Date from = rs.getDate(3);
                    Date to = rs.getDate(4);
                    return new Rate(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(),
                            from == null ? null : from.toLocalDate().toString(),
                            to == null ? null : to.toLocalDate().toString(), false, rs.getInt(5));
                }, sheetId);
    }

    /** How many parent sheets up a grade's rate is looked for when a sheet has none in force. */
    public static final int PARENT_LEVELS = 3;

    /** The sheet then its parent sheets whose rates apply, nearest first. */
    public List<String> lineage(String sheetId) {
        return net.officefloor.hq.app.settings.SettingsStore.lineage(jdbc, sheetId, PARENT_LEVELS);
    }

    /**
     * The rates in force on the sheet: its own where one is in force, else its parent's, then the
     * parent's parent, up to {@link #PARENT_LEVELS} up — as one list read the same way as a sheet's own.
     */
    public List<Rate> effective(String sheetId) {
        List<String> chain = lineage(sheetId);
        if (chain.size() == 1) {
            return list(sheetId);
        }
        List<List<Rate>> levels = new java.util.ArrayList<>();
        for (String s : chain) {
            levels.add(list(s));
        }
        return flatten(levels, false);
    }

    /** The rates the sheet's parent sheets supply (marked inherited); empty when it has no parent. */
    public List<Rate> inherited(String sheetId) {
        List<String> chain = lineage(sheetId);
        List<List<Rate>> levels = new java.util.ArrayList<>();
        for (String s : chain.subList(1, chain.size())) {
            levels.add(list(s));
        }
        return levels.isEmpty() ? List.of() : flatten(levels, true);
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
    static String rateOn(List<Rate> rateList, String grade, java.time.LocalDate on) {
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
        List<Integer> current = jdbc.queryForList("SELECT version FROM grade_rate WHERE sheet_id = ? AND grade = ? "
                + "AND from_date IS NOT DISTINCT FROM ?", Integer.class, sheetId, fields.grade(), from);
        int version = 1;
        if (current.isEmpty()) {
            jdbc.update("INSERT INTO grade_rate (sheet_id, grade, rate, from_date, to_date, version) VALUES (?, ?, ?, ?, ?, 1)",
                    sheetId, fields.grade(), fields.rate(), from, to);
        } else {
            version = current.get(0) + 1;
            jdbc.update("INSERT INTO grade_rate_version (sheet_id, grade, from_date, version, rate, to_date) "
                    + "SELECT sheet_id, grade, from_date, version, rate, to_date FROM grade_rate WHERE sheet_id = ? "
                    + "AND grade = ? AND from_date IS NOT DISTINCT FROM ?", sheetId, fields.grade(), from);
            jdbc.update("UPDATE grade_rate SET rate = ?, to_date = ?, version = ? WHERE sheet_id = ? AND grade = ? "
                    + "AND from_date IS NOT DISTINCT FROM ?", fields.rate(), to, version, sheetId, fields.grade(), from);
        }
        jdbc.update("INSERT INTO grade_rate_history (sheet_id, grade, rate, from_date, to_date, made_on) "
                + "VALUES (?, ?, ?, ?, ?, ?)", sheetId, fields.grade(), fields.rate(), from, to,
                Date.valueOf(sheets.today(sheetId)));
        return new Rate(fields.grade(), fields.rate().toPlainString(),
                fields.from() == null ? null : fields.from().toString(),
                fields.to() == null ? null : fields.to().toString(), false, version);
    }

    /** Remove every rate (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM grade_rate");
        jdbc.update("DELETE FROM grade_rate_version");
        jdbc.update("DELETE FROM grade_rate_history");
    }
}
