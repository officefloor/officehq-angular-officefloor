package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;

/**
 * Stores the person's new name and grade, refusing a name another person on the sheet already uses,
 * and refusing the edit when the person has been saved since the version the form loaded; the
 * person as it now is goes to the next step.
 */
public class ApplyPerson {
    public Person apply(@Val PersonRequest request, @Val Person person, PersonRepository repository)
            throws InvalidPersonException, PersonConflictException {
        long expected = request.version() == null ? person.version() : request.version();
        if (expected != person.version()) {
            throw conflict();
        }
        DuplicatePersonNameCheck.check(repository, person.sheetId(), request.name(), person.id());
        if (!repository.update(person.id(), expected, request.name(), request.grade())) {
            throw conflict();
        }
        return new Person(person.id(), person.sheetId(), request.name(), request.grade(), expected + 1);
    }

    private static PersonConflictException conflict() {
        return new PersonConflictException(
                "Someone else has saved this person since you opened it; the form now shows the current values.");
    }
}
