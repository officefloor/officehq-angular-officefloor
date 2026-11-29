package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the move of a claim in the audit file, once every rule has let it through, then the figures it moved. */
public class RecordClaimReassigned {
    public void record(@Val ValidReassign request, @Val ClaimResponse moved, @Val Reassignment reassignment,
            ClaimRepository repository, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        audit.record(ClaimAudit.line("CLAIM_REASSIGNED", request.sheetId(), request.user(), moved, moved.number(),
                repository) + " from=" + reassignment.from() + " to=" + reassignment.to());
        rollup.record(request.sheetId(), request.user());
    }
}
