package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.rate.RateResponse;

/**
 * The figures the screen shows for a person's claims, worked the same way: a settled claim's fixed
 * due, else the figure its last statement bound it to, else its amount at its grade's rate in force
 * on its date (half to even, two decimals) but never below the sheet's floor; null (n/a) when there is none.
 */
public final class Dues {

    private final List<RateResponse> rates;
    private final BigDecimal floor;

    public Dues(List<RateResponse> rates, BigDecimal floor) {
        this.rates = rates;
        this.floor = floor;
    }

    /** A live figure raised to the floor; null (n/a) stays null. */
    public static BigDecimal floored(BigDecimal due, BigDecimal floor) {
        return due == null || floor == null || due.compareTo(floor) >= 0 ? due : floor.setScale(2);
    }

    /** Only open and settled claims count toward claimed, due-total and the totals. */
    public static boolean counts(ClaimResponse c) {
        return "OPEN".equals(c.status()) || "SETTLED".equals(c.status());
    }

    /**
     * Whether a claim counts toward the live totals (claimed, due-totals, a period's total): it
     * counts, and it is not an open claim of a person on hold.
     */
    public static boolean live(ClaimResponse c, boolean held) {
        return counts(c) && !(held && "OPEN".equals(c.status()));
    }

    /** A claim that keeps a figure whatever the rates: settled with a fixed due, or bound by a statement. */
    static boolean kept(ClaimResponse c) {
        return ("SETTLED".equals(c.status()) && c.settledDue() != null) || (c.stated() && c.statedDue() != null);
    }

    /** The grade's rate in force on a date (yyyy-mm-dd); null when none applies. */
    BigDecimal rateOn(String grade, String date) {
        RateResponse found = null;
        for (RateResponse r : rates) { // by grade, then from-date with the one from the start first
            if (r.grade().equals(grade) && (r.from() == null || r.from().compareTo(date) <= 0)) {
                found = r;
            }
        }
        return found == null ? null : new BigDecimal(found.rate());
    }

    public BigDecimal due(ClaimResponse c, String grade) {
        if ("SETTLED".equals(c.status()) && c.settledDue() != null) {
            return new BigDecimal(c.settledDue());
        }
        if (c.stated()) {
            return c.statedDue() == null ? null : new BigDecimal(c.statedDue());
        }
        BigDecimal rate = rateOn(grade, c.date());
        return rate == null ? null
                : floored(new BigDecimal(c.amount()).multiply(rate).movePointLeft(2).setScale(2, RoundingMode.HALF_EVEN),
                        floor);
    }

    /** The due-total of a person's claims; null (n/a) when no rate is in force today and no claim keeps a figure. */
    BigDecimal dueTotal(List<ClaimResponse> claims, String grade, String today) {
        List<ClaimResponse> counting = claims.stream().filter(Dues::counts).toList();
        if (rateOn(grade, today) == null && counting.stream().noneMatch(Dues::kept)) {
            return null;
        }
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        for (ClaimResponse c : counting) {
            BigDecimal d = due(c, grade);
            if (d != null) {
                sum = sum.add(d);
            }
        }
        return sum;
    }
}
