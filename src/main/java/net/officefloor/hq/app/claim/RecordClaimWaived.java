package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the waiver in the audit file, once every rule has let it through. */
public class RecordClaimWaived {
    public void record(@Val ValidWaive request, @Val ClaimResponse claim, ClaimRepository repository, Audit audit) {
        audit.record(ClaimAudit.line("CLAIM_WAIVED", request.sheetId(), request.user(), claim, claim.number(), repository));
    }
}
