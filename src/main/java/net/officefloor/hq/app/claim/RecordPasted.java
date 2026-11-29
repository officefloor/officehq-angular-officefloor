package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Val;

/** Records each pasted claim as a claim add, in the order pasted, once every line has been let through. */
public class RecordPasted {
    public void record(@Val ValidPaste request, @Val PastedClaims added, ClaimRepository repository,
            Audit audit, Rollup rollup) {
        for (int i = 0; i < request.lines().size(); i++) {
            var c = request.lines().get(i).claim();
            audit.record(ClaimAudit.line("CLAIM_ADDED", c, ClaimResponse.from(added.claims().get(i)), repository));
            if (added.claims().get(i).lateEntry()) {
                audit.record(ClaimAudit.line("LATE_ENTRY", c, ClaimResponse.from(added.claims().get(i)), repository));
            }
            rollup.record(c.sheetId(), c.user());
        }
    }
}
