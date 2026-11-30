package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Name another person on the sheet as the person's patron: not themselves, and not twice. */
public class AddPatron {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PatronRequest request, PersonRepository people, Audit audit, Out<PatronResponse> patron)
            throws PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        long patronId = request.patronId();
        if (patronId == pid) {
            throw new InvalidPersonException("A person cannot be their own patron.");
        }
        String name = people.name(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        String patronName = people.name(id, patronId)
                .orElseThrow(() -> new InvalidPersonException("That patron is not on this sheet."));
        if (people.hasPatron(id, pid, patronId)) {
            throw new InvalidPersonException(patronName + " is already a patron of " + name + ".");
        }
        people.addPatron(id, pid, patronId);
        audit.change("PATRON_ADDED", id, request.user(), "name=" + name, "patron=" + patronName);
        patron.set(new PatronResponse(pid, patronId));
    }
}
