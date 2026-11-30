package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyPerson {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PersonRequest request, PersonRepository people, Out<PersonResponse> person)
            throws PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (people.nameInUse(id, request.name(), pid)) {
            throw InvalidPersonException.nameInUse();
        }
        person.set(people.update(id, pid, request.name(), request.grade())
                .orElseThrow(() -> new PersonNotFoundException(id, personId)));
    }
}
