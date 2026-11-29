package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the status change in the audit file, once every rule has let it through. */
public class RecordStatusChanged {
    public void record(@Val ValidStatusChange request, @Val ClaimResponse changed,
            ClaimRepository repository, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        // A voided claim keeps its number, so its line carries it (a voided draft has none).
        Integer number = changed.number();
        audit.record(ClaimAudit.line(request.action().event, request.sheetId(), request.user(), changed,
                number, repository)
                + (request.action() == ClaimStatus.Action.SETTLE
                        ? " due=" + (changed.settledDue() == null ? "n/a" : changed.settledDue())
                        : ""));
        rollup.record(request.sheetId(), request.user());
    }
}
