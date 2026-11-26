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
 * no from-date, which applies from the beginning of time), optionally ending on a to-date it applies through.
 */
public final class Rates {
    private record Entry(BigDecimal rate, LocalDate to, int version) {
    }

    /** A rate as it was set, in the order set: {@code seq} places it in time against the claims added. */
    private record Logged(long seq, String grade, LocalDate from, BigDecimal rate, LocalDate to, boolean forwardOnly) {
    }

    private final Map<String, NavigableMap<LocalDate, Entry>> byGrade = new TreeMap<>();

    /** Every rate set on the sheet, in the order set (to work out the rates a claim added earlier keeps). */
    private final List<Logged> log = new ArrayList<>();

    /** Grades given one rate on every date (a preview): they apply whatever the claim. */
    private final Map<String, BigDecimal> only = new TreeMap<>();

    /** The rates as a claim added at a given place in time sees them, by that place. */
    private final Map<Long, Rates> forClaims = new java.util.HashMap<>();

    /** The parent sheet's rates (with their own parents), used for a grade with no rate in force here; null: none. */
    private Rates parent;

    void inherit(Rates parent) {
        this.parent = parent;
    }

    /** Set the grade's rate from the date as a newer version of any already put for it (as when replaying the log). */
    void put(String grade, LocalDate from, BigDecimal rate, LocalDate to) {
        NavigableMap<LocalDate, Entry> rates = byGrade.computeIfAbsent(grade, g -> new TreeMap<>());
        LocalDate key = from == null ? LocalDate.MIN : from;
        Entry was = rates.get(key);
        rates.put(key, new Entry(rate, to, was == null ? 1 : was.version() + 1));
    }

    /** Set the grade's rate from the date as the given version (its newest). */
    void put(String grade, LocalDate from, BigDecimal rate, LocalDate to, int version) {
        byGrade.computeIfAbsent(grade, g -> new TreeMap<>()).put(from == null ? LocalDate.MIN : from,
                new Entry(rate, to, version));
    }

    /** Record a rate as set, in the order set; a forward-only one applies only to claims added after it. */
    void logged(long seq, String grade, LocalDate from, BigDecimal rate, LocalDate to, boolean forwardOnly) {
        log.add(new Logged(seq, grade, from, rate, to, forwardOnly));
    }

    /**
     * The rates a claim added at {@code claimSeq} uses: every rate, but those forward-only rates saved after the
     * claim was added (here or on a parent sheet) left out, so it keeps the rates that applied to it.
     */
    public Rates forClaim(long claimSeq) {
        Rates cached = forClaims.get(claimSeq);
        if (cached != null) {
            return cached;
        }
        Rates up = parent == null ? null : parent.forClaim(claimSeq);
        boolean skips = log.stream().anyMatch(l -> l.forwardOnly() && l.seq() > claimSeq);
        Rates result;
        if (!skips && up == parent) {
            result = this;
        } else {
            result = new Rates();
            result.parent = up;
            if (skips) {
                for (Logged l : log) {
                    if (!(l.forwardOnly() && l.seq() > claimSeq)) {
                        result.put(l.grade(), l.from(), l.rate(), l.to());
                    }
                }
            } else {
                byGrade.forEach((g, rates) -> result.byGrade.put(g, new TreeMap<>(rates)));
            }
            only.forEach((g, rate) -> {
                NavigableMap<LocalDate, Entry> one = new TreeMap<>();
                one.put(LocalDate.MIN, new Entry(rate, null, 1));
                result.byGrade.put(g, one);
            });
        }
        forClaims.put(claimSeq, result);
        return result;
    }

    /** The rate in force on the date: the one with the latest from-date on or before it, unless it ended before. */
    private static Map.Entry<LocalDate, Entry> inForce(NavigableMap<LocalDate, Entry> rates, LocalDate date) {
        if (rates == null) {
            return null;
        }
        Map.Entry<LocalDate, Entry> e = rates.floorEntry(date);
        if (e == null || (e.getValue().to() != null && date.isAfter(e.getValue().to()))) {
            return null;
        }
        return e;
    }

    private static Rate toRate(String grade, LocalDate from, Entry entry) {
        return new Rate(grade, entry.rate().toPlainString(), LocalDate.MIN.equals(from) ? null : from.toString(),
                entry.to() == null ? null : entry.to().toString(), entry.version());
    }

    /** The rate of the grade in force on the date: the one with the latest from-date on or before it, when the date
     *  is not after its to-date; null when none. */
    public BigDecimal on(String grade, LocalDate date) {
        Map.Entry<LocalDate, Entry> e = inForce(byGrade.get(grade), date);
        if (e != null) {
            return e.getValue().rate();
        }
        return parent == null ? null : parent.on(grade, date);
    }

    /** Every rate, in grade then from-date order (no from-date first). */
    public List<Rate> all() {
        List<Rate> list = new ArrayList<>();
        byGrade.forEach((grade, rates) -> rates.forEach((from, entry) -> list.add(toRate(grade, from, entry))));
        return list;
    }

    /** Each grade's rate in force on the date (here, else inherited from the parents), in grade order; a grade with
     *  none in force is left out. */
    public List<Rate> current(LocalDate date) {
        Map<String, Rate> found = new TreeMap<>();
        byGrade.forEach((grade, rates) -> {
            Map.Entry<LocalDate, Entry> e = inForce(rates, date);
            if (e != null) {
                found.put(grade, toRate(grade, e.getKey(), e.getValue()));
            }
        });
        if (parent != null) {
            for (Rate r : parent.current(date)) {
                found.putIfAbsent(r.grade(), r);
            }
        }
        return new ArrayList<>(found.values());
    }

    /** A copy of these rates with the grade's every rate replaced by one rate that applies on every date. */
    public Rates withOnly(String grade, BigDecimal rate) {
        Rates copy = new Rates();
        copy.parent = parent;
        byGrade.forEach((g, rates) -> copy.byGrade.put(g, new TreeMap<>(rates)));
        copy.log.addAll(log);
        copy.only.putAll(only);
        copy.only.put(grade, rate);
        NavigableMap<LocalDate, Entry> only = new TreeMap<>();
        only.put(LocalDate.MIN, new Entry(rate, null, 1));
        copy.byGrade.put(grade, only);
        return copy;
    }
}
