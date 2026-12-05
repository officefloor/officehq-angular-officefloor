package net.officefloor.hq.app.plan;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/**
 * Audits the plan added (PLAN_ADDED name= amount= start= every= end=, then sheet= when it names a descendant; day= in place of every= for a monthly
 * plan); the plan goes on.
 */
public class RecordPlanAdded {
    public Plan record(@Parameter Plan plan, @Val Person person, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("PLAN_ADDED", plan.sheetId(), AuditLine.user(request), "name=" + person.name(),
                "amount=" + Claim.money(plan.amountCents()), "start=" + plan.start(), (plan.monthly() ? "day=" + plan.day() : "every=" + plan.every()),
                "end=" + plan.end(), plan.targetSheetId() == null ? null : "sheet=" + plan.targetSheetId()));
        return plan;
    }
}
