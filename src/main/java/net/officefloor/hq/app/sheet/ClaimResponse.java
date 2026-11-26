package net.officefloor.hq.app.sheet;

/** A claim on a person: its amount with two decimals, its date (yyyy-mm-dd) and its note. */
public record ClaimResponse(long id, String amount, String date, String note) {
}
