package net.officefloor.hq.app.claim;

/**
 * A claim as the screen shows it: its id, its person, amount (two decimals), date (ISO), note and
 * status (DRAFT, OPEN, SETTLED or VOID), its number on the sheet (null while a draft or once voided),
 * the due fixed when it was settled (two decimals; null when not settled or settled with no rate),
 * and who opened it (null when it was never opened).
 */
public record Claim(long id, long personId, String amount, String date, String note, String status,
        Long number, String due, String openedBy) {

    static String money(long cents) {
        return String.format("%d.%02d", cents / 100, cents % 100);
    }

    /** The claim's audit fields: person, amount, date, then number=<n> when it has a number. */
    String[] auditFields(String person) {
        String[] base = {"person=" + person, "amount=" + amount, "date=" + date};
        if (number == null) return base;
        String[] out = java.util.Arrays.copyOf(base, base.length + 1);
        out[base.length] = "number=" + number;
        return out;
    }
}
