package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the status change in the audit file, once every rule has let it through. */
public class RecordStatusChanged {
    public void record(@Val ValidStatusChange request, @Val ClaimResponse changed, @Val Resettlement resettlement,
            ClaimRepository repository, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        ClaimStatus.Action action = request.action();
        // A clerk's settling above the clerk limit left the claim pending.
        boolean pending = ClaimStatus.PENDING.name().equals(changed.status());
        String event = pending ? "CLAIM_PENDING" : action.event;
        String tail = "";
        if (!pending && (action == ClaimStatus.Action.SETTLE || action == ClaimStatus.Action.APPROVE)) {
            tail = " due=" + (changed.settledDue() == null ? "n/a" : changed.settledDue());
        } else if (action == ClaimStatus.Action.RESETTLE) {
            tail = resettlement.tail();
        } else if (action == ClaimStatus.Action.REJECT) {
            tail = " reason=" + request.reason();
        }
        // A voided claim keeps its number, so its line carries it (a voided draft has none).
        audit.record(ClaimAudit.line(event, request.sheetId(), request.user(), changed, changed.number(), repository)
                + tail);
        rollup.record(request.sheetId(), request.user());
    }
}
