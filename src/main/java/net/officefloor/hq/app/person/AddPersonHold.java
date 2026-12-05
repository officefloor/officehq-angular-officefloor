package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Adds a hold to the person from its from-date (blank = the sheet's today) to its optional to-date; refuses a
 * to-date before the from-date. Publishes the from-date used; the person as now stored goes on.
 */
public class AddPersonHold {
    public Person apply(@Val ValidHold request, @Val Sheet sheet, @Val Person person, PersonRepository repository,
            Out<Hold> added) throws InvalidPersonException {
        LocalDate from = request.fromOr(sheet.todayDate());
        if (request.to() != null && request.to().isBefore(from)) {
            throw new InvalidPersonException("The hold's to-date must not be before its from-date.");
        }
        Hold hold = new Hold(from, request.to());
        repository.addHold(person.id(), hold);
        added.set(hold);
        return repository.find(person.sheetId(), person.id());
    }
}
