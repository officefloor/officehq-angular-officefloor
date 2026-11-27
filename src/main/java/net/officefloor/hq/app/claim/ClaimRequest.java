package net.officefloor.hq.app.claim;

/**
 * Who adds or edits a claim, and its fields: the person it belongs to (on add), the amount (0.00 or
 * more, up to two decimals), the date (yyyy-mm-dd; blank takes the sheet's today) and the note.
 */
public record ClaimRequest(String by, Long personId, String amount, String date, String note) {
}
