package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the edited claim in the audit file, once every rule has let the edit through. */
public class RecordClaimEdited {
    public void record(@Val ValidClaim request, @Val ClaimResponse edited, ClaimRepository repository,
            Audit audit, net.officefloor.hq.app.Rollup rollup) {
        audit.record(ClaimAudit.line("CLAIM_EDITED", request, edited, repository));
        rollup.record(request.sheetId(), request.user());
    }
}
