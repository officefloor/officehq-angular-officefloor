package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/**
 * Records the split in the audit file, once every rule has let it through: CLAIM_SPLIT naming the original
 * with its remaining amount and the new claim's number (blank: it is numbered when settled), CLAIM_OPENED for the new claim, then the figures it moved.
 */
public class RecordClaimSplit {
    public void record(@Val ValidSplit request, @Val SplitResponse split, ClaimRepository repository, Audit audit,
            net.officefloor.hq.app.Rollup rollup) {
        audit.record(ClaimAudit.line("CLAIM_SPLIT", request.sheetId(), request.user(), split.original(),
                split.original().number(), repository) + " into=" + (split.created().number() == null ? "" : split.created().number()));
        audit.record(ClaimAudit.line("CLAIM_OPENED", request.sheetId(), request.user(), split.created(),
                split.created().number(), repository));
        rollup.record(request.sheetId(), request.user());
    }
}
