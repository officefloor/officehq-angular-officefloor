package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the change of amount (PLAN_CHANGED) in the audit file, once every rule has let it through. */
public class RecordPlanAmount {
    public void record(@Val ValidPlanAmount request, Audit audit) {
        audit.record("PLAN_CHANGED sheet=" + request.sheetId() + " by=" + request.user() + " name=" + request.personName()
                + " start=" + request.plan().start() + " amount=" + request.amount().toPlainString());
    }
}
