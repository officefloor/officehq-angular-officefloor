package net.officefloor.hq.app.plan;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Plan;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Record PLAN_RESUMED (the person's name and the plan's start) once the change is written. */
public class AuditPlanResumed {

    public void audit(@Val Plan plan, @Val Sheet sheet, PersonRepository people, SheetRepository sheets, Audit audit,
            HttpServletRequest http) {
        sheets.flush(); // a refused write fails here, before anything is audited
        String name = people.findByIdAndSheetId(plan.getPersonId(), sheet.getId()).map(Person::getName).orElse("");
        audit.change("PLAN_RESUMED", sheet.getId(), Audit.user(http), "name=" + name, "start=" + plan.getStart());
    }
}
