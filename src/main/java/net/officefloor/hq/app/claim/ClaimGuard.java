package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;

/** Refuses a change to a claim dated inside a closed period, dated after its person's retirement, or a
 *  correction that does not name a settled claim of its person. */
final class ClaimGuard {

    private ClaimGuard() {
    }

    static void notClosed(PeriodStore periods, String sheetId, LocalDate date) throws InvalidClaimException {
        String closed = periods.closedOn(sheetId, date);
        if (closed != null)
            throw new InvalidClaimException("Period " + closed + " is closed; its claims cannot change.");
    }

    /** A correction must name a SETTLED claim of the same person by its number. */
    static void corrects(ClaimStore store, String sheetId, long personId, ClaimInput in) throws InvalidClaimException {
        if (in.corrects() != null && !store.settledOf(sheetId, personId, in.corrects()))
            throw new InvalidClaimException("Claim " + in.corrects() + " is not a settled claim of this person.");
    }

    static void notAfterRetirement(PersonStore people, String sheetId, long personId, LocalDate date)
            throws InvalidClaimException {
        LocalDate from = people.retiredFrom(sheetId, personId);
        if (from != null && date.isAfter(from))
            throw new InvalidClaimException("This person is retired from " + from + "; a claim cannot be dated after that.");
    }
}
