package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class BuildPerson {
    public void build(@PathVariable("sheetId") String sheetId, @Val PersonRequest request,
            SheetRepository sheets, PersonRepository people, Audit audit, Out<PersonResponse> person)
            throws SheetNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        if (people.nameInUse(id, request.name(), null)) {
            throw InvalidPersonException.nameInUse();
        }
        PersonResponse added = people.add(id, request.name(), request.grade());
        audit.change("PERSON_ADDED", id, request.user().trim(), "name=" + added.name(), "grade=" + added.grade());
        person.set(added);
    }
}
