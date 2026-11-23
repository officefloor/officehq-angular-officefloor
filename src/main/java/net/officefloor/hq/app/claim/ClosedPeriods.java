package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;

/** Refuses a change to a claim whose period (the one containing its due-by) is (fully) closed; tells a
 *  late entry (a claim whose due-by falls inside a soft-closed period). */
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
                throw new InvalidClaimException("A claim due by a date in the closed period " + closed.getName()
                        + " cannot be " + what + ".");
            }
        }
    }

    /** The due-by a claim of {@code person} dated {@code date} is fixed with when created: the terms-th
     *  business day after its date (skipping Saturdays, Sundays and the sheet's holidays), with the terms in force for it then. */
    static LocalDate dueByFor(net.officefloor.hq.app.person.Person person, net.officefloor.hq.app.sheet.Sheet sheet,
            LocalDate date) {
        return sheet.businessDaysAfter(date, termsFor(person, sheet, date));
    }

    /** The terms a claim of {@code person} dated {@code date} has its due-by fixed with. */
    static int termsFor(net.officefloor.hq.app.person.Person person, net.officefloor.hq.app.sheet.Sheet sheet,
            LocalDate date) {
        return person == null ? sheet.termsFor(null, date) : person.termsOn(sheet, date);
    }

    /** Whether {@code date} (a claim's due-by) falls inside a soft-closed period of the sheet (a claim added then is a late entry). */
    static boolean isLateEntry(PeriodRepository periods, String sheetId, LocalDate date) {
        return Period.softClosedOn(periods.findBySheetIdOrderByFromAsc(sheetId), date) != null;
    }
}
