package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the status change in the audit file, once every rule has let it through. */
public class RecordStatusChanged {
    public void record(@Val ValidStatusChange request, @Val ClaimResponse changed, @Val Claim before,
            ClaimRepository repository, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        // A voided claim's line carries the number it had before voiding cleared it.
        Integer number = changed.number() != null ? changed.number() : before.number();
        audit.record(ClaimAudit.line(request.action().event, request.sheetId(), request.user(), changed,
                number, repository)
                + (request.action() == ClaimStatus.Action.SETTLE
                        ? " due=" + (changed.settledDue() == null ? "n/a" : changed.settledDue())
                        : ""));
        rollup.record(request.sheetId(), request.user());
    }
}
