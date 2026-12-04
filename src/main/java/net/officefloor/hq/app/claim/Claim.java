package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/**
 * A claim a person on a sheet makes: an amount in cents (0 or more), a date, a note, its status, its number
 * (null when it has none) and the due fixed when it was settled, in cents (null when none was fixed) and
 * the user who opened it (null when it was never opened).
 */
public record Claim(long id, String sheetId, long personId, long amountCents, LocalDate date, String note,
        ClaimStatus status, Long number, Long settledDueCents, String openedBy) {

    /** The same claim in another status. */
    public Claim withStatus(ClaimStatus next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, next, number, settledDueCents, openedBy);
    }

    /** The same claim with another number (null for none). */
    public Claim withNumber(Long next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, next, settledDueCents, openedBy);
    }

    /** The same claim with another fixed due (null for none). */
    public Claim withSettledDue(Long next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, next, openedBy);
    }

    /** The same claim opened by another user (null for none). */
    public Claim withOpenedBy(String next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, next);
    }

    /** Cents as money with two decimals, e.g. "12.50". */
    public static String money(long cents) {
        return String.format("%d.%02d", cents / 100, cents % 100);
    }

    /** What is due on an amount in cents at a rate in hundredths of a percent, rounded half to even to the cent. */
    public static long dueCents(long amountCents, long basisPoints) {
        long product = amountCents * basisPoints;
        long q = Math.floorDiv(product, 10000L);
        long r = Math.floorMod(product, 10000L);
        if (r > 5000 || (r == 5000 && q % 2 != 0)) q++;
        return q;
    }
}
