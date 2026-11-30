package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodRepository;

/** No claim dated inside a closed period can be added, edited, opened, settled or voided. */
public final class ClosedPeriods {

    private ClosedPeriods() {
    }

    public static void refuse(PeriodRepository periods, String sheetId, LocalDate date) throws InvalidClaimException {
        String closed = periods.closedOn(sheetId, date);
        if (closed != null) {
            throw new InvalidClaimException("The period " + closed + " is closed: its claims cannot be changed.");
        }
    }
}
