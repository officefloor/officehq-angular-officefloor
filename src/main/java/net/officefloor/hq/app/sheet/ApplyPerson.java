package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Stores the validated name and grade on an existing person of the sheet and publishes the sheet. */
public class ApplyPerson {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PersonRequest person, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException {
        String id = SheetIds.valid(sheetId);
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        if (!repository.updatePerson(id, pid, person.name(), person.grade())) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        sheet.set(repository.find(id));
    }
}
