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
 * {@link LocalDate#MIN} (it applies from the beginning of time).
 */
public final class RateTable {
    private final Map<String, NavigableMap<LocalDate, BigDecimal>> byGrade = new TreeMap<>();

    void put(String grade, LocalDate from, BigDecimal rate) {
        byGrade.computeIfAbsent(grade, g -> new TreeMap<>()).put(from == null ? LocalDate.MIN : from, rate);
    }

    /** The grade's rate in force on {@code date}: the one with the latest from-date on or before it; null when none. */
    public BigDecimal on(String grade, LocalDate date) {
        NavigableMap<LocalDate, BigDecimal> rates = grade == null ? null : byGrade.get(grade);
        if (rates == null || date == null) {
            return null;
        }
        Map.Entry<LocalDate, BigDecimal> e = rates.floorEntry(date);
        return e == null ? null : e.getValue();
    }

    /** The rate in force on {@code date} for each grade that has one, in grade order. */
    List<RateResponse> inForce(LocalDate date) {
        List<RateResponse> list = new ArrayList<>();
        for (String grade : byGrade.keySet()) {
            BigDecimal rate = on(grade, date);
            if (rate != null) {
                list.add(new RateResponse(grade, rate.toPlainString(), null));
            }
        }
        return list;
    }

    /** Every rate, in grade order then from-date order (no from-date first). */
    List<RateResponse> all() {
        List<RateResponse> list = new ArrayList<>();
        byGrade.forEach((grade, rates) -> rates.forEach((from, rate) -> list.add(new RateResponse(grade,
                rate.toPlainString(), LocalDate.MIN.equals(from) ? null : from.toString()))));
        return list;
    }
}
