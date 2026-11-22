package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Change the person's name and grade. */
public class ApplyPerson {
    public void apply(@PathVariable("personId") String personId, @Val PersonChange change,
            PersonRepository repository, Audit audit, Rollup rollup, Out<Person> personOut) throws PersonNotFoundException, InvalidPersonException,
            PersonConflictException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person current = repository.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (change.version() != null && change.version() != current.version()) {
            throw new PersonConflictException();
        }
        if (repository.nameTaken(change.sheetId(), change.name(), id)) {
            throw new InvalidPersonException("The name " + change.name() + " is already on this sheet");
        }
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        if (!repository.update(change.sheetId(), id, change.name(), change.grade(), change.version())) {
            throw new PersonConflictException();      // saved by someone else since it was read above
        }
        Person person = repository.find(change.sheetId(), id).orElseThrow();
        audit.record("PERSON_EDITED sheet=" + change.sheetId() + " by=" + change.user()
                + " name=" + person.name() + " grade=" + person.grade());
        rollup.record(change.sheetId(), change.user(), before);
        personOut.set(person);
    }
}
