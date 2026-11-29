package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodRepository;

/** Refuses a change to a claim whose due-by falls inside a closed period. */
final class ClosedPeriods {

    private ClosedPeriods() {
    }

    static void refuse(PeriodRepository periods, String sheetId, LocalDate date) throws InvalidClaimException {
        var closed = periods.closedOn(sheetId, date);
        if (closed.isPresent()) {
            throw new InvalidClaimException("Period " + closed.get().name() + " is closed: its claims cannot change.");
        }
    }
}
