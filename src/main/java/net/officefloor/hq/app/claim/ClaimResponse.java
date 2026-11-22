package net.officefloor.hq.app.claim;

/** A claim as the screen receives it: the amount with two decimals, the date as yyyy-mm-dd, the due fixed at settling ("" when none), who opened it ("" when never opened),
 *  whether a statement binds it and the bound figure ("" when not bound or bound at n/a), and the number a correction corrects ("" when not a correction). */
public record ClaimResponse(String id, String personId, String amount, String date, String note, String status,
        String number, String settledDue, String openedBy, boolean stated, String statedDue, String corrects) {
    public static ClaimResponse from(Claim c) {
        return new ClaimResponse(Long.toString(c.id()), Long.toString(c.personId()),
                c.amount().toPlainString(), c.date().toString(), c.note(), c.status().name(),
                c.number() == null ? "" : Long.toString(c.number()),
                c.settledDue() == null ? "" : c.settledDue().setScale(2).toPlainString(),
                c.openedBy() == null ? "" : c.openedBy(), c.stated(),
                c.statedDue() == null ? "" : c.statedDue().setScale(2).toPlainString(),
                c.corrects() == null ? "" : Long.toString(c.corrects()));
    }
}
