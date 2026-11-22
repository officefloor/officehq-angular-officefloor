package net.officefloor.hq.app.claim;

/** A claim as the screen receives it: the amount with two decimals, the date as yyyy-mm-dd. */
public record ClaimResponse(String id, String personId, String amount, String date, String note, String status,
        String number) {
    public static ClaimResponse from(Claim c) {
        return new ClaimResponse(Long.toString(c.id()), Long.toString(c.personId()),
                c.amount().toPlainString(), c.date().toString(), c.note(), c.status().name(),
                c.number() == null ? "" : Long.toString(c.number()));
    }
}
