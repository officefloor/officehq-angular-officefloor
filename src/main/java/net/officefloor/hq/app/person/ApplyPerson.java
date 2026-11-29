package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Gives the loaded person the edited values and saves them. */
public class ApplyPerson {
    public void apply(@Val PersonRequest request, @Val Person person, PersonRepository repository,
            Out<PersonResponse> response) {
        Person edited = new Person(person.id(), person.sheetId(), request.name(), request.grade());
        repository.update(edited);
        response.set(PersonResponse.from(edited));
    }
}
