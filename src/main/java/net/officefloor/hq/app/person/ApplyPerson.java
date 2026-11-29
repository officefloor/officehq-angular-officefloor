package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;

/**
 * Gives the loaded person the edited values and saves them. An edit made from a version someone
 * else has since changed is refused, as is a name already in use.
 */
public class ApplyPerson {
    public void apply(@Val PersonRequest request, @Val Person person, PersonRepository repository,
            Out<PersonResponse> response) throws InvalidPersonException, PersonConflictException {
        if (request.version() == null || request.version() != person.version()) {
            throw new PersonConflictException(PersonResponse.from(person));
        }
        if (repository.nameTaken(person.sheetId(), request.name(), person.id())) {
            throw new InvalidPersonException(PersonNames.TAKEN);
        }
        Person edited = new Person(person.id(), person.sheetId(), request.name(), request.grade(),
                person.version() + 1, person.statementCount(), person.statedTotal(), person.statementDate(), person.retiredFrom(), person.held());
        boolean saved;
        try {
            saved = repository.update(edited, person.version());
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(PersonNames.TAKEN);
        }
        if (!saved) {
            Person current = repository.find(person.sheetId(), person.id()).orElse(person);
            throw new PersonConflictException(PersonResponse.from(current));
        }
        response.set(PersonResponse.from(edited));
    }
}
