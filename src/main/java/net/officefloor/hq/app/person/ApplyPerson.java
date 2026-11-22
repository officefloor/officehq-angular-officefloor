package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Change the person's name and grade. */
public class ApplyPerson {
    public void apply(@PathVariable("personId") String personId, @Val PersonChange change,
            PersonRepository repository, Out<Person> personOut) throws PersonNotFoundException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        if (!repository.update(change.sheetId(), id, change.name(), change.grade())) {
            throw new PersonNotFoundException(personId);
        }
        personOut.set(repository.find(change.sheetId(), id).orElseThrow());
    }
}
