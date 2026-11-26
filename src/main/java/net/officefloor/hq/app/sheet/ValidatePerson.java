package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a person: a name is required (stored trimmed; unique on the sheet ignoring case, checked when stored) the grade is one of the sheet's grades, the grade's from-date, when given, is a date, and the terms, when given, a whole number of days 0 to 9999. */
public class ValidatePerson {
    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, @RequestBody PersonRequest request,
            SheetRepository repository, Out<PersonRequest> person) throws InvalidPersonException {
        person.set(PersonRules.check(request, repository.sheetGrades(sheetId)));
    }
}
