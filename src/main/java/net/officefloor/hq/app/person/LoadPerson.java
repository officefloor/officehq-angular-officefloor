package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** Loads the person being edited from the sheet; a person not on the sheet is refused. */
public class LoadPerson {
    public void load(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            PersonRepository repository, Out<Person> person) throws InvalidPersonException {
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("That person is not on this sheet.");
        }
        person.set(repository.find(sheetId.trim(), id)
                .orElseThrow(() -> new InvalidPersonException("That person is not on this sheet.")));
    }
}
