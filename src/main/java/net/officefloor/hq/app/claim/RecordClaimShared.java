package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the share in the audit file, once every rule has let it through, then the figures it moved. */
public class RecordClaimShared {
    public void record(@Val ValidShare request, @Val ClaimResponse claim, ClaimRepository repository, Audit audit,
            net.officefloor.hq.app.Rollup rollup) {
        audit.record(ClaimAudit.line("CLAIM_SHARED", request.sheetId(), request.user(), claim, claim.number(), repository)
                + " with=" + repository.personName(request.sheetId(), request.personId())
                + " share=" + request.share().toPlainString());
        rollup.record(request.sheetId(), request.user());
    }
}
