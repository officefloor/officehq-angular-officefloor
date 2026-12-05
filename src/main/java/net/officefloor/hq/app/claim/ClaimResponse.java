package net.officefloor.hq.app.claim;

/**
 * A claim as the screen shows it: the amount with two decimals, the date as yyyy-MM-dd, the status, the number
 * ("" when none) and the due fixed when it was settled ("" when none, so the screen works it out live)
 * and who opened it ("" when never opened), whether it is bound at its person's last statement and the
 * figure bound then ("" when none, "n/a" when it had none), and the number a correction corrects ("" for
 * any other claim), and its due-by (yyyy-MM-dd), fixed when it was created.
 */
public record ClaimResponse(String id, String personId, String amount, String date, String note,
        String status, String number, String settledDue, String openedBy, boolean stated, String statedDue,
        String corrects, String dueBy) {
    public static ClaimResponse from(Claim c) {
        return new ClaimResponse(String.valueOf(c.id()), String.valueOf(c.personId()),
                Claim.money(c.amountCents()),
                c.date().toString(), c.note(), c.status().name(),
                c.number() == null ? "" : c.number(),
                c.settledDueCents() == null ? "" : Claim.money(c.settledDueCents()),
                c.openedBy() == null ? "" : c.openedBy(), c.stated(),
                !c.stated() ? "" : c.statedDueCents() == null ? "n/a" : Claim.money(c.statedDueCents()),
                c.corrects() == null ? "" : c.corrects(), c.dueBy().toString());
    }
}
