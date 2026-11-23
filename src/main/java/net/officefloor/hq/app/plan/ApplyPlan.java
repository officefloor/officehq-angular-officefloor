package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Plan;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add the plan to the person; a blank start takes the sheet's today. An end before the start is refused. */
public class ApplyPlan {

    public void apply(@Val PlanInput input, @Val Sheet sheet, @Val Person person, Out<Plan> planOut)
            throws InvalidPlanException {
        LocalDate start = input.start() != null ? input.start() : sheet.getToday();
        if (input.end().isBefore(start)) {
            throw new InvalidPlanException("The end date must be on or after the start date.");
        }
        planOut.set(sheet.addPlan(person.getId(), input.amount(), start, input.every(), input.day(), input.end()));
    }
}
