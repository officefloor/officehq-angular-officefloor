package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.rate.Rate;

/** A claim as the screen shows it: the amount with two decimals, the date as yyyy-MM-dd, and due:
 *  the amount times its person's grade's rate, divided by 100 (two decimals), or "n/a" when that
 *  grade has no rate (a claim settled with a rate shows the due fixed when it was settled); status is DRAFT, OPEN, SETTLED or VOID; number is the claim's number on the
 *  sheet, or "" when it has none. */
public record ClaimResponse(long id, String amount, String date, String note, String due,
        String status, String number) {

    /** {@code pct} is the rate for the claim's person's grade, or null when it has none. */
    public static ClaimResponse from(Claim claim, BigDecimal pct) {
        return new ClaimResponse(claim.getId(), claim.getAmount().setScale(2).toPlainString(),
                claim.getDate().toString(), claim.getNote(),
                due(claim, pct),
                claim.getStatus().name(), claim.getNumber() == null ? "" : claim.getNumber().toString());
    }

    private static String due(Claim claim, BigDecimal pct) {
        if (claim.getSettledDue() != null) {
            return claim.getSettledDue().setScale(2).toPlainString();
        }
        return pct == null ? "n/a" : Rate.due(claim.getAmount(), pct).toPlainString();
    }
}
