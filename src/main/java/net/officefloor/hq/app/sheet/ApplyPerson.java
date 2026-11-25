package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.web.HttpHeaderParameter;

/**
 * Stores the validated name and grade on an existing person of the sheet and publishes the sheet; refused when
 * someone else saved the person after the editor loaded it (its version has moved on).
 */
public class ApplyPerson {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PersonRequest person, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException, InvalidPersonException, PersonConflictException {
        String id = SheetIds.valid(sheetId);
        Sheet before = repository.find(id);
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        if (!repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        if (repository.nameInUse(id, person.name(), pid)) {
            throw new InvalidPersonException("That name is already in use on this sheet");
        }
        boolean updated;
        try {
            updated = repository.updatePerson(id, pid, person.name(), person.grade(), person.version());
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException("That name is already in use on this sheet");
        }
        if (!updated) {
            throw new PersonConflictException("Someone else has saved this person meanwhile; the form now shows their values");
        }
        audit.personEdited(id, user, person.name(), person.grade());
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
