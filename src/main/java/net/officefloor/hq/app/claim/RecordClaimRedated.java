package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the re-date in the audit file, once every rule has let it through, then the figures it moved. */
public class RecordClaimRedated {
    public void record(@Val ValidRedate request, @Val ClaimResponse redated, @Val Redating redating,
            ClaimRepository repository, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        audit.record(ClaimAudit.line("CLAIM_REDATED", request.sheetId(), request.user(), redated, redated.number(),
                repository) + " old=" + redating.from() + " new=" + redating.to());
        rollup.record(request.sheetId(), request.user());
    }
}
