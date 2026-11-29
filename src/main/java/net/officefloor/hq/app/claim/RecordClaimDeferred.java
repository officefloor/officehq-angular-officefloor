package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the deferral in the audit file, once every rule has let it through, then the figures it moved. */
public class RecordClaimDeferred {
    public void record(@Val ValidDefer request, @Val ClaimResponse deferred, ClaimRepository repository, Audit audit,
            net.officefloor.hq.app.Rollup rollup) {
        audit.record(ClaimAudit.line("CLAIM_DEFERRED", request.sheetId(), request.user(), deferred, deferred.number(),
                repository) + " until=" + request.until());
        rollup.record(request.sheetId(), request.user());
    }
}
