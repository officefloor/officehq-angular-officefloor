package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the reminder in the audit file, once every rule has let it through. */
public class RecordClaimReminded {
    public void record(@Val ValidRemind request, @Val ClaimResponse claim, @Val RemindEscalation escalation,
            ClaimRepository repository, Audit audit) {
        audit.record(ClaimAudit.line("REMIND", request.sheetId(), request.user(), claim, claim.number(), repository));
        if (escalation.escalated()) {
            audit.record(ClaimAudit.line("ESCALATE", request.sheetId(), request.user(), claim, claim.number(), repository));
        }
    }
}
