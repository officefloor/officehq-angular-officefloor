package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.person.HoldSpan;
import net.officefloor.hq.app.settings.SettingsStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * The sheet as it stood at the end of a date: every change made while the sheet's today was on or before
 * that date counts, every later change does not (each change is kept with made_on, the sheet's today when
 * it was made; a change kept from before that history began, with none, counts always).
 */
@Service
public class AsOfStore {

    private final JdbcTemplate jdbc;

    public AsOfStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A person as they stood: when added (null: always), retired from (null: not retired) and held. */
    public record PersonThen(LocalDate addedOn, String retiredFrom, List<HoldSpan> holds) {

        /** Whether they were on the sheet at the end of the date. */
        public boolean existed(LocalDate asOf) {
            return addedOn == null || !addedOn.isAfter(asOf);
        }

        /** Whether their OPEN or PENDING claim dated on the date was kept out of the totals on asOf. */
        public boolean heldOn(String date, LocalDate asOf) {
            // a hold keeps a claim in every total (it only takes the person's pool cut)
            return (retiredFrom != null && retiredFrom.compareTo(asOf.toString()) <= 0);
        }
    }

    /** The person on the sheet as they stood at the end of asOf; null when there is no such person. */
    public PersonThen person(String sheetId, long personId, LocalDate asOf) {
        List<PersonThen> found = jdbc.query("SELECT added_on, retired_from, retired_on FROM person WHERE sheet_id = ? AND id = ?",
                (rs, i) -> {
                    Date added = rs.getDate(1);
                    Date retired = rs.getDate(2);
                    Date retiredOn = rs.getDate(3);
                    boolean retiredThen = retired != null && (retiredOn == null || !retiredOn.toLocalDate().isAfter(asOf));
                    return new PersonThen(added == null ? null : added.toLocalDate(),
                            retiredThen ? retired.toLocalDate().toString() : null, List.of());
                }, sheetId, personId);
        if (found.isEmpty()) {
            return null;
        }
        List<HoldSpan> holds = jdbc.query("SELECT from_date, to_date FROM person_hold WHERE sheet_id = ? AND person_id = ? "
                + "AND (made_on IS NULL OR made_on <= ?) ORDER BY id", (rs, i) -> {
                    Date from = rs.getDate(1);
                    Date to = rs.getDate(2);
                    return new HoldSpan(from == null ? null : from.toLocalDate().toString(),
                            to == null ? null : to.toLocalDate().toString());
                }, sheetId, personId, Date.valueOf(asOf));
        PersonThen p = found.get(0);
        return new PersonThen(p.addedOn(), p.retiredFrom(), holds);
    }

    /** When the person's last statement was taken (the sheet's today then); null when none or not known. */
    public LocalDate lastStatementMadeOn(String sheetId, long personId) {
        List<LocalDate> found = jdbc.query("SELECT made_on FROM person_statement WHERE sheet_id = ? AND person_id = ? "
                + "ORDER BY seq DESC FETCH FIRST 1 ROWS ONLY", (rs, i) -> {
                    Date d = rs.getDate(1);
                    return d == null ? LocalDate.MIN : d.toLocalDate();
                }, sheetId, personId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The grade the person held on the date, as recorded at the end of asOf; null when none. */
    public String gradeOn(String sheetId, long personId, LocalDate date, LocalDate asOf) {
        Map<LocalDate, String> byFrom = new LinkedHashMap<>();
        jdbc.query("SELECT from_date, grade FROM person_grade_history WHERE sheet_id = ? AND person_id = ? "
                + "AND made_on <= ? ORDER BY id", rs -> {
                    Date from = rs.getDate(1);
                    byFrom.put(from == null ? null : from.toLocalDate(), rs.getString(2));
                }, sheetId, personId, Date.valueOf(asOf));
        LocalDate best = null;
        boolean found = false;
        for (LocalDate from : byFrom.keySet()) {
            if (from == null ? !found : (!from.isAfter(date) && (best == null || from.isAfter(best)))) {
                best = from;
                found = true;
            }
        }
        return found ? byFrom.get(best) : null;
    }

    private record RateThen(BigDecimal rate, LocalDate to) {
    }

    /**
     * The rate of a grade in force on the date, as recorded at the end of asOf, as a claim of the added sequence
     * sees it (a forward-only rate only for claims added after it was saved); null when none applies.
     */
    public BigDecimal rateOn(String sheetId, String grade, LocalDate date, LocalDate asOf, long addedSeq) {
        if (grade == null) {
            return null;
        }
        // the sheet's own rate, else its parent's, then the parent's parent, up so many levels
        for (String level : SettingsStore.rateLineage(jdbc, sheetId, net.officefloor.hq.app.rate.RateStore.PARENT_LEVELS)) {
            BigDecimal rate = ownRateOn(level, grade, date, asOf, addedSeq);
            if (rate != null) {
                return rate;
            }
        }
        return null;
    }

    private BigDecimal ownRateOn(String sheetId, String grade, LocalDate date, LocalDate asOf, long addedSeq) {
        Map<LocalDate, RateThen> byFrom = new LinkedHashMap<>();
        jdbc.query("SELECT from_date, rate, to_date, withdrawn FROM grade_rate_history WHERE sheet_id = ? AND grade = ? "
                + "AND made_on <= ? AND (forward_seq IS NULL OR forward_seq < ?) ORDER BY id", rs -> {
                    Date from = rs.getDate(1);
                    Date to = rs.getDate(3);
                    if (rs.getBoolean(4)) {
                        byFrom.remove(from == null ? null : from.toLocalDate());
                        return;
                    }
                    byFrom.put(from == null ? null : from.toLocalDate(),
                            new RateThen(rs.getBigDecimal(2), to == null ? null : to.toLocalDate()));
                }, sheetId, grade, Date.valueOf(asOf), addedSeq);
        LocalDate best = null;
        boolean found = false;
        for (LocalDate from : byFrom.keySet()) {
            if (from == null ? !found : (!from.isAfter(date) && (best == null || from.isAfter(best)))) {
                best = from;
                found = true;
            }
        }
        if (!found) {
            return null;
        }
        RateThen r = byFrom.get(best);
        return r.to() != null && r.to().isBefore(date) ? null : r.rate();
    }

    /** The values recorded for a dated setting at the end of asOf, oldest from-date first. */
    public SettingsStore.History setting(String sheetId, String key, LocalDate asOf) {
        Map<String, String> byFrom = new java.util.TreeMap<>();
        jdbc.query("SELECT from_date, setting_value FROM sheet_setting_dated_history WHERE sheet_id = ? "
                + "AND setting_key = ? AND made_on <= ? ORDER BY id", rs -> {
                    byFrom.put(rs.getDate(1).toLocalDate().toString(), rs.getString(2));
                }, sheetId, key, Date.valueOf(asOf));
        List<SettingsStore.DatedValue> entries = new ArrayList<>();
        byFrom.forEach((from, value) -> entries.add(new SettingsStore.DatedValue(from, value)));
        return new SettingsStore.History(entries);
    }
}
