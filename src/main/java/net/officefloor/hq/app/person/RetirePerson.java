package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Retire the person from the given date (the sheet's today when blank). */
public class RetirePerson {

    public void retire(@Val RetireInput input, @Val Sheet sheet, @Val Person person, PersonRepository repository) {
        person.setRetiredFrom(input.fromOn(sheet));
        repository.save(person);
    }
}
