package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;

/** A claim added while the period its due-by falls in is soft-closed is a late entry, written as LATE_ENTRY after its CLAIM_ADDED. */
final class LateEntries {
    private LateEntries() {
    }

    /** Mark the just-added claim a late entry when its period is soft-closed; the claim as stored now. */
    static Claim mark(String sheetId, Claim claim, PeriodRepository periods, ClaimRepository claims) {
        if (periods.softClosedOn(sheetId, claim.periodDate()).isEmpty()) {
            return claim;
        }
        claims.markLateEntry(sheetId, claim.id());
        return claims.find(sheetId, claim.id()).orElseThrow();
    }

    /** Write the LATE_ENTRY line naming the claim, when it is a late entry. */
    static void audit(Claim claim, String user, Person person, Audit audit) {
        if (claim.lateEntry()) {
            audit.record(ClaimAudit.line("LATE_ENTRY", user, person, claim));
        }
    }
}
