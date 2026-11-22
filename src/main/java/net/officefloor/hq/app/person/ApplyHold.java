package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Put the person on hold or take them off it. Refused when they already stand that way (another
 * user changed it first), so nothing is written twice.
 */
public class ApplyHold {
    public void apply(@PathVariable("personId") String personId, @Val HoldChange change,
            PersonRepository people, Audit audit, Rollup rollup, Out<Person> personOut)
            throws PersonNotFoundException, InvalidPersonException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (person.held() == change.held()) {
            throw new InvalidPersonException(person.name() + (change.held() ? " is already on hold" : " is not on hold"));
        }
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        if (!people.hold(change.sheetId(), id, change.held())) {
            throw new InvalidPersonException(person.name() + (change.held() ? " is already on hold" : " is not on hold"));
        }
        audit.record((change.held() ? "PERSON_HELD" : "PERSON_RELEASED") + " sheet=" + change.sheetId()
                + " by=" + change.user() + " name=" + person.name());
        rollup.record(change.sheetId(), change.user(), before);
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }
}
