package net.officefloor.hq.app.claim;

/** A claim as the screen shows it: the amount with two decimals, the date as yyyy-MM-dd. */
public record ClaimResponse(long id, String amount, String date, String note) {

    public static ClaimResponse from(Claim claim) {
        return new ClaimResponse(claim.getId(), claim.getAmount().setScale(2).toPlainString(),
                claim.getDate().toString(), claim.getNote());
    }
}
