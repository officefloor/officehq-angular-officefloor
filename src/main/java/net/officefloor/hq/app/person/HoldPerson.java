package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add a hold to the person, from its from-date (the sheet's today when blank) to its optional to-date. */
public class HoldPerson {

    public void hold(@Val HoldInput input, @Val Person person, @Val Sheet sheet, PersonRepository repository,
            Out<PersonHold> holdOut) throws InvalidPersonException {
        PersonHold hold = new PersonHold(input.from() == null ? sheet.getToday() : input.from(), input.to());
        if (hold.getTo() != null && hold.getTo().isBefore(hold.getFrom())) {
            throw new InvalidPersonException("The hold's to-date must not be before its from-date.");
        }
        person.addHold(hold);
        repository.save(person);
        holdOut.set(hold);
    }
}
