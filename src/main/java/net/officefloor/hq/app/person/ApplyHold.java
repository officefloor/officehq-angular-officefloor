package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Add a hold on the person over its dates. A hold ends on its to-date: there is no separate release. */
public class ApplyHold {
    public void apply(@PathVariable("personId") String personId, @Val HoldChange change,
            PersonRepository people, Audit audit, Rollup rollup, Out<Person> personOut)
            throws PersonNotFoundException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        hold(change, person, people, audit, rollup);
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }

    /** Add the hold to the person, with its PERSON_HELD and rollup lines: the row's hold and the bulk hold both use this. */
    static void hold(HoldChange change, Person person, PersonRepository people, Audit audit, Rollup rollup) {
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        people.addHold(person.id(), change.from(), change.to());
        audit.record("PERSON_HELD sheet=" + change.sheetId() + " by=" + change.user() + " name=" + person.name()
                + " from=" + change.from());
        rollup.record(change.sheetId(), change.user(), before);
    }
}
