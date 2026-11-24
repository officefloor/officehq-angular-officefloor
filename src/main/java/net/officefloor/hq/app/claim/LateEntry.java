package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;

/** A claim added while its period is soft-closed is a late entry: it is marked so and LATE_ENTRY is
 *  written after its CLAIM_ADDED line. */
public final class LateEntry {

    private LateEntry() {
    }

    /** Mark the just-added claim a late entry when its period is soft-closed and audit it; the claim as stored now. */
    public static Claim record(PeriodStore periods, ClaimStore store, Audit audit, String sheet, String user,
            String person, Claim added) {
        if (periods.softClosedOn(sheet, LocalDate.parse(added.dueBy())) == null) return added;
        store.markLateEntry(sheet, added.id());
        audit.change("LATE_ENTRY", sheet, user, "person=" + person, "amount=" + added.amount(), "date=" + added.date());
        return store.find(sheet, added.id());
    }
}
