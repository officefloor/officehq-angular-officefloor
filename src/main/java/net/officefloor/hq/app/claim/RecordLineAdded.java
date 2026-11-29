package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added line in the audit file, with the claim's new amount, once every rule has let it through. */
public class RecordLineAdded {
    public void record(@Val ValidLine request, @Val ClaimResponse claim, ClaimRepository repository, Audit audit,
            net.officefloor.hq.app.Rollup rollup) {
        audit.record(ClaimAudit.line("CLAIM_LINE_ADDED", request.sheetId(), request.user(), claim, claim.number(),
                repository) + " label=" + request.label() + " qty=" + request.qty() + " unit=" + request.unit().toPlainString());
        rollup.record(request.sheetId(), request.user());
    }
}
