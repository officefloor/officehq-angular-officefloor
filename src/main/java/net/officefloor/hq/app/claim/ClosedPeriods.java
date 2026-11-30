package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodRepository;

/**
 * A claim belongs to the period its due-by falls in: no claim whose due-by (as fixed at creation, or for a claim
 * about to be added the due-by it would be fixed with) falls inside a closed period can be added, edited, opened,
 * settled or voided.
 */
public final class ClosedPeriods {

    private ClosedPeriods() {
    }

    public static void refuse(PeriodRepository periods, String sheetId, LocalDate dueBy) throws InvalidClaimException {
        String closed = periods.closedOn(sheetId, dueBy);
        if (closed != null) {
            throw new InvalidClaimException("The period " + closed + " is closed: its claims cannot be changed.");
        }
    }

    /** Refuse a change to an existing claim whose fixed due-by falls in a closed period. */
    public static void refuse(PeriodRepository periods, String sheetId, ClaimResponse claim) throws InvalidClaimException {
        refuse(periods, sheetId, LocalDate.parse(claim.dueBy()));
    }
}
