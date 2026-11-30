package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;

/** A claim added while the period its due-by falls in is soft-closed is a late entry, audited LATE_ENTRY. */
public final class LateEntries {

    private LateEntries() {
    }

    /** Once a claim is added (after its CLAIM_ADDED): mark it a late entry and write LATE_ENTRY when its period is soft-closed. */
    public static void record(PeriodRepository periods, ClaimRepository claims, Audit audit, String sheetId, String user,
            String personName, ClaimResponse added) {
        if (!periods.softClosedOn(sheetId, LocalDate.parse(added.dueBy()))) {
            return;
        }
        claims.markLate(sheetId, added.id());
        audit.change("LATE_ENTRY", sheetId, user, "person=" + personName, "amount=" + added.amount(),
                "date=" + added.date());
    }
}
