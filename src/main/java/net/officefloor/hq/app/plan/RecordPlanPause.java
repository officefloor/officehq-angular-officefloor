package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the pause (PLAN_PAUSED) or resume (PLAN_RESUMED) in the audit file, once every rule has let it through. */
public class RecordPlanPause {
    public void record(@Val ValidPlanPause request, Audit audit) {
        audit.record((request.paused() ? "PLAN_PAUSED" : "PLAN_RESUMED") + " sheet=" + request.sheetId() + " by="
                + request.user() + " name=" + request.personName() + " start=" + request.plan().start());
    }
}
