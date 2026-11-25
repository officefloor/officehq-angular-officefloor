package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Names another person of the sheet as a patron of a person and publishes the sheet. Refused for the person
 * themselves, someone not on the sheet, or someone already their patron.
 */
public class ApplyPatron {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidPatron patron, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException,
            InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        repository.lockPerson(id, pid);
        long patronId = patron.patronId();
        if (patronId == pid) {
            throw new InvalidPersonException("A person cannot be their own patron");
        }
        if (!repository.personExists(id, patronId)) {
            throw new InvalidPersonException("No such person on this sheet to name as patron");
        }
        if (repository.isPatron(id, pid, patronId)) {
            throw new InvalidPersonException("This person is already a patron");
        }
        Sheet before = repository.find(id);
        repository.addPatron(id, pid, patronId);
        audit.patronAdded(id, user, repository.personName(id, pid), repository.personName(id, patronId));
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
