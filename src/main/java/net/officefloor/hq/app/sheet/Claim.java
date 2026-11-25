package net.officefloor.hq.app.sheet;

/** A claim of a person, as sent to the screen: amount with two decimals, date as yyyy-MM-dd, note (may be empty). */
public record Claim(long id, String amount, String date, String note) {
}
