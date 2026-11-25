package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;

/** Refuses a change to a claim whose due-by falls inside a closed period, dated after its person's retirement, or a
 *  correction that does not name a settled claim of its person. */
final class ClaimGuard {

    private ClaimGuard() {
    }

    static void notClosed(PeriodStore periods, String sheetId, LocalDate date) throws InvalidClaimException {
        String closed = periods.closedOn(sheetId, date);
        if (closed != null)
            throw new InvalidClaimException("Period " + closed + " is closed; its claims cannot change.");
    }

    /** Refuses a change to a claim whose period (the one containing its due-by) is closed. */
    static void notClosed(PeriodStore periods, String sheetId, Claim claim) throws InvalidClaimException {
        notClosed(periods, sheetId, LocalDate.parse(claim.dueBy()));
    }

    /** Refuses a claim whose editor another user holds open. */
    static void notLockedByOther(Claim claim, String user) throws InvalidClaimException {
        if (claim.lockedBy() != null && !claim.lockedBy().equals(user))
            throw new InvalidClaimException("This claim is being edited by " + claim.lockedBy() + ".");
    }

    /** A correction must name a SETTLED claim of the same person by its number. */
    static void corrects(ClaimStore store, String sheetId, long personId, ClaimInput in) throws InvalidClaimException {
        corrects(store, sheetId, personId, in, null);
    }

    /** As {@link #corrects(ClaimStore, String, long, ClaimInput)}, and a correction may not exceed what remains of the
     *  claim it corrects (the corrections already made against it, not VOID or DELETED and not {@code exceptId}). */
    static void corrects(ClaimStore store, String sheetId, long personId, ClaimInput in, Long exceptId)
            throws InvalidClaimException {
        if (in.corrects() == null)
            return;
        if (!store.settledOf(sheetId, personId, in.corrects()))
            throw new InvalidClaimException("Claim " + in.corrects() + " is not a settled claim of this person.");
        long remaining = store.remainingOf(sheetId, personId, in.corrects(), exceptId);
        if (-in.cents() > remaining)
            throw new InvalidClaimException("A correction of claim " + in.corrects() + " may not exceed what remains of it ("
                    + java.math.BigDecimal.valueOf(Math.max(remaining, 0), 2).toPlainString() + ").");
    }

    static void notAfterRetirement(PersonStore people, String sheetId, long personId, LocalDate date)
            throws InvalidClaimException {
        LocalDate from = people.retiredFrom(sheetId, personId);
        if (from != null && date.isAfter(from))
            throw new InvalidClaimException("This person is retired from " + from + "; a claim cannot be dated after that.");
        var past = people.pastRetirementOn(sheetId, personId, date);
        if (past != null)
            throw new InvalidClaimException("This person was retired from " + past.from() + " to " + past.to()
                    + "; a claim cannot be dated within that.");
    }

    /** Refuse a reference another claim on the sheet (not {@code exceptId}) already carries, without regard to case. */
    static void refFree(ClaimStore store, String sheet, ClaimInput in, Long exceptId) throws InvalidClaimException {
        if (in.ref() != null && store.refTaken(sheet, in.ref(), exceptId))
            throw new InvalidClaimException("The reference " + in.ref() + " is already used on this sheet.");
    }
}
