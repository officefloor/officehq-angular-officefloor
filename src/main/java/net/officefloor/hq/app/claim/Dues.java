package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;
import net.officefloor.hq.app.rate.Rate;

/** What is due on claims — the same rules the screen shows. */
public final class Dues {
    private Dues() {
    }

    /** Only OPEN and SETTLED claims count toward claimed and due totals. */
    public static boolean counts(Claim c) {
        return c.status() == ClaimStatus.OPEN || c.status() == ClaimStatus.SETTLED;
    }

    /** Whether the claim counts in live totals: it counts, and is not OPEN while its person is held. */
    public static boolean countsLive(Claim c, boolean held) {
        return counts(c) && !(held && c.status() == ClaimStatus.OPEN);
    }

    /** Whether the claim keeps a figure that does not follow the rates: fixed at settling, or bound by a statement. */
    public static boolean hasFixedFigure(Claim c) {
        return (c.status() == ClaimStatus.SETTLED && c.settledDue() != null) || (c.stated() && c.statedDue() != null);
    }

    /**
     * The claim's due figure (null: n/a): the figure fixed when it was settled, else the figure its
     * person's last statement bound it to, else the amount at {@code rateOnDate} (the rate of its
     * person's grade in force on the claim's date; null when none), rounded half to even, and at
     * least the sheet's {@code floor} (a fixed figure is not floored again).
     */
    public static BigDecimal figure(Claim c, Rate rateOnDate, BigDecimal floor) {
        if (c.status() == ClaimStatus.SETTLED && c.settledDue() != null) {
            return c.settledDue();
        }
        if (c.stated()) {
            return c.statedDue();
        }
        if (rateOnDate == null) {
            return null;
        }
        BigDecimal live = c.amount().multiply(rateOnDate.pct()).movePointLeft(2).setScale(2, RoundingMode.HALF_EVEN);
        return floor != null && live.compareTo(floor) < 0 ? floor.setScale(2) : live;
    }

    /**
     * A person's due-total: the sum of the figures of their claims that count (a claim without one
     * adds nothing). Null (n/a) when their grade has no rate in force on {@code today} and no counted
     * claim keeps a fixed figure.
     */
    public static BigDecimal total(List<Claim> claims, LocalDate today, Function<LocalDate, Rate> rateOn,
            BigDecimal floor) {
        return total(claims, false, today, rateOn, floor);
    }

    /** As {@link #total(List, LocalDate, Function, BigDecimal)}, leaving out OPEN claims when the person is held. */
    public static BigDecimal total(List<Claim> claims, boolean held, LocalDate today, Function<LocalDate, Rate> rateOn,
            BigDecimal floor) {
        List<Claim> counted = claims.stream().filter(c -> countsLive(c, held)).toList();
        if (rateOn.apply(today) == null && counted.stream().noneMatch(Dues::hasFixedFigure)) {
            return null;
        }
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (Claim c : counted) {
            BigDecimal due = figure(c, rateOn.apply(c.date()), floor);
            if (due != null) {
                total = total.add(due);
            }
        }
        return total;
    }
}
