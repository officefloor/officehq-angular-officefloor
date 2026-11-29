package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A claim as the screen sees it: the amount with two decimals, the date as yyyy-mm-dd, the number
 * (null when it has none), and the due fixed when it was settled (null while its due is live), and who opened it (null until opened);
 * whether a statement binds it and the figure it binds it to (null when not stated, or bound with no figure);
 * the number of the settled claim a correction corrects (null for any other claim); and its due-by, yyyy-mm-dd, fixed when it was created. */
public record ClaimResponse(long id, long personId, String amount, String date, String note,
        String status, String number, String settledDue, String openedBy, boolean stated, String statedDue, String corrects,
        String dueBy) {

    public static ClaimResponse from(Claim claim) {
        return new ClaimResponse(claim.id(), claim.personId(), claim.amount().setScale(2).toPlainString(),
                claim.date().toString(), claim.note(), claim.status().name(), claim.number(),
                money(claim.settledDue()), claim.openedBy(), claim.stated(), money(claim.statedDue()), claim.corrects(),
                claim.dueBy().toString());
    }

    private static String money(BigDecimal value) {
        return value == null ? null : value.setScale(2).toPlainString();
    }
}
