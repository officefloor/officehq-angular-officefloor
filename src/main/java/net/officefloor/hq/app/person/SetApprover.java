package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Set a person's approver: the user who may approve or reject the person's PENDING claims as a steward may
 * (the opener and the last editor still may not approve their own).
 */
public class SetApprover {
    public void set(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidApprover request, SheetRepository sheets, PersonRepository people, Audit audit,
            Out<PersonResponse> person) throws SheetNotFoundException, PersonNotFoundException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse current = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        people.setApprover(id, pid, request.approver());
        audit.change("APPROVER_SET", id, request.user(), "name=" + current.name(),
                "user=" + (request.approver() == null ? "" : request.approver()));
        person.set(people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId)));
    }
}
