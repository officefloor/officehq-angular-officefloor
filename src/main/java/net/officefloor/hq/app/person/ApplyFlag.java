package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Flag the person with a reason until a date, replacing any flag they had. */
public class ApplyFlag {
    public void apply(@PathVariable("personId") String personId, @Val FlagChange change, PersonRepository people,
            Audit audit, Out<Person> personOut) throws PersonNotFoundException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        people.setFlag(id, change.reason(), change.until());
        audit.record("PERSON_FLAGGED sheet=" + change.sheetId() + " by=" + change.user() + " name=" + person.name()
                + " reason=" + change.reason() + " until=" + change.until());
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }
}
