package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * A sheet's rates: per grade, the rates by from-date. A rate with no from-date is keyed by
 * {@link LocalDate#MIN} (it applies from the beginning of time). A rate may carry a to-date: it applies through
 * that date, and after it (until a later rate's from-date) the grade has no rate. A table may fall back to its
 * parent sheet's table: a grade with no rate in force on a date here takes the parent's for that grade and date
 * (the chain of fall-backs goes on, for a cloned sheet, to the tables of the sheet it was cloned from).
 */
public final class RateTable {
    /** A rate, its to-date (null = no end) and its version count (the newest version's number). */
    private record Entry(BigDecimal rate, LocalDate to, int versions) {
    }

    /** A rate as put, with the sequence it was saved at when forward-only (null = applies to every claim). */
    private record Row(String grade, LocalDate from, LocalDate to, BigDecimal rate, int version, Long forwardSeq) {
    }

    private final Map<String, NavigableMap<LocalDate, Entry>> byGrade = new TreeMap<>();

    /** Every rate put, in the order put (oldest version first). */
    private final List<Row> rows = new ArrayList<>();

    /** Whether any rate here (or up the parents) is forward-only. */
    private boolean forward;

    /** The parent sheet's table a grade with no rate in force here falls back to; null when none. */
    private RateTable parent;

    void fallBackTo(RateTable parent) {
        this.parent = parent;
    }

    /** Whether a rate here or up the parents is forward-only. */
    private boolean anyForward() {
        return forward || (parent != null && parent.anyForward());
    }

    /**
     * The rates that apply to a claim added at {@code addedSeq} (null = before every forward-only rate): every rate
     * but the forward-only ones saved after the claim was added.
     */
    public RateTable forClaim(Long addedSeq) {
        if (!anyForward()) {
            return this;
        }
        RateTable copy = new RateTable();
        for (Row row : rows) {
            if (row.forwardSeq() == null || (addedSeq != null && addedSeq > row.forwardSeq())) {
                copy.put(row.grade(), row.from(), row.to(), row.rate(), row.version(), null);
            }
        }
        copy.parent = parent == null ? null : parent.forClaim(addedSeq);
        return copy;
    }

    void put(String grade, LocalDate from, LocalDate to, BigDecimal rate) {
        put(grade, from, to, rate, 1);
    }

    /** Put a rate as its {@code version}: the newest version put for a grade and from-date is the one kept. */
    void put(String grade, LocalDate from, LocalDate to, BigDecimal rate, int version) {
        put(grade, from, to, rate, version, null);
    }

    /**
     * Put a rate as its {@code version}; a forward-only one carries the sequence it was saved at and applies only to
     * claims added after it (see {@link #forClaim(Long)}), though it shows as in force like any other.
     */
    void put(String grade, LocalDate from, LocalDate to, BigDecimal rate, int version, Long forwardSeq) {
        rows.add(new Row(grade, from, to, rate, version, forwardSeq));
        forward |= forwardSeq != null;
        byGrade.computeIfAbsent(grade, g -> new TreeMap<>()).put(from == null ? LocalDate.MIN : from,
                new Entry(rate, to, version));
    }

    /**
     * The grade's rate in force on {@code date}: the one with the latest from-date on or before it, unless its
     * to-date is before {@code date}; null when none.
     */
    public BigDecimal on(String grade, LocalDate date) {
        BigDecimal own = own(grade, date);
        return own != null || parent == null ? own : parent.on(grade, date);
    }

    /** The grade's rate in force on {@code date} on this sheet alone (no parent); null when none. */
    private BigDecimal own(String grade, LocalDate date) {
        NavigableMap<LocalDate, Entry> rates = grade == null ? null : byGrade.get(grade);
        if (rates == null || date == null) {
            return null;
        }
        Map.Entry<LocalDate, Entry> e = rates.floorEntry(date);
        if (e == null) {
            return null;
        }
        Entry entry = e.getValue();
        return entry.to() != null && date.isAfter(entry.to()) ? null : entry.rate();
    }

    /** Every grade with a rate here or up the parents, in grade order. */
    private java.util.SortedSet<String> grades() {
        java.util.SortedSet<String> grades = new java.util.TreeSet<>(byGrade.keySet());
        if (parent != null) {
            grades.addAll(parent.grades());
        }
        return grades;
    }

    /** The rate in force on {@code date} for each grade that has one, in grade order. */
    List<RateResponse> inForce(LocalDate date) {
        List<RateResponse> list = new ArrayList<>();
        for (String grade : grades()) {
            BigDecimal rate = on(grade, date);
            if (rate != null) {
                list.add(new RateResponse(grade, rate.toPlainString(), null, null, null));
            }
        }
        return list;
    }

    /**
     * For each grade with a rate here or up the parents (grade order) and each month of {@code year}, the rate in
     * force on the first day of that month (null = none).
     */
    List<RateMonthResponse> calendar(int year) {
        List<RateMonthResponse> list = new ArrayList<>();
        for (String grade : grades()) {
            for (int m = 1; m <= 12; m++) {
                LocalDate first = LocalDate.of(year, m, 1);
                BigDecimal rate = on(grade, first);
                list.add(new RateMonthResponse(grade, first.toString().substring(0, 7),
                        rate == null ? null : rate.toPlainString()));
            }
        }
        return list;
    }

    /** Every rate (its newest version, with its version count), in grade order then from-date order (no from-date first). */
    List<RateResponse> all() {
        List<RateResponse> list = new ArrayList<>();
        byGrade.forEach((grade, rates) -> rates.forEach((from, entry) -> list.add(new RateResponse(grade,
                entry.rate().toPlainString(), LocalDate.MIN.equals(from) ? null : from.toString(),
                entry.to() == null ? null : entry.to().toString(), entry.versions()))));
        return list;
    }

    /** A copy of this table in which {@code grade} has {@code rate} on every date (its other rates replaced). */
    RateTable withFlat(String grade, BigDecimal rate) {
        RateTable copy = new RateTable();
        for (Row row : rows) {
            if (!row.grade().equals(grade)) {
                copy.put(row.grade(), row.from(), row.to(), row.rate(), row.version(), row.forwardSeq());
            }
        }
        copy.put(grade, null, null, rate);
        copy.parent = parent;
        return copy;
    }
}
