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
 * when it is created, from the terms in force on the day it is created (the sheet's today then): its
 * person's own, else those of the grade they had that day, else the sheet's; it never moves.
 * Deferred-until is the date an open claim was deferred to (null when never deferred): until the
 * sheet's today reaches it, and while no statement binds it, the claim counts in no total, is not overdue, cannot be settled and a
 * statement leaves it unbound; from that day on it is an open claim like any other. Proofs is the number
 * of proofs added to it. Split-from is the number of the open claim it was split off (null for any other).
 * Late entry says it was added while the period its date falls in was soft-closed.
 * Ref is its external reference, unique on the sheet without regard to case (null for none).
 * Tags are its tags, trimmed, lower-cased, without repeats, sorted and comma separated (null for none).
 * Held says the claim is held: while open or pending it counts in no live total unless a statement binds it.
 */
public record Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note,
        ClaimStatus status, String number, BigDecimal settledDue, String openedBy, boolean stated,
        BigDecimal statedDue, String corrects, LocalDate dueBy, LocalDate deferredUntil, int proofs, String splitFrom, boolean lateEntry, String ref, String tags, boolean held) {

    Claim withStatus(ClaimStatus to, String number) {
        return new Claim(id, sheetId, personId, amount, date, note, to, number, settledDue, openedBy, stated, statedDue, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, ref, tags, held);
    }

    Claim withSettledDue(BigDecimal due) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, ref, tags, held);
    }

    Claim withOpenedBy(String by) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, settledDue, by, stated, statedDue, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, ref, tags, held);
    }

    /** The claim moved to another person, unbound from any statement. */
    Claim withPerson(long to) {
        return new Claim(id, sheetId, to, amount, date, note, status, number, settledDue, openedBy, false, null, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, ref, tags, held);
    }

    /** The claim bound by a statement to a figure (null for n/a), or unbound when not stated. */
    public Claim withStated(boolean bound, BigDecimal due) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, bound,
                bound ? due : null, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, ref, tags, held);
    }

    /** The claim deferred until the date; it keeps what a statement bound it to (while bound it still counts; its deferral takes effect once unbound). */
    Claim withDeferredUntil(LocalDate until) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, until, proofs, splitFrom, lateEntry, ref, tags, held);
    }

    /** The claim re-dated to the date with the number; its due-by and what a statement bound it to stay. */
    Claim withDate(LocalDate to, String newNumber) {
        return new Claim(id, sheetId, personId, amount, to, note, status, newNumber, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, ref, tags, held);
    }

    /** The claim with one more proof. */
    Claim withProofAdded() {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, deferredUntil, proofs + 1, splitFrom, lateEntry, ref, tags, held);
    }

    /** The claim with the amount, unbound from any statement (what a split leaves it). */
    Claim withAmountUnbound(BigDecimal to) {
        return new Claim(id, sheetId, personId, to, date, note, status, number, settledDue, openedBy, false, null,
                corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, ref, tags, held);
    }

    /** The claim held or released. */
    Claim withHeld(boolean to) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, ref, tags, to);
    }

    /**
     * Whether the claim's deferral is in effect on the sheet's today: open (or settled while a statement
     * bound it), with a deferred-until date after today, and no statement binding it. A claim a statement
     * binds stays in the totals, counts and can be settled while bound; its deferral takes effect only once
     * the binding ends (the statement is cancelled, or the next statement leaves it unbound).
     */
    public boolean deferredOn(LocalDate today) {
        return !stated && (status == ClaimStatus.OPEN || status == ClaimStatus.SETTLED)
                && deferredUntil != null && today != null && deferredUntil.isAfter(today);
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
     * Whether a statement binds the claim's figure now: it is stated (a pending claim is bound like any
     * other claim that counts, and shows and totals the bound figure).
     */
    public boolean bound() {
        return stated;
    }

    /**
     * Whether the claim counts in the live totals (claimed, due-total, the sheet's totals and a period's
     * total) given the holds given (only a reached retirement's: a person's or claim's own hold no longer
     * takes a claim out of any total): an open or pending claim dated within one of them does not,
     * unless a statement binds it (then it counts whatever its date). A claim deferred on the sheet's today does not count.
     */
    public boolean countsLive(java.util.List<net.officefloor.hq.app.person.PersonHold> holds, LocalDate today) {
        if (deferredOn(today)) return false;
        return status == ClaimStatus.SETTLED
                || (status.isOpen() && (bound() || !net.officefloor.hq.app.person.PersonHold.anyCovers(holds, date)));
    }

    /**
     * Whether the claim counts in claimed (a person's claimed, the claimed-total): as {@link #countsLive}, but
     * a hold (the person's or the claim's own) does not take it out; only the holds given (a retirement's) do.
     */
    public boolean countsClaimed(java.util.List<net.officefloor.hq.app.person.PersonHold> holds, LocalDate today) {
        if (deferredOn(today)) return false;
        return status == ClaimStatus.SETTLED
                || (status.isOpen() && (bound() || !net.officefloor.hq.app.person.PersonHold.anyCovers(holds, date)));
    }

    /**
     * Whether the claim counts in a period's due-total given the status it had at the end of the
     * period's last day (null when it did not exist yet): as {@link #countsLive}, but by that status;
     * a claim deferred on the sheet's today, or one still open and dated within a hold, is still left out.
     */
    public boolean countsAsOf(ClaimStatus asOf, java.util.List<net.officefloor.hq.app.person.PersonHold> holds,
            LocalDate today) {
        if (asOf == null || deferredOn(today)) return false;
        return asOf == ClaimStatus.SETTLED
                || (asOf.isOpen() && (bound() || !status.isOpen()
                        || !net.officefloor.hq.app.person.PersonHold.anyCovers(holds, date)));
    }
}
