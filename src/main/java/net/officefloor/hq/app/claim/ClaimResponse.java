package net.officefloor.hq.app.claim;

/**
 * A claim as the screen shows it: the amount with two decimals, the date as yyyy-MM-dd, the status, the number
 * ("" when none) and the due fixed when it was settled ("" when none, so the screen works it out live).
 */
public record ClaimResponse(String id, String personId, String amount, String date, String note,
        String status, String number, String settledDue) {
    public static ClaimResponse from(Claim c) {
        return new ClaimResponse(String.valueOf(c.id()), String.valueOf(c.personId()),
                Claim.money(c.amountCents()),
                c.date().toString(), c.note(), c.status().name(),
                c.number() == null ? "" : String.valueOf(c.number()),
                c.settledDueCents() == null ? "" : Claim.money(c.settledDueCents()));
    }
}
