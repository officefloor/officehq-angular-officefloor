package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Unretires a retired person on the sheet's today: their retirement is kept as a past one (from its from-date to
 * today) and they are no longer retired; the person as now stored goes on. Refused, changing nothing, for anyone
 * not retired.
 */
public class UnretirePerson {
    public Person apply(@Val Sheet sheet, @Val Person person, PersonRepository repository)
            throws InvalidPersonException {
        if (!person.retired()) {
            throw new InvalidPersonException(person.name() + " is not retired.");
        }
        repository.unretire(person.id(), person.retiredFrom(), sheet.todayDate());
        return repository.find(person.sheetId(), person.id());
    }
}
