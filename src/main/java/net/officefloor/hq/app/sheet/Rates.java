package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * The rates set on a sheet: per grade, each rate keyed by its from-date ({@link LocalDate#MIN} for a rate with
 * no from-date, which applies from the beginning of time).
 */
public final class Rates {
    private final Map<String, NavigableMap<LocalDate, BigDecimal>> byGrade = new TreeMap<>();

    void put(String grade, LocalDate from, BigDecimal rate) {
        byGrade.computeIfAbsent(grade, g -> new TreeMap<>()).put(from == null ? LocalDate.MIN : from, rate);
    }

    /** The rate of the grade in force on the date: the one with the latest from-date on or before it; null when none. */
    public BigDecimal on(String grade, LocalDate date) {
        NavigableMap<LocalDate, BigDecimal> rates = byGrade.get(grade);
        if (rates == null) {
            return null;
        }
        Map.Entry<LocalDate, BigDecimal> e = rates.floorEntry(date);
        return e == null ? null : e.getValue();
    }

    /** Every rate, in grade then from-date order (no from-date first). */
    public List<Rate> all() {
        List<Rate> list = new ArrayList<>();
        byGrade.forEach((grade, rates) -> rates.forEach((from, rate) -> list.add(
                new Rate(grade, rate.toPlainString(), LocalDate.MIN.equals(from) ? null : from.toString()))));
        return list;
    }

    /** Each grade's rate in force on the date, in grade order; a grade with none in force is left out. */
    public List<Rate> current(LocalDate date) {
        List<Rate> list = new ArrayList<>();
        byGrade.forEach((grade, rates) -> {
            Map.Entry<LocalDate, BigDecimal> e = rates.floorEntry(date);
            if (e != null) {
                list.add(new Rate(grade, e.getValue().toPlainString(),
                        LocalDate.MIN.equals(e.getKey()) ? null : e.getKey().toString()));
            }
        });
        return list;
    }
}
