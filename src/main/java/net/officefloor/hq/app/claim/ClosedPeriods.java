package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodRepository;

/** No claim whose due-by falls inside a closed period can be added, edited, opened, settled or voided. */
final class ClosedPeriods {
    private ClosedPeriods() {
    }

    /** Refuse when {@code date} falls in a closed period on the sheet. Holds the sheet's row so a close and a claim change run one after the other. */
    static void refuse(PeriodRepository periods, String sheetId, LocalDate date) throws InvalidClaimException {
        periods.lockSheet(sheetId);
        var closed = periods.closedOn(sheetId, date);
        if (closed.isPresent()) {
            throw new InvalidClaimException("The claim's due-by " + date + " is in the closed period " + closed.get().name());
        }
    }
}
