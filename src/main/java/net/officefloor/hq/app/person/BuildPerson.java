package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Add a new person to the sheet. */
public class BuildPerson {

    public void build(@Val PersonRequest request, @Val Sheet sheet, PersonRepository repository) {
        repository.save(new Person(sheet.getId(), request.name(), request.grade()));
    }
}
