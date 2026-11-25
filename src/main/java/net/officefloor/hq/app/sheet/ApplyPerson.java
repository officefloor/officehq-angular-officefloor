package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.web.HttpHeaderParameter;

/** Stores the validated name and grade on an existing person of the sheet and publishes the sheet. */
public class ApplyPerson {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PersonRequest person, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        if (repository.nameInUse(id, person.name(), pid)) {
            throw new InvalidPersonException("That name is already in use on this sheet");
        }
        boolean updated;
        try {
            updated = repository.updatePerson(id, pid, person.name(), person.grade());
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException("That name is already in use on this sheet");
        }
        if (!updated) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        audit.personEdited(id, user, person.name(), person.grade());
        sheet.set(repository.find(id));
    }
}
