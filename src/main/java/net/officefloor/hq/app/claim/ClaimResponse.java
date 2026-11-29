package net.officefloor.hq.app.claim;

/** A claim as the screen sees it: the amount with two decimals, the date as yyyy-mm-dd, the number
 * (null when it has none), and the due fixed when it was settled (null while its due is live), and who opened it (null until opened). */
public record ClaimResponse(long id, long personId, String amount, String date, String note,
        String status, Integer number, String settledDue, String openedBy) {

    static ClaimResponse from(Claim claim) {
        return new ClaimResponse(claim.id(), claim.personId(), claim.amount().setScale(2).toPlainString(),
                claim.date().toString(), claim.note(), claim.status().name(), claim.number(),
                claim.settledDue() == null ? null : claim.settledDue().setScale(2).toPlainString(), claim.openedBy());
    }
}
