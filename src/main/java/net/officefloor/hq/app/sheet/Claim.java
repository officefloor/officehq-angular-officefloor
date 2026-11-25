package net.officefloor.hq.app.sheet;

/**
 * A claim of a person, as sent to the screen: amount with two decimals, date as yyyy-MM-dd, note (may be
 * empty), and due: amount times the rate of the person's grade divided by 100, rounded half to even to two
 * decimals, or "n/a" when the grade has no rate (shown whatever the status) — for a SETTLED claim, the due
 * fixed when it was settled (live if no rate applied then); the rate is the one in force on the claim's date, and status (DRAFT, OPEN,
 * SETTLED or VOID), and number: given when opened, null for a draft or a voided claim.
 */
public record Claim(long id, String amount, String date, String note, String due, String status, Integer number) {
}
