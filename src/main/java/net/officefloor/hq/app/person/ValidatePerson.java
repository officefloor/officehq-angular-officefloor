package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a person's name and grade on a sheet that exists. */
public class ValidatePerson {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PersonRequest request,
            SheetRepository sheets, Out<PersonChange> out) throws InvalidPersonException {
        out.set(PersonRules.check(sheetId, request, sheets));
    }
}
