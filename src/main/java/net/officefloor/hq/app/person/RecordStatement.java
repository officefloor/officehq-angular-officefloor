package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the statement in the audit file, once every rule has let it through. */
public class RecordStatement {
    public void record(@Val ValidStatement request, @Val Statement statement, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        audit.record("STATEMENT sheet=" + request.sheetId() + " by=" + request.user() + " name="
                + statement.person().name() + " due-total=" + statement.person().statedTotal() + " claims="
                + statement.bound() + (request.asOf() == null ? "" : " asof=" + request.asOf()));
        rollup.record(request.sheetId(), request.user());
    }
}
