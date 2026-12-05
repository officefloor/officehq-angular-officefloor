package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Locks the sheet and loads the plan by id within it; refuses one not on it. */
public class LoadPlan {
    public void load(@PathVariable("planId") String planId, @Val Sheet sheet, PlanRepository repository,
            Out<Plan> plan) throws InvalidPlanException {
        repository.lockSheet(sheet.id()); // two pauses at once never both go through
        Plan found = null;
        try {
            found = repository.find(Long.parseLong(planId.trim()));
        } catch (NumberFormatException e) {
            // not an id: not found
        }
        if (found == null || !found.sheetId().equals(sheet.id())) {
            throw new InvalidPlanException("No such plan on this sheet.");
        }
        plan.set(found);
    }
}
