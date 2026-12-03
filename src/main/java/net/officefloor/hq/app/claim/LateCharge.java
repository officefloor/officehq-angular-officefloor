package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.function.Function;

/**
 * The late charge on an overdue claim, worked out per 30-day boundary: for each full 30 days it is
 * overdue, the late percent in force on that boundary date (its due-by plus 30, 60, 90 ... days) of
 * the claim's figure plus the charges of the boundaries before it (the charge compounds), rounded to
 * cents like the claim's due (see {@link Rounding}), and the charges
 * added up; a boundary whose percent is 0.00 adds nothing. Never bound by a statement — it follows
 * the sheet's today until settling freezes it into the claim's due.
 */
public final class LateCharge {
    private LateCharge() {
    }

    /** Days in one late period. */
    public static final int PERIOD_DAYS = 30;

    /** The charge on a figure (null: none) for a claim; zero unless it is OPEN or PENDING and overdue. */
    public static BigDecimal of(BigDecimal figure, String status, String dueByDate, LocalDate today,
            Function<LocalDate, BigDecimal> pctOn, RoundingMode rounding) {
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        if (figure == null || !ClaimStatus.open(status) || dueByDate == null) {
            return total;
        }
        LocalDate dueBy = LocalDate.parse(dueByDate);
        long days = ChronoUnit.DAYS.between(dueBy, today);
        long periods = days > 0 ? days / PERIOD_DAYS : 0;
        for (long i = 1; i <= periods; i++) {
            BigDecimal pct = pctOn.apply(dueBy.plusDays(i * PERIOD_DAYS));
            if (pct == null || pct.signum() == 0) {
                continue;
            }
            // compounds: the percent is of the figure plus the charges of the boundaries before it
            total = total.add(figure.add(total).multiply(pct).divide(BigDecimal.valueOf(100)).setScale(2, rounding));
        }
        return total;
    }

    /** A figure with the charge added on top; null stays null. */
    public static BigDecimal withCharge(BigDecimal figure, String status, String dueBy,
            LocalDate today, Function<LocalDate, BigDecimal> pctOn, RoundingMode rounding) {
        return figure == null ? null : figure.add(of(figure, status, dueBy, today, pctOn, rounding));
    }
}
