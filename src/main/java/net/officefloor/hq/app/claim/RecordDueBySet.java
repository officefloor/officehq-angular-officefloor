package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the due-by set (CLAIM_DUE_BY_SET) in the audit file, naming the claim and ending old=<old> new=<new>. */
public class RecordDueBySet {
    public void record(@Val ValidDueBySet request, @Val DueBySet old, @Val ClaimResponse claim, ClaimRepository repository,
            Audit audit, net.officefloor.hq.app.Rollup rollup) {
        audit.record(ClaimAudit.line("CLAIM_DUE_BY_SET", request.sheetId(), request.user(), claim, claim.number(), repository)
                + " old=" + old.old() + " new=" + request.dueBy());
        rollup.record(request.sheetId(), request.user());
    }
}
