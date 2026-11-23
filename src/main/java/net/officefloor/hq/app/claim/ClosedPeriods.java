package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;

/** Refuses a change to a claim dated inside a (fully) closed period; tells a late entry (dated inside a soft-closed one). */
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

    /** Whether {@code date} falls inside a soft-closed period of the sheet (a claim added then is a late entry). */
    static boolean isLateEntry(PeriodRepository periods, String sheetId, LocalDate date) {
        return Period.softClosedOn(periods.findBySheetIdOrderByFromAsc(sheetId), date) != null;
    }
}
