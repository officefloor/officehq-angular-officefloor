package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.person.Person;
import net.officefloor.plugin.variable.Val;

/** Adds the plan to the person; the stored plan goes on. */
public class SavePlan {
    public Plan save(@Val ValidPlan plan, @Val Person person, PlanRepository repository) {
        return repository.insert(person.sheetId(), person.id(), plan);
    }
}
