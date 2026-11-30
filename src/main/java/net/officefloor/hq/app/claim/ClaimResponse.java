package net.officefloor.hq.app.claim;

/** A claim as the screen shows it: amount with two decimals, date as yyyy-mm-dd, status DRAFT, OPEN, SETTLED or VOID,
 * number given when opened: the sheet's next number, or with period numbering on "<period>-<n>" / "X-<n>" (null for a draft; a voided claim keeps its number), settledDue the due fixed when it was settled
 * (null when it is not settled, or was settled while its grade had no rate), openedBy the user who opened it
 * (null for a claim never opened), stated whether the claim is bound to a figure by its person's last statement,
 * statedDue that bound figure (null when unbound, or when the figure was n/a), and corrects the number of the
 * settled claim a correction (a negative amount) corrects (null for any other claim), and listed the key its person's
 * claims are listed by, newest (highest) first, and dueBy the due-by fixed when it was created (yyyy-mm-dd). */
public record ClaimResponse(long id, long personId, String amount, String date, String note, String status,
        String number, String settledDue, String openedBy, boolean stated, String statedDue,
        String corrects, long listed, String dueBy) {
}
