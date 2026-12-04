package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/**
 * A claim a person on a sheet makes: an amount in cents (0 or more), a date, a note, its status, its number
 * (null when it has none) and the due fixed when it was settled, in cents (null when none was fixed) and
 * the user who opened it (null when it was never opened), and whether it is bound to the figure it had at its
 * person's last statement (stated) with that figure in cents (null when it had none).
 */
public record Claim(long id, String sheetId, long personId, long amountCents, LocalDate date, String note,
        ClaimStatus status, Long number, Long settledDueCents, String openedBy, boolean stated, Long statedDueCents) {

    /** The same claim in another status. */
    public Claim withStatus(ClaimStatus next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, next, number, settledDueCents, openedBy, stated, statedDueCents);
    }

    /** The same claim with another number (null for none). */
    public Claim withNumber(Long next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, next, settledDueCents, openedBy, stated, statedDueCents);
    }

    /** The same claim with another fixed due (null for none). */
    public Claim withSettledDue(Long next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, next, openedBy, stated, statedDueCents);
    }

    /** The same claim opened by another user (null for none). */
    public Claim withOpenedBy(String next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, next, stated, statedDueCents);
    }

    /** Whether the claim counts toward claimed, due and every total: OPEN and SETTLED do. */
    public boolean counts() {
        return status == ClaimStatus.OPEN || status == ClaimStatus.SETTLED;
    }

    /**
     * The figure the claim shows, in cents: the due fixed when it was settled; else the figure bound at its
     * person's last statement; else its live due ({@code live}, null when no rate applies).
     */
    public Long figure(Long live) {
        if (status == ClaimStatus.SETTLED && settledDueCents != null) return settledDueCents;
        if (stated) return statedDueCents;
        return live;
    }

    /** Whether the claim keeps a figure whatever the rates: one fixed at settling, or one bound at a statement. */
    public boolean keepsFigure() {
        return (status == ClaimStatus.SETTLED && settledDueCents != null) || (stated && statedDueCents != null);
    }

    /** Cents as money with two decimals, e.g. "12.50". */
    public static String money(long cents) {
        return String.format("%d.%02d", cents / 100, cents % 100);
    }

    /**
     * A claim's live due on an amount in cents at a rate in hundredths of a percent, with the sheet's floor in
     * cents: what is due, but at least the floor.
     */
    public static long liveDueCents(long amountCents, long basisPoints, long floorCents) {
        return Math.max(dueCents(amountCents, basisPoints), floorCents);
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
