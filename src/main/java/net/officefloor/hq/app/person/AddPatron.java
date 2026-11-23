package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Name another person on the sheet as the person's patron; refuses the person themselves, someone
 *  not on the sheet and a patron already named. */
public class AddPatron {

    public void add(@Val PatronInput input, @Val Person person, @Val Sheet sheet, PersonRepository people,
            PatronRepository patrons, Out<Patron> patronOut) throws InvalidPersonException {
        if (person.getId().equals(input.patronId())) {
            throw new InvalidPersonException(person.getName() + " cannot be their own patron.");
        }
        Person patron = people.findByIdAndSheetId(input.patronId(), sheet.getId())
                .orElseThrow(() -> new InvalidPersonException("No such person on this sheet."));
        if (patrons.existsByPersonIdAndPatronId(person.getId(), patron.getId())) {
            throw new InvalidPersonException(patron.getName() + " is already a patron of " + person.getName() + ".");
        }
        patronOut.set(patrons.save(new Patron(sheet.getId(), person.getId(), patron.getId())));
    }
}
