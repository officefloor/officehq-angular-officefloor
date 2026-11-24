package net.officefloor.hq.app.plan;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Plan;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Record the added plan in the audit file once the change is written. */
public class AuditPlanAdded {

    public void audit(@Val Plan plan, @Val Sheet sheet, @Val Person person, SheetRepository sheets, Audit audit,
            HttpServletRequest http) {
        sheets.flush(); // a refused write fails here, before anything is audited
        java.util.List<String> fields = new java.util.ArrayList<>(java.util.List.of("name=" + person.getName(),
                "amount=" + plan.getAmount().setScale(2).toPlainString(), "start=" + plan.getStart(),
                plan.getDay() != null ? "day=" + plan.getDay() : "every=" + plan.getEvery(), "end=" + plan.getEnd()));
        if (plan.getTarget() != null) {
            fields.add("sheet=" + plan.getTarget());
        }
        audit.change("PLAN_ADDED", sheet.getId(), Audit.user(http), fields.toArray(String[]::new));
    }
}
