package net.officefloor.hq.app.claim;

/**
 * A claim as the screen shows it: its id, its person, amount (two decimals), date (ISO), note and
 * status (DRAFT, OPEN, SETTLED or VOID).
 */
public record Claim(long id, long personId, String amount, String date, String note, String status) {

    static String money(long cents) {
        return String.format("%d.%02d", cents / 100, cents % 100);
    }
}
