package net.officefloor.hq.app.claim;

/** A claim as the screen shows it: the amount with two decimals, the date as yyyy-MM-dd, the status, the number ("" when none). */
public record ClaimResponse(String id, String personId, String amount, String date, String note,
        String status, String number) {
    public static ClaimResponse from(Claim c) {
        return new ClaimResponse(String.valueOf(c.id()), String.valueOf(c.personId()),
                String.format("%d.%02d", c.amountCents() / 100, c.amountCents() % 100),
                c.date().toString(), c.note(), c.status().name(),
                c.number() == null ? "" : String.valueOf(c.number()));
    }
}
