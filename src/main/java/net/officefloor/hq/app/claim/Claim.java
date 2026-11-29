package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A claim made by a person on a sheet, as stored. Its number is null unless it is opened or settled.
 * Its settled due is the due fixed when it was settled; null while it is live (not settled, or
 * settled while its grade had no rate). Its opened-by is the user who opened it; null until opened.
 * Stated says the person's last statement bound it; its stated due is the figure it was bound to
 * (null when it had none then, n/a). Corrects is the number of the settled claim of the same person a
 * correction (a claim with a negative amount) corrects; null for any other claim. Its due-by is fixed
 * when it is created, from the terms of its person's grade in force on its date, and never moves.
 */
public record Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note,
        ClaimStatus status, String number, BigDecimal settledDue, String openedBy, boolean stated,
        BigDecimal statedDue, String corrects, LocalDate dueBy) {

    Claim withStatus(ClaimStatus to, String number) {
        return new Claim(id, sheetId, personId, amount, date, note, to, number, settledDue, openedBy, stated, statedDue, corrects, dueBy);
    }

    Claim withSettledDue(BigDecimal due) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects, dueBy);
    }

    Claim withOpenedBy(String by) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, settledDue, by, stated, statedDue, corrects, dueBy);
    }

    /** The claim moved to another person, unbound from any statement. */
    Claim withPerson(long to) {
        return new Claim(id, sheetId, to, amount, date, note, status, number, settledDue, openedBy, false, null, corrects, dueBy);
    }

    /** The claim bound by a statement to a figure (null for n/a), or unbound when not stated. */
    public Claim withStated(boolean bound, BigDecimal due) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, bound,
                bound ? due : null, corrects, dueBy);
    }

    /** Whether the claim is a correction: its amount is below zero. */
    public boolean isCorrection() {
        return amount.signum() < 0;
    }

    /** Whether the claim counts toward claimed and due: open, pending and settled claims do. */
    public boolean counts() {
        return status.isOpen() || status == ClaimStatus.SETTLED;
    }

    /**
     * Whether a statement binds the claim's figure now: it is stated and not pending (a pending claim
     * shows its live figure, and is bound again if it is rejected back to open).
     */
    public boolean bound() {
        return stated && status != ClaimStatus.PENDING;
    }

    /**
     * Whether the claim counts in the live totals (claimed, due-total, the sheet's totals and a period's
     * total) given its person's holds: an open or pending claim dated within one of them does not,
     * unless a statement binds it (then it counts whatever its date).
     */
    public boolean countsLive(java.util.List<net.officefloor.hq.app.person.PersonHold> holds) {
        return status == ClaimStatus.SETTLED
                || (status.isOpen() && (bound() || !net.officefloor.hq.app.person.PersonHold.anyCovers(holds, date)));
    }
}
