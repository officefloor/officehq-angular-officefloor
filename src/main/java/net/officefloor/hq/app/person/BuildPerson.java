package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add the person to the sheet. */
public class BuildPerson {
    public void build(@Val PersonChange change, PersonRepository repository, Audit audit, Out<Person> personOut)
            throws InvalidPersonException {
        if (repository.nameTaken(change.sheetId(), change.name(), PersonRepository.NO_PERSON)) {
            throw new InvalidPersonException("The name " + change.name() + " is already on this sheet");
        }
        Person person = repository.insert(change.sheetId(), change.name(), change.grade());
        audit.record("PERSON_ADDED sheet=" + change.sheetId() + " by=" + change.user()
                + " name=" + person.name() + " grade=" + person.grade());
        personOut.set(person);
    }
}
