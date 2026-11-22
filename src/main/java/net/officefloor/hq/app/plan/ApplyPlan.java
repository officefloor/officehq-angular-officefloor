package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonNotFoundException;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Add the plan to the person, after the sheet's other plans. */
public class ApplyPlan {
    public void apply(@PathVariable("personId") String personId, @Val PlanChange change, PersonRepository people,
            PlanRepository plans, Audit audit) throws PersonNotFoundException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        plans.add(change.sheetId(), person.id(), change.amount(), change.start(), change.every(), change.day(), change.end(),
                change.targetSheet());
        audit.record("PLAN_ADDED sheet=" + change.sheetId() + " by=" + change.user() + " name=" + person.name()
                + " amount=" + change.amount().toPlainString() + " start=" + change.start()
                + (change.day() != null ? " day=" + change.day() : " every=" + change.every()) + " end=" + change.end()
                + (change.targetSheet() != null ? " sheet=" + change.targetSheet() : ""));
    }
}
