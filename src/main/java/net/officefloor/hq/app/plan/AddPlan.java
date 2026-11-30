package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.person.Person;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Adds the checked plan to the loaded person. */
public class AddPlan {
    public void add(@Val ValidPlan request, @Val Person person, PlanRepository repository, Out<Plan> plan) {
        repository.lockSheet(request.sheetId());
        plan.set(repository.insert(request.sheetId(), person.id(), request.amount(), request.start(), request.every(), request.day(),
                request.end(), request.target(), request.user()));
    }
}
