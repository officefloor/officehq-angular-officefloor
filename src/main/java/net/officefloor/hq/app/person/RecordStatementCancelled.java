package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the cancelled statement in the audit file, once every rule has let it through. */
public class RecordStatementCancelled {
    public void record(@Val ValidStatement request, @Val CancelledStatement cancelled, Audit audit,
            net.officefloor.hq.app.Rollup rollup) {
        audit.record("STATEMENT_CANCELLED sheet=" + request.sheetId() + " by=" + request.user() + " name="
                + cancelled.name() + " due-total=" + cancelled.dueTotal());
        rollup.record(request.sheetId(), request.user());
    }
}
