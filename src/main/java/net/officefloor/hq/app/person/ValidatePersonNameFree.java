package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Refuses adding a person whose name is already in use on the sheet, or on any sheet of its tree, (ignoring case and surrounding spaces). */
public class ValidatePersonNameFree {
    public void validate(@Val PersonRequest request, @Val Sheet sheet, PersonRepository repository,
            net.officefloor.hq.app.sheet.SheetRepository sheets)
            throws InvalidPersonException {
        DuplicatePersonNameCheck.check(repository, sheet.id(), request.name(), null);
        DuplicatePersonNameCheck.checkTree(repository, sheets, sheet.id(), request.name(), null);
        DuplicatePersonNameCheck.checkContact(repository, sheet.id(), request.contactValue(), null);
    }
}
