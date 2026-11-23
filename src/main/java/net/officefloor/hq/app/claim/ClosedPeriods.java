package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;

/** Refuses a change to a claim dated inside a closed period. */
final class ClosedPeriods {

    private ClosedPeriods() {
    }

    /** Hold the sheet (so a period closed at once is seen) and refuse when any of {@code dates}
     *  falls inside a closed period of the sheet. */
    static void refuseIfClosed(PeriodRepository periods, String sheetId, String what, LocalDate... dates)
            throws InvalidClaimException {
        periods.lockSheet(sheetId);
        List<Period> all = periods.findBySheetIdOrderByFromAsc(sheetId);
        for (LocalDate date : dates) {
            Period closed = Period.closedOn(all, date);
            if (closed != null) {
                throw new InvalidClaimException("A claim dated in the closed period " + closed.getName()
                        + " cannot be " + what + ".");
            }
        }
    }
}
