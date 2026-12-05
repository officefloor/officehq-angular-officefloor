package net.officefloor.hq.app.plan;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the plan resumed (PLAN_RESUMED name= start=); the plan goes on. */
public class RecordPlanResumed {
    public Plan record(@Parameter Plan plan, PersonRepository people, HttpServletRequest request, Audit audit) {
        Person person = people.find(plan.sheetId(), plan.personId());
        audit.record(AuditLine.of("PLAN_RESUMED", plan.sheetId(), AuditLine.user(request),
                "name=" + (person == null ? "" : person.name()), "start=" + plan.start()));
        return plan;
    }
}
