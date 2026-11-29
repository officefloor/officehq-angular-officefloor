package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the hold (CLAIM_HELD) or release (CLAIM_RELEASED) in the audit file, then any figures it moved. */
public class RecordClaimHeld {
    public void record(@Val ValidHold request, @Val ClaimResponse claim, ClaimRepository repository, Audit audit,
            net.officefloor.hq.app.Rollup rollup) {
        audit.record(ClaimAudit.line(claim.held() ? "CLAIM_HELD" : "CLAIM_RELEASED", request.sheetId(), request.user(),
                claim, claim.number(), repository));
        rollup.record(request.sheetId(), request.user());
    }
}
