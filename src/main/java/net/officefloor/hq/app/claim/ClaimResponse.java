package net.officefloor.hq.app.claim;

/** A claim as the screen sees it: the amount with two decimals, the date as yyyy-mm-dd, the number
 * (null when it has none). */
public record ClaimResponse(long id, long personId, String amount, String date, String note,
        String status, Integer number) {

    static ClaimResponse from(Claim claim) {
        return new ClaimResponse(claim.id(), claim.personId(), claim.amount().setScale(2).toPlainString(),
                claim.date().toString(), claim.note(), claim.status().name(), claim.number());
    }
}
