package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Loads and locks the person a statement is taken of; a person not on the sheet is refused. */
public class LoadPersonForStatement {
    public void load(@PathVariable("personId") String personId, @Val ValidStatement request,
            PersonRepository repository, Out<Person> person) throws InvalidPersonException {
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("That person is not on this sheet.");
        }
        person.set(repository.findForUpdate(request.sheetId(), id)
                .orElseThrow(() -> new InvalidPersonException("That person is not on this sheet.")));
    }
}
