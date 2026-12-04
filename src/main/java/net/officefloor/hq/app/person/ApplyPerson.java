package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;

/**
 * Stores the person's new name and grade, refusing a name another person on the sheet already uses;
 * the person as it now is goes to the next step.
 */
public class ApplyPerson {
    public Person apply(@Val PersonRequest request, @Val Person person, PersonRepository repository)
            throws InvalidPersonException {
        DuplicatePersonNameCheck.check(repository, person.sheetId(), request.name(), person.id());
        repository.update(person.id(), request.name(), request.grade());
        return new Person(person.id(), person.sheetId(), request.name(), request.grade());
    }
}
