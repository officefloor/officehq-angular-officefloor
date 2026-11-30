package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyPerson {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PersonRequest request, PersonRepository people, Audit audit, Rollup rollup, Out<PersonResponse> person)
            throws PersonNotFoundException, InvalidPersonException, PersonConflictException {
        String id = sheetId.trim();
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse stored = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        if (request.version() != null && request.version() != stored.version()) {
            throw new PersonConflictException(stored);
        }
        if (people.nameInUse(id, request.name(), pid)) {
            throw InvalidPersonException.nameInUse();
        }
        Rollup.Snapshot before = rollup.take(id);
        PersonResponse edited = people.update(id, pid, request.name(), request.grade(), request.version())
                .orElse(null);
        if (edited == null) {
            // saved by someone else between the check above and this write
            throw new PersonConflictException(people.find(id, pid)
                    .orElseThrow(() -> new PersonNotFoundException(id, personId)));
        }
        audit.change("PERSON_EDITED", id, request.user().trim(), "name=" + edited.name(), "grade=" + edited.grade());
        rollup.record(id, request.user().trim(), before);
        person.set(edited);
    }
}
