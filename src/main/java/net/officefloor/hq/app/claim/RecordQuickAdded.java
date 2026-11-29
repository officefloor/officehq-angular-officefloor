package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Val;

/**
 * Records a quick-add once every rule has let it through: as the person add (when the person is new)
 * followed by the claim add, each with the figures it moved.
 */
public class RecordQuickAdded {
    public void record(@Val ValidQuickAdd request, @Val QuickAdded added, ClaimRepository repository,
            Audit audit, Rollup rollup) {
        var c = request.claim();
        if (added.personAdded()) {
            audit.record("PERSON_ADDED sheet=" + c.sheetId() + " by=" + c.user() + " name="
                    + added.person().name() + " grade=" + added.person().grade());
            rollup.record(c.sheetId(), c.user());
        }
        audit.record(ClaimAudit.line("CLAIM_ADDED", c, ClaimResponse.from(added.claim()), repository));
        if (added.claim().lateEntry()) {
            audit.record(ClaimAudit.line("LATE_ENTRY", c, ClaimResponse.from(added.claim()), repository));
        }
        rollup.record(c.sheetId(), c.user());
    }
}
