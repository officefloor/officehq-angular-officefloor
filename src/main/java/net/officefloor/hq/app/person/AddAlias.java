package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Give the person an alias. Aliases share the names' uniqueness: one equal (as names are compared)
 * to any name or alias on the sheet, or on any sheet of its tree, is refused.
 */
public class AddAlias {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val AliasRequest request, PersonRepository people, Audit audit, Out<PersonResponse> person)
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
        if (people.nameTaken(id, request.alias(), null)) {
            throw new InvalidPersonException("That alias is already a name or alias on this sheet or its tree.");
        }
        people.addAlias(id, pid, request.alias());
        PersonResponse stored = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        audit.change("PERSON_ALIAS_ADDED", id, request.user(), "name=" + stored.name(), "alias=" + request.alias());
        person.set(stored);
    }
}
