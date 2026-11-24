package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.sheet.Sheet;

/** A claim as the screen shows it: the amount with two decimals, the date as yyyy-MM-dd, and due:
 *  the amount times its person's grade's rate in force on the claim's date, divided by 100 (two
 *  decimals), raised to the sheet's floor in force on the claim's date, plus its late charge worked out on that floored figure, or "n/a" when no rate of that grade is in force then (a claim settled with a rate shows the due fixed when it was settled); status is DRAFT, OPEN, PENDING, SETTLED or VOID; number is the claim's number on the
 *  sheet, or "" when it has none; openedBy is the user who opened it, or "" when none; stated is
 *  "yes" while the person's last statement binds the claim to the figure it showed then (shown and
 *  totalled instead of the live figure), else "no"; period is the name of the sheet's period whose
 *  dates contain the claim's due-by, or "" when none does; dueBy is the due-by fixed when the claim
 *  was created: the terms-th business day after its date (skipping Saturdays, Sundays and holidays), with the first of the person's own terms, their grade's terms and the
 *  sheet's terms, in force on that date (yyyy-MM-dd); overdue is "yes" when the claim is OPEN or PENDING and its due-by (plus the grace days of its
 *  person's grade in force on its date, when set) is before the sheet's
 *  today, else "no"; corrects is, for a correction, the number of the claim it corrects, else "";
 *  log is the claim's status log, oldest first; deferred is "yes" while the claim is deferred (see
 *  {@link Claim#isDeferredOn}), or a claim voided while deferred is still before its deferral date, else "no"; deferredUntil is the date the claim was last deferred
 *  until (still shown once that date has passed or the claim has left OPEN), else ""; proofs is the claim's proofs count;
 *  proofReceipts and proofPhotos are its counts of proofs of each kind;
 *  splitFrom is, for a claim split off another, the number of that claim, else "";
 *  lockedBy is the user whose open editor locks the claim, else "";
 *  reminded is the last sheet-today a reminder was written for the claim, else "";
 *  ref is the claim's external reference, else ""; tags are its tags sorted, comma and space separated ("" when none);
 *  comments are its comments, oldest first, each "<user> on <date>: <text>";
 *  lines are its lines, oldest first, each "<label> <qty> x <unit>";
 *  waived is "yes" once a steward waived the claim's late charge (it bears none from then on), else "no";
 *  held is "yes" while the claim is held (see {@link ApplyHoldClaim}), else "no";
 *  batch is the number of the bulk-settle batch that settled it, else "";
 *  shares are the people it is shared with, "<name> <share>" in the order added, comma and space separated ("" when none);
 *  reviewAssigned is the user a steward assigned the claim's review to, else "";
 *  pendingLate is "yes" when the claim is pending-late (see {@link #isPendingLate}), else "no";
 *  policy is the number of the policy version in force on the claim's date (see {@link Sheet#policyVersionOn}).
 *  A correction (a negative amount) has its amount times the rate, with no floor and no late charge. */
public record ClaimResponse(long id, String amount, String date, String note, String due,
        String status, String number, String openedBy, String stated, String period, String dueBy,
        String overdue, String corrects, java.util.List<String> log, String deferred, String deferredUntil,
        int proofs, String splitFrom, String lockedBy, String lateEntry, String reminded, String ref, String tags,
        java.util.List<String> comments, String batch, java.util.List<String> lines, String reviewLate,
        String waived, int proofReceipts, int proofPhotos, String held, String shares, String reviewAssigned, String pendingLate, int policy) {

    /** The claim showing its holders. */
    public ClaimResponse withShares(String shown) {
        return new ClaimResponse(id, amount, date, note, due, status, number, openedBy, stated, period, dueBy, overdue,
                corrects, log, deferred, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags,
                comments, batch, lines, reviewLate, waived, proofReceipts, proofPhotos, held, shown, reviewAssigned, pendingLate, policy);
    }

    /** {@code pct} is the rate for the claim's person's grade on the claim's date, or null when none;
     *  {@code period} is the name of the period containing the claim's due-by ("" when none). The
     *  floor, late percent and terms are those of the {@code sheet} in force on the claim's date; it
     *  is overdue against the sheet's today, and rounds under the sheet's policy date in force. */
    public static ClaimResponse from(Claim claim, BigDecimal pct, Sheet sheet, String period, String grade) {
        BigDecimal due = shownDue(claim, pct, sheet, grade);
        return new ClaimResponse(claim.getId(), claim.getAmount().setScale(2).toPlainString(),
                claim.getDate().toString(), claim.getNote(),
                due == null ? "n/a" : due.toPlainString(),
                claim.getStatus().name(), claim.getNumber() == null ? "" : claim.getNumber().toString(),
                claim.getOpenedBy() == null ? "" : claim.getOpenedBy(),
                claim.isStated() ? "yes" : "no", period, dueBy(claim, sheet).toString(),
                isOverdue(claim, sheet, grade) ? "yes" : "no",
                claim.getCorrects() == null ? "" : claim.getCorrects().toString(), claim.getStatusLog(),
                shownDeferred(claim, sheet.getToday()) ? "yes" : "no",
                claim.getDeferredUntil() != null ? claim.getDeferredUntil().toString() : "",
                claim.getProofs(), claim.getSplitFrom() == null ? "" : claim.getSplitFrom(),
                claim.getLockedBy() == null ? "" : claim.getLockedBy(), claim.isLateEntry() ? "yes" : "no",
                claim.getRemindedOn() == null ? "" : claim.getRemindedOn().toString(),
                claim.getRef() == null ? "" : claim.getRef(), ClaimTags.shown(claim.getTags()),
                claim.getComments(), claim.getBatch() == null ? "" : claim.getBatch().toString(),
                claim.getLines().stream().map(ClaimLine::shown).toList(),
                isReviewLate(claim, sheet) ? "yes" : "no", claim.isWaived() ? "yes" : "no",
                claim.getProofReceipts(), claim.getProofPhotos(), claim.isHeld() ? "yes" : "no", "",
                claim.getReviewAssigned() == null ? "" : claim.getReviewAssigned(),
                isPendingLate(claim, sheet) ? "yes" : "no", sheet.policyVersionOn(claim.getDate()));
    }

    /** Whether the claim is pending-late: PENDING, and its pending day plus the sheet's pending SLA is
     *  before the sheet's today (never when the sheet has no SLA). */
    public static boolean isPendingLate(Claim claim, Sheet sheet) {
        Integer sla = sheet.getPendingSla();
        return sla != null && claim.getStatus() == ClaimStatus.PENDING && claim.getPendingDay() != null
                && claim.getPendingDay().plusDays(sla).isBefore(sheet.getToday());
    }

    /** Whether the claim is review-late: REVIEW, and its review day plus the sheet's review SLA is
     *  before the sheet's today (never when the sheet has no SLA). */
    public static boolean isReviewLate(Claim claim, Sheet sheet) {
        Integer sla = sheet.getReviewSla();
        return sla != null && claim.getStatus() == ClaimStatus.REVIEW && claim.getReviewDay() != null
                && claim.getReviewDay().plusDays(sla).isBefore(sheet.getToday());
    }

    /** The claim's due-by: the one fixed when it was created (or, for a claim without one, the business day that
     *  many of the sheet's terms in force on its date after it). */
    public static LocalDate dueBy(Claim claim, Sheet sheet) {
        return claim.getDueBy() != null ? claim.getDueBy() : sheet.businessDaysAfter(claim.getDate(), sheet.termsOn(claim.createdOn()));
    }

    /** The date the claim's overdue is counted from: its due-by plus the grace days in force on the
     *  claim's date for {@code grade} (its person's grade in force on that date; none: the due-by). */
    public static LocalDate graceDueBy(Claim claim, Sheet sheet, String grade) {
        LocalDate dueBy = dueBy(claim, sheet);
        Integer grace = sheet.graceFor(grade, claim.getDate());
        return grace == null ? dueBy : dueBy.plusDays(grace);
    }

    /** Whether the claim is OPEN or PENDING, not deferred, and its due-by plus its grade's grace is
     *  before the sheet's today. */
    public static boolean isOverdue(Claim claim, Sheet sheet, String grade) {
        LocalDate today = sheet.getToday();
        return today != null && claim.getStatus().isOpen() && !claim.isDeferredOn(today)
                && graceDueBy(claim, sheet, grade).isBefore(today);
    }

    /** The due the claim shows: a settled claim's fixed due; a claim a statement bound to its due as
     *  shown, that bound due; otherwise its {@link #figure} raised to the floor in force on its date
     *  (none for a correction) plus, while it is overdue, its late charge worked out on that floored
     *  figure; null when it has no figure. */
    public static BigDecimal shownDue(Claim claim, BigDecimal pct, Sheet sheet, String grade) {
        if (claim.getSettledDue() == null && claim.isStatedShown()) {
            // bound by a statement to its due as shown then, late charge included
            return claim.getStatedDue() == null ? null : claim.getStatedDue().setScale(2);
        }
        BigDecimal figure = figure(claim, pct, sheet);
        if (figure == null || claim.getSettledDue() != null) {
            return figure;
        }
        // the floor first, then the late charge worked out on the floored figure
        BigDecimal base = floored(figure, claim.isCorrection() ? null : sheet.floorOn(claim.getDate()));
        return base.add(lateCharge(claim, base, sheet, grade));
    }

    /** {@code due} raised to {@code floor} when below it (unchanged when there is no floor). */
    public static BigDecimal floored(BigDecimal due, BigDecimal floor) {
        if (due == null) {
            return null;
        }
        return floor != null && due.compareTo(floor) < 0 ? floor.setScale(2) : due;
    }

    /** The late charge of an overdue claim whose figure is {@code figure}: for each full 30 days it is
     *  overdue (each boundary date: its due-by plus its grade's grace, plus 30, 60, 90 ... days, up to the sheet's today), the
     *  late percent in force on that boundary date, of the figure plus the charges of the boundaries
     *  before it (compounding), rounded like due (by the claim's
     *  rounding mode under the policy date in force, two decimals), added up; a boundary whose percent
     *  is 0.00 adds nothing. 0.00 when it is not overdue or its late charge was waived. It follows the
     *  sheet's today until the claim is settled, or while a statement binds the claim's due as shown. */
    public static BigDecimal lateCharge(Claim claim, BigDecimal figure, Sheet sheet, String grade) {
        if (figure == null || claim.isCorrection() || claim.isWaived() || !isOverdue(claim, sheet, grade)) {
            return BigDecimal.ZERO.setScale(2);
        }
        return chargeByBoundary(figure, graceDueBy(claim, sheet, grade), sheet, claim.roundingMode(sheet));
    }

    /** The late charges at each full-30-day boundary after {@code dueBy} up to the sheet's today, each
     *  at the late percent in force on its boundary date of {@code figure} plus the charges of the
     *  boundaries before it (compounding), each rounded, added up. */
    static BigDecimal chargeByBoundary(BigDecimal figure, LocalDate dueBy, Sheet sheet, java.math.RoundingMode mode) {
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        LocalDate today = sheet.getToday();
        if (today == null) {
            return total;
        }
        long periods = java.time.temporal.ChronoUnit.DAYS.between(dueBy, today) / 30;
        for (long i = 1; i <= periods; i++) {
            BigDecimal latePct = sheet.latePctOn(dueBy.plusDays(30 * i));
            if (latePct == null || latePct.signum() == 0) {
                continue;
            }
            total = total.add(Rate.due(figure.add(total), latePct, mode));
        }
        return total;
    }

    /** The claim's due figure: the due fixed when it was settled, else the rate figure a statement
     *  bound it to, else its rate figure (its amount at the rate, rounded by the claim's rounding
     *  mode under the policy date in force; no floor, which is applied before the late charge); null when it has none. */
    public static BigDecimal figure(Claim claim, BigDecimal pct, Sheet sheet) {
        if (claim.getSettledDue() != null) {
            return claim.getSettledDue().setScale(2);
        }
        if (claim.isBound()) {
            return claim.getStatedDue() == null ? null : claim.getStatedDue().setScale(2);
        }
        return liveDue(claim.getAmount(), pct, null, claim.roundingMode(sheet));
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

    /** Whether the claim shows as deferred on {@code today}: deferred (see {@link Claim#isDeferredOn}),
     *  or VOID with its deferral date still after {@code today} (a VOID claim counts in no total). */
    static boolean shownDeferred(Claim claim, java.time.LocalDate today) {
        return claim.isDeferredOn(today) || (claim.getStatus() == ClaimStatus.VOID && claim.getDeferredUntil() != null
                && today != null && today.isBefore(claim.getDeferredUntil()));
    }
}
