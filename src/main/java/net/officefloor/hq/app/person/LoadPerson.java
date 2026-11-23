package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Fetch a person on the sheet by id. */
public class LoadPerson {

    public void load(@PathVariable("personId") String personId, @Val Sheet sheet, PersonRepository repository,
            Out<Person> personOut) throws PersonNotFoundException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException("No such person on this sheet.");
        }
        personOut.set(repository.findByIdAndSheetId(id, sheet.getId())
                .orElseThrow(() -> new PersonNotFoundException("No such person on this sheet.")));
    }
}
