package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * The late charge on an overdue claim: the sheet's late percent of the claim's figure for every full
 * 30 days it is overdue, rounded to cents like the claim's due (see {@link Rounding}). Never bound by a statement — it
 * follows the sheet's today until settling freezes it into the claim's due.
 */
public final class LateCharge {
    private LateCharge() {
    }

    /** Days in one late period. */
    public static final int PERIOD_DAYS = 30;

    /** The charge on a figure (null: none) for a claim; zero unless it is OPEN or PENDING and overdue. */
    public static BigDecimal of(BigDecimal figure, String status, String claimDate, int terms, LocalDate today,
            BigDecimal latePct, RoundingMode rounding) {
        if (figure == null || !ClaimStatus.open(status) || latePct.signum() == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        LocalDate dueBy = LocalDate.parse(claimDate).plusDays(terms);
        long days = ChronoUnit.DAYS.between(dueBy, today);
        long periods = days > 0 ? days / PERIOD_DAYS : 0;
        if (periods == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return figure.multiply(latePct).multiply(BigDecimal.valueOf(periods)).divide(BigDecimal.valueOf(100))
                .setScale(2, rounding);
    }

    /** A figure with the charge added on top; null stays null. */
    public static BigDecimal withCharge(BigDecimal figure, String status, String claimDate, int terms,
            LocalDate today, BigDecimal latePct, RoundingMode rounding) {
        return figure == null ? null : figure.add(of(figure, status, claimDate, terms, today, latePct, rounding));
    }
}
