package net.officefloor.hq.app.claim;

/** A claim as the screen shows it: amount with two decimals, date as yyyy-mm-dd, status DRAFT, OPEN, SETTLED or VOID,
 * number given when opened (null for a draft or a voided claim), settledDue the due fixed when it was settled
 * (null when it is not settled, or was settled while its grade had no rate), openedBy the user who opened it
 * (null for a claim never opened). */
public record ClaimResponse(long id, long personId, String amount, String date, String note, String status,
        Integer number, String settledDue, String openedBy) {
}
