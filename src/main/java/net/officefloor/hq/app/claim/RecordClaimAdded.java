package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added claim in the audit file, once every rule has let the add through. */
public class RecordClaimAdded {
    public void record(@Val ValidClaim request, @Val Claim claim, ClaimRepository repository, Audit audit) {
        audit.record(ClaimAudit.line("CLAIM_ADDED", request, ClaimResponse.from(claim), repository));
    }
}
