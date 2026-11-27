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
 * parent sheet's table: a grade with no rate in force on a date here takes the parent's for that grade and date.
 */
public final class RateTable {
    /** A rate, its to-date (null = no end) and its version count (the newest version's number). */
    private record Entry(BigDecimal rate, LocalDate to, int versions) {
    }

    private final Map<String, NavigableMap<LocalDate, Entry>> byGrade = new TreeMap<>();

    /** The parent sheet's table a grade with no rate in force here falls back to; null when none. */
    private RateTable parent;

    void fallBackTo(RateTable parent) {
        this.parent = parent;
    }

    void put(String grade, LocalDate from, LocalDate to, BigDecimal rate) {
        put(grade, from, to, rate, 1);
    }

    /** Put a rate as its {@code version}: the newest version put for a grade and from-date is the one kept. */
    void put(String grade, LocalDate from, LocalDate to, BigDecimal rate, int version) {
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
        byGrade.forEach((g, rates) -> {
            if (!g.equals(grade)) {
                copy.byGrade.put(g, new TreeMap<>(rates));
            }
        });
        copy.put(grade, null, null, rate);
        copy.parent = parent;
        return copy;
    }
}
