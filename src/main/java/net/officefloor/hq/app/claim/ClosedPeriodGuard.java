package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;

/** Refuses a date that falls inside one of the sheet's closed periods. */
final class ClosedPeriodGuard {
    private ClosedPeriodGuard() {
    }

    static void check(String sheetId, LocalDate date, PeriodRepository periods) throws ClaimInClosedPeriodException {
        Period closed = periods.closedContaining(sheetId, date);
        if (closed != null) {
            throw new ClaimInClosedPeriodException("The claim's date " + date + " is in closed period "
                    + closed.name() + ".");
        }
    }
}
