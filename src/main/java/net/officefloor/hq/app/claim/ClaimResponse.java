package net.officefloor.hq.app.claim;

/** A claim as the screen shows it: amount with two decimals, date as yyyy-mm-dd, status DRAFT, OPEN, SETTLED or VOID,
 * number given when opened (null for a draft or a voided claim). */
public record ClaimResponse(long id, long personId, String amount, String date, String note, String status,
        Integer number) {
}
