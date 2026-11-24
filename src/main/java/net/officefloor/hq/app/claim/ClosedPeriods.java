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

    /** Refuse opening {@code claim} when the period it belongs to (the one containing its due-by) caps
     *  open claims and its person already has that many OPEN or PENDING claims belonging to it. */
    static void refuseIfOverCap(PeriodRepository periods, ClaimRepository claims,
            net.officefloor.hq.app.sheet.Sheet sheet, Claim claim) throws InvalidClaimException {
        periods.lockSheet(sheet.getId());
        Period period = Period.on(periods.findBySheetIdOrderByFromAsc(sheet.getId()), ClaimResponse.dueBy(claim, sheet));
        if (period == null || period.getCap() == null) {
            return;
        }
        long open = claims.findBySheetIdAndPersonIdOrderByIdDesc(sheet.getId(), claim.getPersonId()).stream()
                .filter(c -> !c.getId().equals(claim.getId()) && c.getStatus().isOpen()
                        && period.contains(ClaimResponse.dueBy(c, sheet)))
                .count();
        if (open >= period.getCap()) {
            throw new InvalidClaimException("The person already has " + open + " open claims in period "
                    + period.getName() + ", its cap.");
        }
    }

    /** Refuse opening the claim when its person already has as many OPEN or PENDING claims as the
     *  sheet's maximum of open claims per person (no maximum: never). */
    static void refuseIfOverMaxOpen(ClaimRepository claims, net.officefloor.hq.app.sheet.Sheet sheet, Claim claim)
            throws InvalidClaimException {
        Integer max = sheet.getMaxOpen();
        if (max == null) {
            return;
        }
        long open = claims.findBySheetIdAndPersonIdOrderByIdDesc(sheet.getId(), claim.getPersonId()).stream()
                .filter(c -> !c.getId().equals(claim.getId())
                        && (c.getStatus() == ClaimStatus.OPEN || c.getStatus() == ClaimStatus.PENDING))
                .count();
        if (open >= max) {
            throw new InvalidClaimException("The person already has " + open
                    + " open or pending claims, the sheet's maximum.");
        }
    }

    /** The due-by a claim of {@code person} dated {@code date} is fixed with when created (on the sheet's
     *  today): the terms-th business day after its date (skipping Saturdays, Sundays and the sheet's
     *  holidays), with the terms in force on the day it is created. */
    static LocalDate dueByFor(net.officefloor.hq.app.person.Person person, net.officefloor.hq.app.sheet.Sheet sheet,
            LocalDate date) {
        return sheet.businessDaysAfter(date, termsFor(person, sheet, date));
    }

    /** The terms a claim of {@code person} created now has its due-by fixed with: those in force on the
     *  sheet's today (the day it is created), whatever the claim's date ({@code date} is not used). */
    static int termsFor(net.officefloor.hq.app.person.Person person, net.officefloor.hq.app.sheet.Sheet sheet,
            LocalDate date) {
        LocalDate created = sheet.getToday();
        return person == null ? sheet.termsFor(null, created) : person.termsOn(sheet, created);
    }

    /** Whether {@code date} (a claim's due-by) falls inside a soft-closed period of the sheet (a claim added then is a late entry). */
    static boolean isLateEntry(PeriodRepository periods, String sheetId, LocalDate date) {
        return Period.softClosedOn(periods.findBySheetIdOrderByFromAsc(sheetId), date) != null;
    }
}
