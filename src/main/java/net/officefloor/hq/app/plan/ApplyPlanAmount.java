package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Change the plan's amount from the sheet's today: claims generated from then on take it (its claims still DRAFT are edited to it by the next step). */
public class ApplyPlanAmount {
    public void apply(@Val PlanAmountChange change, PlanRepository plans, PersonRepository people, SheetRepository sheets,
            Audit audit) throws InvalidPlanException {
        Plan plan = plans.find(change.sheetId(), change.planId())
                .orElseThrow(() -> new InvalidPlanException("No such plan"));
        var today = sheets.find(change.sheetId()).orElseThrow().today();
        plans.changeAmount(plan.id(), today, change.amount());
        String name = people.find(change.sheetId(), plan.personId()).map(Person::name).orElse("");
        audit.record("PLAN_CHANGED sheet=" + change.sheetId() + " by=" + change.user() + " name=" + name + " start="
                + plan.start() + " amount=" + change.amount().toPlainString());
    }
}
