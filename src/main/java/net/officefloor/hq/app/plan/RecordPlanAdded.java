package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.plugin.variable.Val;

/** Records the added plan (PLAN_ADDED) in the audit file, once every rule has let it through. */
public class RecordPlanAdded {
    public void record(@Val ValidPlan request, @Val Person person, @Val Plan plan, Audit audit) {
        audit.record("PLAN_ADDED sheet=" + request.sheetId() + " by=" + request.user() + " name=" + person.name()
                + " amount=" + plan.amount().toPlainString() + " start=" + plan.start() + (plan.day() != null ? " day=" + plan.day() : " every=" + plan.every())
                + " end=" + plan.end() + (plan.target() != null ? " sheet=" + plan.target() : ""));
    }
}
