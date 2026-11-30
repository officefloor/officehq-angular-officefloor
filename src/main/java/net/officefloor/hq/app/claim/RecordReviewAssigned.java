package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the assignment (REVIEW_ASSIGNED) in the audit file, naming the claim and ending user=<assignee>. */
public class RecordReviewAssigned {
    public void record(@Val ValidReviewAssign request, @Val ClaimResponse claim, ClaimRepository repository, Audit audit) {
        audit.record(ClaimAudit.line("REVIEW_ASSIGNED", request.sheetId(), request.user(), claim, claim.number(), repository)
                + " user=" + request.assignee());
    }
}
