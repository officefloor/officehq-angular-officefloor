package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodStore;

/** Refuses a change to a claim dated inside a closed period. */
final class ClaimGuard {

    private ClaimGuard() {
    }

    static void notClosed(PeriodStore periods, String sheetId, LocalDate date) throws InvalidClaimException {
        String closed = periods.closedOn(sheetId, date);
        if (closed != null)
            throw new InvalidClaimException("Period " + closed + " is closed; its claims cannot change.");
    }
}
