package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the status change in the audit file, once every rule has let it through. */
public class RecordStatusChanged {
    public void record(@Val ValidStatusChange request, @Val ClaimResponse changed, ClaimRepository repository,
            Audit audit) {
        audit.record(ClaimAudit.line(request.action().event, request.sheetId(), request.user(), changed,
                repository));
    }
}
