package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Retires the person from the date given (blank = the sheet's today); the person as now stored goes on. */
public class RetirePerson {
    public Person apply(@Val ValidRetirement request, @Val Sheet sheet, @Val Person person,
            PersonRepository repository) {
        repository.retire(person.id(), request.fromOr(sheet.todayDate()));
        return repository.find(person.sheetId(), person.id());
    }
}
