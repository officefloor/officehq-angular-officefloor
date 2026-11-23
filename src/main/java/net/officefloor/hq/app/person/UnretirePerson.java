package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Unretire a retired person on the sheet's today, keeping the retirement as a past one. Anyone not
 *  retired is refused. */
public class UnretirePerson {

    public void unretire(@Val Sheet sheet, @Val Person person, PersonRepository repository)
            throws InvalidPersonException {
        if (!person.isRetired()) {
            throw new InvalidPersonException(person.getName() + " is not retired.");
        }
        person.unretire(sheet.getToday());
        repository.save(person);
    }
}
