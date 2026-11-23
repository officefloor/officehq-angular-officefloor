package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.sheet.Sheet;

/** A claim as the screen shows it: the amount with two decimals, the date as yyyy-MM-dd, and due:
 *  the amount times its person's grade's rate in force on the claim's date, divided by 100 (two
 *  decimals), at least the sheet's floor, or "n/a" when no rate of that grade is in force then (a claim settled with a rate shows the due fixed when it was settled); status is DRAFT, OPEN, PENDING, SETTLED or VOID; number is the claim's number on the
 *  sheet, or "" when it has none; openedBy is the user who opened it, or "" when none; stated is
 *  "yes" while the person's last statement binds the claim to the figure it showed then (shown and
 *  totalled instead of the live figure), else "no"; period is the name of the sheet's period whose
 *  dates contain the claim's date, or "" when none does; dueBy is the due-by fixed when the claim
 *  was created: its date plus the terms of its person's grade in force on that date (yyyy-MM-dd); overdue is "yes" when the claim is OPEN or PENDING and its due-by is before the sheet's
 *  today, else "no"; corrects is, for a correction, the number of the claim it corrects, else "";
 *  log is the claim's status log, oldest first.
 *  A correction (a negative amount) has its amount times the rate, with no floor and no late charge. */
public record ClaimResponse(long id, String amount, String date, String note, String due,
        String status, String number, String openedBy, String stated, String period, String dueBy,
        String overdue, String corrects, java.util.List<String> log) {

    /** {@code pct} is the rate for the claim's person's grade on the claim's date, or null when none. */
    public static ClaimResponse from(Claim claim, BigDecimal pct, BigDecimal floor) {
        return from(claim, pct, floor, "");
    }

    /** {@code period} is the name of the period containing the claim's date ("" when none);
     *  {@code floor} is the sheet's floor, the least a live due may be. */
    public static ClaimResponse from(Claim claim, BigDecimal pct, BigDecimal floor, String period) {
        return from(claim, pct, floor, period, Sheet.DEFAULT_TERMS, null);
    }

    /** As above, with the sheet's {@code terms} (days) and {@code today} (null: never overdue). */
    public static ClaimResponse from(Claim claim, BigDecimal pct, BigDecimal floor, String period, int terms,
            LocalDate today) {
        return from(claim, pct, floor, period, terms, today, Sheet.DEFAULT_LATE_PCT);
    }

    /** As above, with the sheet's {@code latePct}: an overdue claim's due carries its late charge. */
    public static ClaimResponse from(Claim claim, BigDecimal pct, BigDecimal floor, String period, int terms,
            LocalDate today, BigDecimal latePct) {
        return from(claim, pct, floor, period, terms, today, latePct, today);
    }

    /** As above, with the sheet's policy date in force ({@code policyDate}): it decides how the
     *  claim's live figures round (see {@link Claim#roundingMode}). */
    public static ClaimResponse from(Claim claim, BigDecimal pct, BigDecimal floor, String period, int terms,
            LocalDate today, BigDecimal latePct, LocalDate policyDate) {
        BigDecimal due = shownDue(claim, pct, floor, terms, today, latePct, policyDate);
        return new ClaimResponse(claim.getId(), claim.getAmount().setScale(2).toPlainString(),
                claim.getDate().toString(), claim.getNote(),
                due == null ? "n/a" : due.toPlainString(),
                claim.getStatus().name(), claim.getNumber() == null ? "" : claim.getNumber().toString(),
                claim.getOpenedBy() == null ? "" : claim.getOpenedBy(),
                claim.isStated() ? "yes" : "no", period, dueBy(claim, terms).toString(),
                isOverdue(claim, terms, today) ? "yes" : "no",
                claim.getCorrects() == null ? "" : claim.getCorrects().toString(), claim.getStatusLog());
    }

    /** The claim's due-by: the one fixed when it was created (or, for a claim without one, its date
     *  plus {@code terms} days). */
    public static LocalDate dueBy(Claim claim, int terms) {
        return claim.getDueBy() != null ? claim.getDueBy() : claim.getDate().plusDays(terms);
    }

    /** Whether the claim is OPEN or PENDING and its due-by is before {@code today}. */
    public static boolean isOverdue(Claim claim, int terms, LocalDate today) {
        return today != null && claim.getStatus().isOpen() && dueBy(claim, terms).isBefore(today);
    }

    /** The due the claim shows: its {@link #figure} plus, while it is overdue, its late charge; null
     *  when it has no figure. */
    public static BigDecimal shownDue(Claim claim, BigDecimal pct, BigDecimal floor, int terms, LocalDate today,
            BigDecimal latePct, LocalDate policyDate) {
        BigDecimal figure = figure(claim, pct, floor, policyDate);
        return figure == null ? null : figure.add(lateCharge(claim, figure, terms, today, latePct, policyDate));
    }

    /** The late charge of an overdue claim whose figure is {@code figure}: {@code latePct} of it for
     *  every full 30 days it is overdue (past its due-by, up to {@code today}), rounded like due
     *  (by the claim's rounding mode under {@code policyDate}, two decimals); 0.00 when it is not overdue. Never bound by a statement: it
     *  follows the sheet's today until the claim is settled. */
    public static BigDecimal lateCharge(Claim claim, BigDecimal figure, int terms, LocalDate today,
            BigDecimal latePct, LocalDate policyDate) {
        BigDecimal zero = BigDecimal.ZERO.setScale(2);
        if (figure == null || claim.isCorrection() || latePct == null || latePct.signum() == 0 || !isOverdue(claim, terms, today)) {
            return zero;
        }
        long periods = java.time.temporal.ChronoUnit.DAYS.between(dueBy(claim, terms), today) / 30;
        if (periods <= 0) {
            return zero;
        }
        return Rate.due(figure, latePct.multiply(BigDecimal.valueOf(periods)), claim.roundingMode(policyDate));
    }

    /** The claim's due figure: the due fixed when it was settled, else the figure a statement bound
     *  it to, else its live due (rounded by the claim's rounding mode under {@code policyDate});
     *  null when it has none. */
    public static BigDecimal figure(Claim claim, BigDecimal pct, BigDecimal floor, LocalDate policyDate) {
        if (claim.getSettledDue() != null) {
            return claim.getSettledDue().setScale(2);
        }
        if (claim.isBound()) {
            return claim.getStatedDue() == null ? null : claim.getStatedDue().setScale(2);
        }
        return liveDue(claim.getAmount(), pct, claim.isCorrection() ? null : floor, claim.roundingMode(policyDate));
    }

    /** The live due of {@code amount}: its amount at {@code pct} rounded by {@code mode}, raised to
     *  the {@code floor} when below it; null when there is no rate. */
    public static BigDecimal liveDue(BigDecimal amount, BigDecimal pct, BigDecimal floor, java.math.RoundingMode mode) {
        if (pct == null) {
            return null;
        }
        BigDecimal due = Rate.due(amount, pct, mode);
        return floor != null && due.compareTo(floor) < 0 ? floor.setScale(2) : due;
    }
}
