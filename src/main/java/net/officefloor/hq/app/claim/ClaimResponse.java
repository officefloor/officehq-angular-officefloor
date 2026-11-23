package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.sheet.Sheet;

/** A claim as the screen shows it: the amount with two decimals, the date as yyyy-MM-dd, and due:
 *  the amount times its person's grade's rate in force on the claim's date, divided by 100 (two
 *  decimals), at least the sheet's floor, or "n/a" when no rate of that grade is in force then (a claim settled with a rate shows the due fixed when it was settled); status is DRAFT, OPEN, SETTLED or VOID; number is the claim's number on the
 *  sheet, or "" when it has none; openedBy is the user who opened it, or "" when none; stated is
 *  "yes" while the person's last statement binds the claim to the figure it showed then (shown and
 *  totalled instead of the live figure), else "no"; period is the name of the sheet's period whose
 *  dates contain the claim's date, or "" when none does; dueBy is the claim's date plus the sheet's
 *  terms (yyyy-MM-dd); overdue is "yes" when the claim is OPEN and its due-by is before the sheet's
 *  today, else "no". */
public record ClaimResponse(long id, String amount, String date, String note, String due,
        String status, String number, String openedBy, String stated, String period, String dueBy,
        String overdue) {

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
        return new ClaimResponse(claim.getId(), claim.getAmount().setScale(2).toPlainString(),
                claim.getDate().toString(), claim.getNote(),
                due(claim, pct, floor),
                claim.getStatus().name(), claim.getNumber() == null ? "" : claim.getNumber().toString(),
                claim.getOpenedBy() == null ? "" : claim.getOpenedBy(),
                claim.isStated() ? "yes" : "no", period, dueBy(claim, terms).toString(),
                isOverdue(claim, terms, today) ? "yes" : "no");
    }

    /** The claim's due-by: its date plus {@code terms} days. */
    public static LocalDate dueBy(Claim claim, int terms) {
        return claim.getDate().plusDays(terms);
    }

    /** Whether the claim is OPEN and its due-by is before {@code today}. */
    public static boolean isOverdue(Claim claim, int terms, LocalDate today) {
        return today != null && claim.getStatus() == ClaimStatus.OPEN && dueBy(claim, terms).isBefore(today);
    }

    private static String due(Claim claim, BigDecimal pct, BigDecimal floor) {
        BigDecimal figure = figure(claim, pct, floor);
        return figure == null ? "n/a" : figure.toPlainString();
    }

    /** The claim's due figure: the due fixed when it was settled, else the figure a statement bound
     *  it to, else its live due; null when it has none. */
    public static BigDecimal figure(Claim claim, BigDecimal pct, BigDecimal floor) {
        if (claim.getSettledDue() != null) {
            return claim.getSettledDue().setScale(2);
        }
        if (claim.isStated()) {
            return claim.getStatedDue() == null ? null : claim.getStatedDue().setScale(2);
        }
        return liveDue(claim.getAmount(), pct, floor);
    }

    /** The live due of {@code amount}: its amount at {@code pct} rounded half to even, raised to
     *  the {@code floor} when below it; null when there is no rate. */
    public static BigDecimal liveDue(BigDecimal amount, BigDecimal pct, BigDecimal floor) {
        if (pct == null) {
            return null;
        }
        BigDecimal due = Rate.due(amount, pct);
        return floor != null && due.compareTo(floor) < 0 ? floor.setScale(2) : due;
    }
}
