package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.rate.Rate;

/** A claim as the screen shows it: the amount with two decimals, the date as yyyy-MM-dd, and due:
 *  the amount times its person's grade's rate in force on the claim's date, divided by 100 (two
 *  decimals), or "n/a" when no rate of that grade is in force then (a claim settled with a rate shows the due fixed when it was settled); status is DRAFT, OPEN, SETTLED or VOID; number is the claim's number on the
 *  sheet, or "" when it has none; openedBy is the user who opened it, or "" when none. */
public record ClaimResponse(long id, String amount, String date, String note, String due,
        String status, String number, String openedBy) {

    /** {@code pct} is the rate for the claim's person's grade on the claim's date, or null when none. */
    public static ClaimResponse from(Claim claim, BigDecimal pct) {
        return new ClaimResponse(claim.getId(), claim.getAmount().setScale(2).toPlainString(),
                claim.getDate().toString(), claim.getNote(),
                due(claim, pct),
                claim.getStatus().name(), claim.getNumber() == null ? "" : claim.getNumber().toString(),
                claim.getOpenedBy() == null ? "" : claim.getOpenedBy());
    }

    private static String due(Claim claim, BigDecimal pct) {
        BigDecimal figure = figure(claim, pct);
        return figure == null ? "n/a" : figure.toPlainString();
    }

    /** The claim's due figure: the due fixed when it was settled, else its amount at {@code pct}
     *  rounded half to even, or null when it has neither. */
    public static BigDecimal figure(Claim claim, BigDecimal pct) {
        if (claim.getSettledDue() != null) {
            return claim.getSettledDue().setScale(2);
        }
        return pct == null ? null : Rate.due(claim.getAmount(), pct);
    }
}
