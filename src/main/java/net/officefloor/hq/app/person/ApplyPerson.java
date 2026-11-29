package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;

/** Gives the loaded person the edited values and saves them; a name already in use is refused. */
public class ApplyPerson {
    public void apply(@Val PersonRequest request, @Val Person person, PersonRepository repository,
            Out<PersonResponse> response) throws InvalidPersonException {
        if (repository.nameTaken(person.sheetId(), request.name(), person.id())) {
            throw new InvalidPersonException(PersonNames.TAKEN);
        }
        Person edited = new Person(person.id(), person.sheetId(), request.name(), request.grade());
        try {
            repository.update(edited);
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(PersonNames.TAKEN);
        }
        response.set(PersonResponse.from(edited));
    }
}
